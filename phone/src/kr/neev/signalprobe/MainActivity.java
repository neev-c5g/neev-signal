package kr.neev.signalprobe;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.*;
import java.util.List;
import kr.neev.link.Radio;

public final class MainActivity extends Activity {
    static boolean visible;
    private static final int INK=0xff12253a, SUB=0xff465c70, TEAL=0xff00695b, PAPER=0xfff2f5f8;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private PopupDesign popupDesign;
    private TextView peer, state, access, stop, forget, curtain;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    private LinearLayout block(LinearLayout parent,int bg,int pad,int margin){
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));
        row.setBackground(shape(bg,19));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(margin);
        parent.addView(row,lp);return row;
    }
    private TextView line(LinearLayout b,String s,int sp,int color,boolean bold,int top){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);
        t.setIncludeFontPadding(false);t.setLineSpacing(dp(3),1f);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(top);
        b.addView(t,lp);return t;
    }
    private TextView action(LinearLayout b,String s,boolean accent,View.OnClickListener click){
        Button v=new Button(this);v.setAllCaps(false);v.setText(s);v.setTextSize(15);
        v.setTextColor(accent?0xffffffff:TEAL);v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setBackground(shape(accent?TEAL:0xffe4f4f0,12));
        v.setPadding(dp(10),dp(9),dp(10),dp(9));v.setMinHeight(dp(48));
        v.setOnClickListener(click);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(11);b.addView(v,lp);
        return v;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("link",MODE_PRIVATE);
        ScrollView pane=new ScrollView(this);pane.setBackgroundColor(PAPER);
        pane.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return i;});
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(19),dp(18),dp(19),dp(30));pane.addView(box);
        setContentView(pane);
        getWindow().getInsetsController().setSystemBarsAppearance(
            android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
            android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        line(box,"NEEV    /    차량 연동",13,TEAL,true,0);
        line(box,"신호등",30,INK,true,5);
        LinearLayout summary=block(box,INK,17,15);
        state=line(summary,"",18,0xff76edcb,true,0);
        peer=line(summary,"",14,0xffe6edf5,false,6);
        View divider=new View(this);
        divider.setBackgroundColor(0xff385166);
        LinearLayout.LayoutParams cut=new LinearLayout.LayoutParams(-1,dp(1));
        cut.topMargin=dp(14);
        summary.addView(divider,cut);
        line(summary,"현재 지원되는 앱",13,0xffb7cbdc,false,11);
        line(summary,"네이버 지도",17,0xffffffff,true,4);
        popupDesign=new PopupDesign(this,prefs,block(box,0xffffffff,16,12));
        LinearLayout one=block(box,0xffffffff,16,12);
        line(one,"1   차량 선택",18,INK,true,0);
        line(one,"차량 앱에서 이 휴대폰을 선택해 주세요. 선택한 차량에만 신호 유무, 색, 화살표, 남은 초와 디자인 번호를 보냅니다.",14,SUB,false,6);
        action(one,"페어링된 차량 선택",false,v->choose());
        forget=action(one,"차량 연결 해제",false,v->select("",""));
        LinearLayout two=block(box,0xffffffff,16,12);
        access=line(two,"",18,INK,true,0);
        line(two,"접근성 → 설치된 앱 → NEEV 신호등\n→ 사용함으로 변경 → 허용",15,INK,true,9);
        line(two,"네이버지도 창에서만 신호를 읽습니다. 화면 이미지는 저장하거나 전송하지 않습니다.",14,SUB,false,7);
        action(two,"접근성 설정 열기",false,v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        LinearLayout three=block(box,0xffffffff,16,12);
        line(three,"3   네이버 지도 안전운행",18,INK,true,0);
        line(three,"안전운행을 켜 주세요. 지도 오른쪽 위의 ‘스크린 커튼’을 누르면 빠른 설정이 열립니다. 여기서 스크린 커튼을 켜세요. 잠그면 판독이 멈춥니다.",14,SUB,false,6);
        action(three,"네이버 지도 열기",true,v->openMap());
        LinearLayout four=block(box,0xffffffff,16,12);
        line(four,"갤럭시 스크린 커튼",18,INK,true,0);
        line(four,"처음 한 번만 디스플레이 어시스턴트에서 스크린 커튼을 선택해 빠른 설정 버튼을 추가해 주세요. 지원 기종에서 사용할 수 있습니다.",14,SUB,false,6);
        curtain=action(four,"",false,v->Curtain.open(this));
        stop=action(box,"판독 및 차량 전송 종료",false,v->{SignalService service=SignalService.running;if(service!=null)service.finishTest();refresh();});
        line(box,"시험용  0.3.0     ·     실제 신호를 확인해 주세요.",13,SUB,false,18).setGravity(Gravity.CENTER);
        refresh();
    }
    private void openMap(){
        Intent i=getPackageManager().getLaunchIntentForPackage("com.nhn.android.nmap");
        if(i==null){toast("네이버지도를 먼저 설치해 주세요.");return;}
        startActivity(i);
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void choose(){
        if(checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=0){
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},41);return;
        }
        try{
            List<BluetoothDevice> list=Radio.bonded();
            if(list.isEmpty()){
                new AlertDialog.Builder(this).setMessage("블루투스를 켜고 차량과 먼저 페어링해 주세요.")
                        .setPositiveButton("블루투스 설정",(d,w)->startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)))
                        .setNegativeButton("닫기",null).show();return;
            }
            String[] names=new String[list.size()];
            for(int i=0;i<names.length;i++)names[i]=Radio.label(list.get(i));
            new AlertDialog.Builder(this).setTitle("신호를 받을 차량 선택").setItems(names,
                (d,w)->select(list.get(w).getAddress(),names[w])).setNegativeButton("취소",null).show();
        }catch(RuntimeException e){toast("블루투스와 근처 기기 권한을 확인해 주세요.");}
    }
    @Override public void onRequestPermissionsResult(int id,String[] permissions,int[] result){
        super.onRequestPermissionsResult(id,permissions,result);
        if(id!=41)return;
        if(result.length>0 && result[0]==0)choose();
        else new AlertDialog.Builder(this).setMessage("차량을 선택하려면 앱 권한에서 근처 기기를 허용해 주세요.")
             .setPositiveButton("앱 설정",(d,w)->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                     Uri.parse("package:"+getPackageName())))).setNegativeButton("닫기",null).show();
    }
    private void select(String address,String name){
        prefs.edit().putString("peer",address).putString("label",name).apply();
        if(SignalService.running!=null)SignalService.running.configure();
        refresh();
    }
    private void refresh(){
        SignalService s=SignalService.running;
        boolean set=!prefs.getString("peer","").isEmpty();
        state.setText(s==null?"신호 판독 꺼짐":s.status);
        peer.setText(set?"선택한 차량   "+prefs.getString("label",""):"선택한 차량 없음  ·  휴대폰 단독 확인 가능");
        access.setText("2   접근성 서비스   "+(s==null?"꺼짐":"켜짐"));
        stop.setVisibility(s==null?View.GONE:View.VISIBLE);
        forget.setVisibility(set?View.VISIBLE:View.GONE);
    }
    private final Runnable pulse=new Runnable(){public void run(){refresh();handler.postDelayed(this,750);}};
    @Override public void onResume(){
        super.onResume();visible=true;
        curtain.setText(Curtain.installed(this)?"디스플레이 어시스턴트 열기":"Galaxy Store에서 설치");
        handler.post(pulse);
    }
    @Override public void onPause(){visible=false;handler.removeCallbacks(pulse);super.onPause();}
    @Override protected void onDestroy(){
        if(popupDesign!=null)popupDesign.close();
        super.onDestroy();
    }
}
