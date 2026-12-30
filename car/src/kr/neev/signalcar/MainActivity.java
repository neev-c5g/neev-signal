package kr.neev.signalcar;

import android.app.Activity;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import kr.neev.link.Radio;
import kr.neev.link.SignalArt;
import kr.neev.link.Styles;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

public final class MainActivity extends Activity {
    private static final int BG=0xff09131f, PANEL=0xff122337, SECONDARY=0xff233c55;
    private static final int WHITE=0xfff4f8ff, MUTED=0xffb8cbde, MINT=0xff67ebc9;
    private final Handler main=new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private TextView status, peer, badge, sampleName;
    private SignalArt sample;
    private Button choose, toggle, forget;
    private float scale;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("link",MODE_PRIVATE);
        drawPage();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        drawPage();
    }

    private void drawPage() {
        DisplayMetrics dm=getResources().getDisplayMetrics();
        scale=Math.max(.7f,Math.min(dm.widthPixels/1240f,dm.heightPixels/650f));
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        LinearLayout page=box(true);
        page.setPadding(px(32),px(16),px(32),px(16));
        scroll.addView(page);

        LinearLayout header=box(false);
        ImageView logo=new ImageView(this);
        logo.setImageResource(R.drawable.signal);
        header.addView(logo,px(58),px(58));
        header.addView(text("NEEV 신호등",34,WHITE,true),slot(12,0));
        TextView trial=text("시험용",20,0xffffd185,true);
        trial.setPadding(px(14),px(6),px(14),px(6));
        trial.setBackground(round(0xff433426,10));
        header.addView(trial,slot(16,0));
        // On the 4.4 head unit, an empty WRAP_CONTENT view in a ScrollView
        // measures to the whole viewport and pushes the controls below it.
        header.addView(new View(this),new LinearLayout.LayoutParams(0,1,1f));
        header.addView(button("닫기",false,v->finish()),px(124),px(60));
        page.addView(header,MATCH_PARENT,px(64));

        LinearLayout cards=box(false);
        cards.setBaselineAligned(false);
        LinearLayout left=card(), right=card();
        cards.addView(left,new LinearLayout.LayoutParams(0,MATCH_PARENT,1f));
        LinearLayout.LayoutParams second=new LinearLayout.LayoutParams(0,MATCH_PARENT,1f);
        second.leftMargin=px(20);
        cards.addView(right,second);
        LinearLayout.LayoutParams body=new LinearLayout.LayoutParams(MATCH_PARENT,px(411),1f);
        body.topMargin=px(17);
        page.addView(cards,body);

        LinearLayout top=box(false);
        top.addView(text("휴대폰 연결",28,WHITE,true),flex(0));
        badge=text("",21,MUTED,true);
        top.addView(badge);
        left.addView(top);
        status=text("",26,MINT,true);
        left.addView(status,slot(0,16));
        peer=text("",22,MUTED,false);
        peer.setSingleLine(true);
        peer.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        left.addView(peer,full(8));
        left.addView(new View(this),new LinearLayout.LayoutParams(1,0,1f));
        choose=button("페어링된 휴대폰 선택",true,v->choosePhone());
        left.addView(choose,full(18));
        LinearLayout actions=box(false);
        toggle=button("수신 켜기",false,v->toggleReception());
        forget=button("선택 해제",false,v->stopReception(true));
        actions.addView(toggle,flex(0));
        actions.addView(forget,flex(12));
        left.addView(actions,full(12));
        left.addView(text("수신을 켜 두면 재부팅 후에도 자동으로 시작됩니다.",19,MUTED,false),full(16));

        right.addView(text("빠른 설정",28,WHITE,true));
        step(right,"1","차량과 페어링한 휴대폰을 선택해 주세요.");
        step(right,"2","휴대폰의 NEEV 신호등에서 차량을 선택하고 접근성 서비스를 켜 주세요.");
        step(right,"3","네이버지도 안전운행을 시작한 뒤 휴대폰을 잠그지 마세요.");
        right.addView(new View(this),new LinearLayout.LayoutParams(1,0,1f));
        View divider=new View(this);
        divider.setBackgroundColor(0xff2b4157);
        LinearLayout.LayoutParams rule=new LinearLayout.LayoutParams(MATCH_PARENT,1);
        rule.topMargin=px(16);
        right.addView(divider,rule);
        LinearLayout example=box(false);
        sampleName=text("기본 예시 · B",21,MUTED,true);
        example.addView(sampleName);
        sample=new SignalArt(this);
        sample.setContentDescription("예시 화면, 좌회전과 직진 녹색 15초");
        example.addView(sample,flex(12));
        right.addView(example,full(12));
        TextView note=text("신호는 순정 내비 화면에서만 표시됩니다. 운전 중에는 실제 신호를 확인해 주세요.",21,MUTED,false);
        note.setGravity(Gravity.CENTER);
        page.addView(note,full(15));
        setSelectionState();
        setDetail();
        setContentView(scroll);
    }

    private void choosePhone() {
        SignalReceiver live=SignalReceiver.instance;
        new PhonePicker(this, this::activate).show(prefs.getString("peer",""),
                live==null?"":live.connectedAddress());
    }

    private void activate(BluetoothDevice device) {
        try {
            if(device.getBondState()!=BluetoothDevice.BOND_BONDED){
                notice("휴대폰과 다시 페어링해 주세요.");return;
            }
            prefs.edit().putString("peer",device.getAddress()).putString("label",Radio.label(device))
                    .putBoolean("active",true).apply();
            startReception();
        } catch(SecurityException e){notice("NEEV 신호등에 블루투스 권한이 필요합니다.");}
          catch(RuntimeException e){notice("휴대폰의 페어링 상태를 확인해 주세요.");}
    }

    private void startReception() {
        try {
            if(startService(new Intent(this,SignalReceiver.class))==null)
                throw new IllegalStateException("Receiver unavailable");
            setSelectionState();
            status.setText("수신 준비 중");
        } catch(RuntimeException e){
            stopReception(false);
            notice("수신을 시작하지 못했습니다. 차량의 블루투스 설정을 확인해 주세요.");
        }
    }

    private void stopReception(boolean clear) {
        SharedPreferences.Editor edit=prefs.edit().putBoolean("active",false);
        if(clear)edit.remove("peer").remove("label");
        edit.apply();
        stopService(new Intent(this,SignalReceiver.class));
        setSelectionState();
        setDetail();
    }

    private void toggleReception() {
        if(prefs.getBoolean("active",false)){stopReception(false);return;}
        prefs.edit().putBoolean("active",true).apply();
        startReception();
    }

    private void setSelectionState() {
        boolean selected=!prefs.getString("peer","").isEmpty();
        boolean active=prefs.getBoolean("active",false);
        peer.setText(selected?prefs.getString("label","선택한 휴대폰"):"선택한 휴대폰 없음");
        choose.setText(selected?"휴대폰 변경":"페어링된 휴대폰 선택");
        badge.setText(active?"수신 켜짐":"수신 꺼짐");
        badge.setTextColor(active?MINT:MUTED);
        toggle.setText(active?"수신 끄기":"수신 켜기");
        toggle.setEnabled(selected);
        forget.setEnabled(selected);
        toggle.setAlpha(selected?1f:.48f);
        forget.setAlpha(selected?1f:.48f);
    }

    private void setDetail() {
        SignalReceiver receiver=SignalReceiver.instance;
        boolean connected=receiver!=null && prefs.getBoolean("active",false)
                && !receiver.connectedAddress().isEmpty()
                && receiver.connectedAddress().equals(prefs.getString("peer",""));
        int style=connected?receiver.selectedStyle:Styles.DEFAULT;
        sample.update("arrow+green",15,style);
        String label=(connected?"표시 예시 · ":"기본 예시 · ")+(char)('A'+style-1);
        if(!label.contentEquals(sampleName.getText()))sampleName.setText(label);
        String detail=!prefs.getBoolean("active",false)
                ? (toggle.isEnabled()?"수신을 켜 주세요":"휴대폰을 선택해 주세요")
                : receiver==null?"수신 준비 중":receiver.detail();
        if(!detail.contentEquals(status.getText()))status.setText(detail);
    }

    private final Runnable pulse=new Runnable(){
        @Override public void run(){setDetail();main.postDelayed(this,400);}
    };
    @Override protected void onResume(){
        super.onResume();
        if(prefs.getBoolean("active",false) && SignalReceiver.instance==null)startReception();
        main.post(pulse);
    }
    @Override protected void onPause(){main.removeCallbacks(pulse);super.onPause();}

    private int px(int unit){return Math.round(unit*scale);}
    private void notice(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private LinearLayout box(boolean column){
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(column?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }
    private LinearLayout card(){
        LinearLayout b=box(true);
        b.setBackground(round(PANEL,22));
        b.setPadding(px(26),px(24),px(26),px(24));
        return b;
    }
    private LinearLayout.LayoutParams slot(int left,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT);
        p.leftMargin=px(left);p.topMargin=px(top);return p;
    }
    private LinearLayout.LayoutParams flex(int left){
        LinearLayout.LayoutParams p=slot(left,0);p.width=0;p.weight=1;return p;
    }
    private LinearLayout.LayoutParams full(int top){
        LinearLayout.LayoutParams p=slot(0,top);p.width=MATCH_PARENT;return p;
    }
    private GradientDrawable round(int color,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setCornerRadius(px(radius));return d;
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView v=new TextView(this);
        v.setText(value);v.setTextColor(color);v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setIncludeFontPadding(false);
        v.setLineSpacing(px(4),1f);
        if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }
    private Button button(String value,boolean primary,View.OnClickListener click){
        Button v=new Button(this);
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed},round(primary?0xff39bba2:0xff386083,14));
        bg.addState(new int[]{android.R.attr.state_focused},round(primary?0xff9fffe5:0xff385973,14));
        bg.addState(new int[0],round(primary?MINT:SECONDARY,14));
        v.setBackground(bg);v.setText(value);v.setAllCaps(false);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(24));
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(primary?BG:WHITE);
        v.setMinHeight(px(68));
        v.setPadding(px(12),px(8),px(12),px(8));
        v.setOnClickListener(click);
        return v;
    }
    private void step(LinearLayout parent,String number,String message){
        LinearLayout row=box(false);
        TextView n=text(number,20,MINT,true);
        n.setBackground(round(0xff1b4149,20));
        n.setGravity(Gravity.CENTER);
        row.addView(n,px(38),px(38));
        row.addView(text(message,21,WHITE,false),flex(14));
        parent.addView(row,full(16));
    }
}
