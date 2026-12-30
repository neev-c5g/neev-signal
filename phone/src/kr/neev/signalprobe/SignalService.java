package kr.neev.signalprobe;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import kr.neev.link.Wire;
import kr.neev.link.Styles;
import kr.neev.link.Radio;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** User-enabled reader. Never persists captures, location, or accessibility events. */
public final class SignalService extends AccessibilityService implements Radio.Endpoint, Wire.StyledSource {
    static SignalService running;
    private static final String TARGET = "com.nhn.android.nmap";
    private static final Pattern NUMBER = Pattern.compile("[0-9]{1,3}");
    private final Handler main = new Handler(Looper.getMainLooper());
    private PowerManager power;
    private KeyguardManager keyguard;
    private DisplayManager manager;
    private volatile Radio radio;
    private volatile Wire.Frame current=Wire.EMPTY;
    volatile String status="휴대폰에서만 확인";
    volatile String reading="네이버지도 대기 중";
    private long generation, pending, lastRequest, idleSince;
    private int mapId=-1;

    @Override protected void onServiceConnected() {
        if (running==this) return;
        power=getSystemService(PowerManager.class);
        keyguard=getSystemService(KeyguardManager.class);
        manager=getSystemService(DisplayManager.class);
        running=this;
        setCacheEnabled(true);
        configure();
        main.post(this::tick);
    }
    void configure() {
        stopLink();
        String address=getSharedPreferences("link",MODE_PRIVATE).getString("peer","");
        if(!address.isEmpty() && checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)==0){
            status="차량 연결 중";
            radio=new Radio(address,false,this);
            idleSince=0;
            radio.start();
        } else status=address.isEmpty()?"휴대폰에서만 확인":"근처 기기 권한 필요";
    }
    private void stopLink() {
        Radio old=radio;
        radio=null;
        if(old!=null)old.halt();
    }
    @Override public Wire.Frame latest() {
        Wire.Frame f=current;
        return f!=Wire.EMPTY && unlocked() ? f : Wire.EMPTY;
    }
    @Override public int state(){return Wire.HIDDEN;}
    @Override public int style(){
        return Styles.normalize(getSharedPreferences("link",MODE_PRIVATE).getInt(Styles.KEY,Styles.DEFAULT));
    }
    @Override public void update(Radio sender,Wire.Frame ignored,int screen,String message){
        main.post(()->{
            if(radio!=sender || running!=this)return;
            status=sender.oldReceiver()?"디자인 적용은 차량 앱 업데이트 필요":
                   screen==Wire.VISIBLE?"차량 팝업 표시 중":screen==Wire.OFF_MAP?"연결됨 · 순정 내비 대기":
                   screen==Wire.OVERLAY_ERROR?"차량 팝업 표시 실패":message;
            drawStatus();
        });
    }
    private void drawStatus(){
        if(badge==null)return;
        String text="스크린 커튼  ▾\n"+(radio==null?"NEEV":status)+"  ·  "+reading;
        if(!text.contentEquals(badge.getText()))badge.setText(text);
    }
    private void clear(String reason) {
        generation++; pending=0; current=Wire.EMPTY;
        reading=reason;
        drawStatus();
    }
    void finishTest(){close();disableSelf();}
    private void close(){
        stopLink(); clear("중지"); portrait(false);
        if(running==this)running=null;
        main.removeCallbacksAndMessages(null);
    }
    @Override public void onDestroy(){close();super.onDestroy();}
    @Override public void onInterrupt(){clear("일시 중지");}
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    private boolean unlocked(){
        Display d=manager.getDisplay(Display.DEFAULT_DISPLAY);
        return power.isInteractive() && !keyguard.isKeyguardLocked() && d!=null && d.getState()==Display.STATE_ON;
    }
    private static boolean naver(CharSequence p){return p!=null && TARGET.contentEquals(p);}
    private static String digits(CharSequence v) {
        return v!=null && NUMBER.matcher(v).matches()?v.toString():"-";
    }
    private android.widget.TextView badge;
    private void portrait(boolean show) {
        if((badge!=null)==show)return;
        android.view.WindowManager wm=getSystemService(android.view.WindowManager.class);
        if(!show){
            try{wm.removeViewImmediate(badge);}catch(RuntimeException ignored){}
            badge=null;return;
        }
        android.widget.TextView v=new android.widget.TextView(this);
        v.setText("스크린 커튼  ▾\nNEEV · 대기");
        v.setGravity(android.view.Gravity.CENTER);
        v.setOnClickListener(view->{
            if(running!=this || !unlocked())return;
            AccessibilityNodeInfo n=getRootInActiveWindow(0);
            if(n==null || !naver(n.getPackageName()))return;
            if(!Curtain.installed(this)){Curtain.open(this);return;}
            if(!performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS))
                android.widget.Toast.makeText(this,"빠른 설정에서 스크린 커튼을 눌러 주세요.",android.widget.Toast.LENGTH_LONG).show();
        });
        v.setTextColor(0xffffffff);
        v.setTextSize(11);
        int d=Math.round(getResources().getDisplayMetrics().density*4);
        v.setPadding(3*d,2*d,3*d,2*d);
        v.setMinimumHeight(12*d);
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(0xed124642);shape.setCornerRadius(4*d);
        v.setBackground(shape);
        android.view.WindowManager.LayoutParams p=new android.view.WindowManager.LayoutParams(
                -2,-2,android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                android.graphics.PixelFormat.TRANSLUCENT);
        p.y=11*d;
        // Keep the badge away from the upper-left signal panel.
        p.gravity=android.view.Gravity.TOP | android.view.Gravity.END;
        p.x=2*d;
        v.setMaxWidth(Math.round(getResources().getDisplayMetrics().widthPixels*.48f));
        p.screenOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
        p.setTitle("NEEV_Signal");
        try{wm.addView(v,p);badge=v;}catch(RuntimeException ignored){}
    }
    private static final class Sample {
        Panel panel;
        int id=-1;
        String root="none", number="-";
        boolean visible;
    }
    private static final class Part {
        final Rect bounds;
        final String number;
        Part(AccessibilityNodeInfo n,Rect r){bounds=r;number=digits(n.getText());}
    }
    private Sample probe() {
        Sample s=new Sample();
        clearCache();
        AccessibilityNodeInfo root=getRootInActiveWindow(0);
        if(root==null)return s;
        if(!naver(root.getPackageName())){s.root="other";return s;}
        s.root="map";
        s.id=root.getWindowId();s.visible=root.isVisibleToUser();
        Rect frame=new Rect();
        root.getBoundsInScreen(frame);
        if(frame.width()>=frame.height()){s.root="landscape";return s;}
        List<Panel.Point> lamps=new ArrayList<>();
        List<Part> labels=new ArrayList<>();
        ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();
        queue.add(root);
        for(int count=0;!queue.isEmpty() && count<220;count++){
            AccessibilityNodeInfo n=queue.removeFirst();
            if(!naver(n.getPackageName()))continue;
            Rect r=new Rect();n.getBoundsInScreen(r);
            if(n.isVisibleToUser() && !r.isEmpty() && r.centerY()<frame.top+frame.height()*.3f && r.centerX()<frame.left+frame.width()*.90f){
                String type=String.valueOf(n.getClassName());
                if(type.equals("android.view.View") && r.width()>=frame.width()*.045f &&
                        r.width()<=frame.width()*.23f && Math.abs(r.width()-r.height())<.15f*r.width())
                    lamps.add(new Panel.Point(r.centerX(),r.centerY(),r.width()));
                if(type.equals("android.widget.TextView") && !digits(n.getText()).equals("-"))
                    labels.add(new Part(n,r));
            }
            for(int k=0;k<n.getChildCount() && k<180;k++){
                AccessibilityNodeInfo child=n.getChild(k);if(child!=null)queue.addLast(child);
            }
        }
        s.panel=Panel.find(lamps,frame.left,frame.width());
        if(s.panel!=null){
            int matches=0;
            for(Part part:labels){
                if(s.panel.nearTime(part.bounds.centerX(),part.bounds.centerY())){
                    s.number=part.number;matches++;
                }
            }
            if(matches!=1)s.number="-";
        }
        return s;
    }
    private String readLamps(Sample s,Bitmap bitmap){
        Panel row=s.panel;
        int radius=Math.max(3,Math.round(.33f*row.pitch));
        int size=radius*2+1;
        int[] colors=new int[size*size];
        StringBuilder symbols=new StringBuilder();
        for(Panel.Point lamp:row.lamps){
            int x=lamp.x-radius,y=lamp.y-radius;
            if(x<0 || y<0 || x+size>bitmap.getWidth() || y+size>bitmap.getHeight())return "";
            bitmap.getPixels(colors,0,size,x,y,size,size);
            char symbol=Panel.symbol(colors,size);
            if(symbol=='?')return "";
            symbols.append(symbol);
        }
        return Wire.layout(symbols.toString());
    }
    private void tick(){
        if (running!=this)return;
        try { checkMap(); }
        catch (RuntimeException ex) { clear("판독 대기"); portrait(false); }
        main.postDelayed(this::tick,badge==null?850:465);
    }
    private void checkMap(){
        long now=SystemClock.elapsedRealtime();
        Sample s=unlocked()?probe():new Sample();
        boolean map=s.root.equals("map") || s.root.equals("landscape");
        portrait(map);
        if(map || MainActivity.visible){
            idleSince=0;
            if(radio==null && !getSharedPreferences("link",MODE_PRIVATE).getString("peer","").isEmpty()
                    && checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)==0)configure();
        }else{
            if(idleSince==0)idleSince=now;
            if(radio!=null && now-idleSince>6000){stopLink();status="연결 일시 중지";}
        }
        if(s.id!=mapId){clear("신호 대기");mapId=s.id;}
        if(!map || s.panel==null || !s.visible){
            clear(map?"신호 없음":"네이버지도 대기 중");
            return;
        }
        if(pending!=0 && now-lastRequest>950)clear("판독 지연");
        if(current!=Wire.EMPTY && !current.fresh(now)){current=Wire.EMPTY;reading="신호 대기";drawStatus();}
        if(pending==0 && now-lastRequest>740){
            lastRequest=now; pending=++generation;
            request(s,now,pending);
        }
    }
    private boolean stillHere(Sample s,long start){
        if(!unlocked() || SystemClock.elapsedRealtime()-start>=700)return false;
        AccessibilityNodeInfo n=getRootInActiveWindow(0);
        return n!=null && naver(n.getPackageName()) && n.getWindowId()==s.id && n.isVisibleToUser();
    }
    private void request(Sample s,long start,long ticket) {
        takeScreenshotOfWindow(s.id,getMainExecutor(),new TakeScreenshotCallback(){
            @Override public void onSuccess(ScreenshotResult result){
                Bitmap hw=null,pixels=null;
                Wire.Frame frame=Wire.EMPTY;
                try(HardwareBuffer buf=result.getHardwareBuffer()){
                    if(running!=SignalService.this || pending!=ticket)return;
                    long age=SystemClock.uptimeMillis()-result.getTimestamp();
                    if(age>=0 && age<700 && stillHere(s,start)){
                        hw=Bitmap.wrapHardwareBuffer(buf,result.getColorSpace());
                        if(hw!=null){
                            int height=Math.min(hw.getHeight(),s.panel.lamps[0].y+(int)s.panel.pitch+1);
                            Bitmap strip=Bitmap.createBitmap(hw,0,0,hw.getWidth(),height);
                            try { pixels=strip.copy(Bitmap.Config.ARGB_8888,false); }
                            finally { if(strip!=hw)strip.recycle(); }
                            String color=readLamps(s,pixels);
                            int seconds=s.number.equals("-")?-1:Integer.parseInt(s.number);
                            if(stillHere(s,start))frame=Wire.capture(start,color,seconds);
                        }
                    }
                }catch(RuntimeException ex){frame=Wire.EMPTY;}
                finally{if(pixels!=null)pixels.recycle();if(hw!=null)hw.recycle();}
                if(running!=SignalService.this || pending!=ticket)return;
                pending=0;
                current=frame;
                reading=frame==Wire.EMPTY?"판독 대기":Wire.describe(frame.lights())+(frame.seconds<0?"":" "+frame.seconds+"초");
                drawStatus();
            }
            @Override public void onFailure(int error){
                if(running==SignalService.this && pending==ticket)clear("창 캡처 대기");
            }
        });
    }
}
