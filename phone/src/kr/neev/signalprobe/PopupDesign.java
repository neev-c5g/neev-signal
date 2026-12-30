package kr.neev.signalprobe;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowMetrics;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import kr.neev.link.SignalArt;
import kr.neev.link.Styles;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** All examples are local views. Only the style number is saved. */
final class PopupDesign {
    private static final int INK=0xff12253a, SUB=0xff465c70, TEAL=0xff00695b;
    private static final int MINT=0xffe4f4f0, PAPER=0xfff2f5f8, WHITE=Color.WHITE;
    private static final String[] SAMPLES={"red","amber","green","arrow+green"};
    private static final String[] LABELS={"적색","황색","직진","좌회전 + 직진"};
    private static final int[] SECONDS={38,-1,24,15};
    private final Activity host;
    private final SharedPreferences prefs;
    private final LinearLayout entry;
    private final TextView current;
    private final SignalArt preview;
    private Dialog dialog;

    PopupDesign(Activity host,SharedPreferences prefs,LinearLayout entry) {
        this.host=host;
        this.prefs=prefs;
        this.entry=entry;
        LinearLayout header=row();
        header.addView(text("차량 팝업 디자인",18,INK,true),flex(1));
        TextView change=text("변경",14,TEAL,true);
        change.setPadding(dp(15),dp(6),dp(15),dp(6));
        change.setBackground(shape(MINT,12));
        header.addView(change);
        entry.addView(header,full(0));
        current=text("",14,SUB,false);
        entry.addView(current,full(3));
        preview=new SignalArt(host);
        entry.addView(preview,previewSize(60,10));
        entry.setBackground(touch(WHITE,19,false));
        entry.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        entry.setFocusable(true);
        entry.setOnClickListener(v->open());
        renderEntry();
    }

    private int selected(){return Styles.normalize(prefs.getInt(Styles.KEY,Styles.DEFAULT));}

    private void renderEntry() {
        int style=selected();
        String name=Styles.title(style);
        current.setText(name+"   ·   표시 예시");
        preview.update("arrow+green",15,style);
        entry.setContentDescription("차량 팝업 디자인 변경, 현재 "+name+", 좌회전과 직진 15초 예시");
    }

    void close(){if(dialog!=null)dialog.dismiss();}

