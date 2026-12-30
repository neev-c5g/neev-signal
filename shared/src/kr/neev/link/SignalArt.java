package kr.neev.link;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import java.io.IOException;
import java.io.InputStream;

/** Shared phone preview / in-car rendering. Geometry is expressed in 76px-high map units. */
public final class SignalArt extends View {
    private static final int HEIGHT=76;
    private static Bitmap atlas;
    private static synchronized Bitmap art(Context context){
        if(atlas==null){
            try(InputStream f=context.getAssets().open("signal-art.png")){
                BitmapFactory.Options options=new BitmapFactory.Options();
                options.inScaled=false;
                atlas=BitmapFactory.decodeStream(f,null,options);
            }catch(IOException ex){throw new IllegalStateException("Signal artwork is missing",ex);}
            if(atlas==null || atlas.getWidth()!=1024 || atlas.getHeight()!=960)
                throw new IllegalStateException("Unexpected signal artwork");
        }
        return atlas;
    }
    private final Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sprite=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unit=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect source=new Rect(), bounds=new Rect();
    private final RectF area=new RectF();
    private final LinearGradient bevel=new LinearGradient(0,0,0,HEIGHT,
            new int[]{0xff222934,0xff10151c,0xff090c11},null,Shader.TileMode.CLAMP);
    private final Bitmap sheet;
    private Styles.Plan plan;
    private String value="";
    private String previousLights="";
    private float numberWidth,numberBaseline,labelX,labelBaseline,labelSize;

    public SignalArt(Context context){
        super(context);
        sheet=art(context);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        unit.setTextSize(20f);unit.setTypeface(Typeface.DEFAULT_BOLD);
        setClickable(false);setFocusable(false);
    }
    public boolean update(String lights,int seconds,int style){
        if(plan!=null && previousLights.equals(lights) && plan.seconds==seconds && plan.style==style)return true;
        int oldWidth=plan==null?0:plan.measuredWidth;
        plan=Styles.plan(lights,seconds,style);
        previousLights=lights==null?"":lights;
        if(plan==null){invalidate();return false;}
        value=seconds>0?Integer.toString(seconds):"";
        if(!value.isEmpty()){
            text.setTextSize(value.length()>2?39:48);
            numberWidth=text.measureText(value);
            float space=plan.style==Styles.OUTLINE?77:85;
            if(numberWidth>space){
                text.setTextSize(text.getTextSize()*space/numberWidth);
                numberWidth=text.measureText(value);
            }
            text.getTextBounds(value,0,value.length(),bounds);
            numberBaseline=38-bounds.exactCenterY();
        }
        if(plan.style==Styles.TEXT){
            labelX=plan.first+plan.pitch*(plan.symbols.length()-1)+31;
            labelSize=plan.symbols.length()==1?27f:24f;
            text.setTextSize(labelSize);
            float room=plan.panel-labelX-9;
            labelSize*=Math.min(1f,room/text.measureText(plan.label));
            text.setTextSize(labelSize);
            labelBaseline=38-(text.ascent()+text.descent())*.5f;
        }
        if(oldWidth!=plan.measuredWidth)requestLayout();
        invalidate();
        return true;
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        setMeasuredDimension(resolveSize(plan==null?346:plan.measuredWidth,widthSpec),
                resolveSize(HEIGHT,heightSpec));
    }
    @Override protected void onDraw(Canvas c){
        if(plan==null)return;
        float scale=Math.min(getWidth()/(float)plan.width,getHeight()/(float)HEIGHT);
        if(scale<=0)return;
        c.save();
        c.translate((getWidth()-plan.width*scale)*.5f,(getHeight()-HEIGHT*scale)*.5f);
        c.scale(scale,scale);
        int style=plan.style;
        boolean separate=style==Styles.OUTLINE,white=style==Styles.COMPACT;
        if(separate){
            body(c,1,plan.panel-1,37,0xff0d141b,0xff42505a);
            if(plan.seconds>0)body(c,plan.panel+8,plan.width-1,20,0xff0d141b,0xff42505a);
        }else{
            body(c,1,plan.width-1,white?36:style==Styles.LED?11:20,
                    white?0xfff6faff:style==Styles.LED?0xff060a0e:0xff0b1119,
                    white?0xffc5d0da:style==Styles.LED?0xff52616b:0xff47545f);
            if(plan.seconds>0){
                stroke.setColor(white?0xffbec8d1:0xff3b4854);
                c.drawRect(plan.panel,16,plan.panel+1.4f,60,stroke);
            }
        }
        for(int i=0;i<plan.symbols.length();i++){
            lamp(c,plan.first+i*plan.pitch,plan.symbols.charAt(i),plan.lit(i));
        }
        if(style==Styles.TEXT){
            text.setTextSize(labelSize);text.setColor(0xfff6faff);
            c.drawText(plan.label,labelX,labelBaseline,text);
        }
        if(plan.seconds>0)timer(c,plan.panel+(separate?8:0),separate?110:118,white);
        c.restore();
    }
    private void body(Canvas c,float x,float end,float radius,int color,int rim){
        area.set(x,1,end,75);
        stroke.setColor(color);
        if(plan.style==Styles.LENS)stroke.setShader(bevel);
        c.drawRoundRect(area,radius,radius,stroke);
        stroke.setShader(null);stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(plan.style==Styles.OUTLINE?1.25f:1.6f);
        stroke.setColor(rim);c.drawRoundRect(area,radius,radius,stroke);
        stroke.setStyle(Paint.Style.FILL);
    }
    private void lamp(Canvas c,int x,char sym,boolean lit){
        if(sym=='-'){
            // Unspecified inactive position in a nonstandard row.
            stroke.setColor(0xff26323d);c.drawCircle(x,38,21,stroke);
            stroke.setColor(0xff141d26);c.drawCircle(x,38,18,stroke);
            return;
        }
        int index="RYLG".indexOf(sym=='T'?'L':sym);
        int sx=(index+(lit?4:0))*128,sy=(plan.style-1)*128;
        source.set(sx,sy,sx+128,sy+128);
        area.set(x-32,6,x+32,70);
        if(sym=='T'){c.save();c.scale(-1,1,x,38);}
        c.drawBitmap(sheet,source,area,sprite);
        if(sym=='T')c.restore();
    }
    private void timer(Canvas c,float x,float w,boolean white){
        float unitX;
        if(plan.style==Styles.LED){
            float scale=value.length()>2?.83f:1;
            float start=x+(w-29*value.length()*scale-21)/2;
            for(int i=0;i<value.length();i++){
                int n=value.charAt(i)-'0';
                int dx=(n%5)*64,dy=768+n/5*96;
                source.set(dx,dy,dx+64,dy+96);
                float at=start+(i*29-2)*scale;
                area.set(at,38-24*scale,at+32*scale,38+24*scale);
                c.drawBitmap(sheet,source,area,sprite);
            }
            unitX=start+29*value.length()*scale+1;
        }else{
            float left=x+(w-numberWidth-24)*.5f;
            text.setTextSize(value.length()>2?39:48);
            float actual=text.measureText(value);
            if(actual>numberWidth)text.setTextSize(text.getTextSize()*numberWidth/actual);
            text.setColor(white?0xff101b27:0xfff7faff);
            c.drawText(value,left,numberBaseline,text);
            unitX=left+numberWidth+4;
        }
        unit.setColor(white?0xff313f4c:0xffc7d1dc);
        c.drawText("초",unitX,53,unit);
    }
}