    private void open() {
        if(dialog!=null || host.isFinishing() || host.isDestroyed())return;
        dialog=new Dialog(host,android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        dialog.setOnDismissListener(d->dialog=null);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setTitle("차량 팝업 디자인");
        Picker picker=new Picker();
        dialog.setContentView(picker.content);
        Window window=dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.52f);
        WindowMetrics metrics=host.getWindowManager().getCurrentWindowMetrics();
        Insets bars=metrics.getWindowInsets().getInsets(
                WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
        Rect bounds=metrics.getBounds();
        int width=bounds.width()-bars.left-bars.right-dp(24);
        int height=bounds.height()-bars.top-bars.bottom-dp(24);
        window.setLayout(Math.min(width,dp(520)),Math.min(height,dp(800)));
        dialog.show();
        // Bring the saved choice into view on shorter displays.
        View chosen=picker.cards[selected()-1];
        chosen.post(()->chosen.requestRectangleOnScreen(
                new Rect(0,0,chosen.getWidth(),chosen.getHeight()),true));
    }

    private final class Picker {
        final LinearLayout content=column();
        final LinearLayout[] cards=new LinearLayout[6];
        final TextView[] markers=new TextView[cards.length];
        final SignalArt[] samples=new SignalArt[cards.length];
        final TextView[] modes=new TextView[SAMPLES.length];
        int example=3;

        Picker(){
            content.setBackground(shape(PAPER,24));
            content.setClipToOutline(true);
            content.setPadding(dp(12),dp(8),dp(12),dp(8));
            LinearLayout heading=row();
            heading.setPadding(dp(5),0,0,0);
            heading.addView(text("차량 팝업 디자인",21,INK,true),flex(1));
            TextView done=text("닫기",15,TEAL,true);
            done.setGravity(Gravity.CENTER);
            done.setBackground(touch(PAPER,12,false));
            done.setFocusable(true);
            done.setOnClickListener(v->close());
            heading.addView(done,dp(62),dp(48));
            content.addView(heading,full(0));
            TextView hint=text("신호 예시를 비교해 보세요. 선택하면 바로 저장됩니다.",14,SUB,false);
            hint.setPadding(dp(5),0,0,0);
            content.addView(hint,full(0));

            LinearLayout tabs=row();
            tabs.setBackground(shape(0xffe1e8ee,15));
            tabs.setPadding(dp(3),dp(3),dp(3),dp(3));
            for(int i=0;i<modes.length;i++){
                final int index=i;
                TextView mode=text(LABELS[i],14,INK,true);
                mode.setGravity(Gravity.CENTER);
                mode.setMinHeight(dp(44));
                mode.setContentDescription(LABELS[i]+" 예시");
                mode.setFocusable(true);
                mode.setOnClickListener(v->{example=index;renderSamples();});
                tabs.addView(mode,flex(i==3?1.95f:1f));
                modes[i]=mode;
            }
            content.addView(tabs,full(12));
            ScrollView list=new ScrollView(host);
            list.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
            LinearLayout choices=column();
            list.addView(choices);
            LinearLayout.LayoutParams listSize=new LinearLayout.LayoutParams(MATCH_PARENT,0,1);
            listSize.topMargin=dp(4);
            content.addView(list,listSize);
            for(int i=0;i<cards.length;i++){
                final int style=i+1;
                LinearLayout card=column();
                card.setPadding(dp(12),dp(9),dp(12),dp(9));
                LinearLayout title=row();
                title.addView(text(Styles.title(style),15,INK,true),flex(1));
                markers[i]=text("선택됨",12,WHITE,true);
                markers[i].setBackground(shape(TEAL,9));
                markers[i].setPadding(dp(9),dp(3),dp(9),dp(3));
                title.addView(markers[i]);
                card.addView(title,full(0));
                samples[i]=new SignalArt(host);
                card.addView(samples[i],previewSize(56,5));
                card.setFocusable(true);
                card.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                card.setOnClickListener(v->{
                    prefs.edit().putInt(Styles.KEY,style).apply();
                    renderChoice();
                    renderEntry();
                });
                cards[i]=card;
                choices.addView(card,full(8));
            }
            renderSamples();
            renderChoice();
        }

        void renderChoice(){
            int currentStyle=selected();
            for(int i=0;i<cards.length;i++){
                boolean active=currentStyle==i+1;
                cards[i].setSelected(active);
                cards[i].setBackground(touch(active?MINT:WHITE,16,active));
                markers[i].setVisibility(active?View.VISIBLE:View.INVISIBLE);
            }
        }

        void renderSamples(){
            for(int i=0;i<modes.length;i++){
                boolean on=i==example;
                modes[i].setSelected(on);
                modes[i].setTextColor(on?WHITE:INK);
                modes[i].setBackground(touch(on?TEAL:Color.TRANSPARENT,12,false));
            }
            int seconds=SECONDS[example];
            for(int i=0;i<cards.length;i++){
                samples[i].update(SAMPLES[example],seconds,i+1);
                cards[i].setContentDescription(Styles.title(i+1)+", "+LABELS[example]+" 예시"
                        +(seconds>0?", "+seconds+"초":", 시간 표시 없음"));
            }
        }
    }

    private int dp(int n){return Math.round(host.getResources().getDisplayMetrics().density*n);}
    private LinearLayout column(){
        LinearLayout view=new LinearLayout(host);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }
    private LinearLayout row(){
        LinearLayout view=new LinearLayout(host);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }
    private LinearLayout.LayoutParams full(int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        p.topMargin=dp(top);
        return p;
    }
    private LinearLayout.LayoutParams previewSize(int height,int top){
        LinearLayout.LayoutParams p=full(top);
        p.height=dp(height);
        return p;
    }
    private LinearLayout.LayoutParams flex(float weight){
        return new LinearLayout.LayoutParams(0,WRAP_CONTENT,weight);
    }
    private TextView text(String s,int size,int color,boolean bold){
        TextView label=new TextView(host);
        label.setText(s);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);
        label.setTextColor(color);
        label.setIncludeFontPadding(false);
        if(bold)label.setTypeface(Typeface.DEFAULT_BOLD);
        return label;
    }
    private GradientDrawable shape(int color,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
    private RippleDrawable touch(int color,int radius,boolean selected){
        GradientDrawable fill=shape(color,radius);
        if(selected)fill.setStroke(dp(2),TEAL);
        return new RippleDrawable(ColorStateList.valueOf(0x3567b6ad),fill,shape(WHITE,radius));
    }
}
