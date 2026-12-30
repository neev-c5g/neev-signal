package kr.neev.signalprobe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Pure geometry and colour classification, with no Android services or stored images. */
final class Panel {
    static final class Point {
        final int x,y,width;
        Point(int x,int y,int width) {this.x=x;this.y=y;this.width=width;}
    }
    final Point[] lamps;
    final float pitch;
    Panel(List<Point> row){
        lamps=row.toArray(new Point[0]);
        pitch=(lamps[lamps.length-1].x-lamps[0].x)/(float)(lamps.length-1);
    }
    /** Match the entire row, never a subrange of a longer, incomplete, or irregular row. */
    static Panel find(List<Point> points,int left,int width){
        Collections.sort(points,(a,b)->Integer.compare(a.x,b.x));
        Panel found=null;
        for(Point a:points){
            if(a.x>left+width*.18f)break;
            List<Point> row=new ArrayList<>();
            for(Point b:points){
                if(Math.abs(b.y-a.y)>.105f*a.width || Math.abs(b.width-a.width)>.12f*a.width)continue;
                if(!row.isEmpty() && b.x-row.get(row.size()-1).x<a.width*.06f)continue;
                row.add(b);
            }
            int count=row.size();
            if(count<3 || count>6 || row.get(0)!=a)continue;
            Panel p=new Panel(row);
            if(p.pitch<a.width*.37f || p.pitch>a.width*.90f)continue;
            boolean ok=true;
            for(int i=0;i<count;i++){
                if(Math.abs(p.lamps[i].x-a.x-i*p.pitch)>p.pitch*.14f)ok=false;
            }
            if(!ok)continue;
            if(found!=null)return null;
            found=p;
        }
        return found;
    }
    boolean nearTime(int x,int y){
        Point last=lamps[lamps.length-1];
        return Math.abs(y-last.y)<pitch*.5f && x>last.x+pitch*.46f && x<last.x+pitch*2.5f;
    }
    private static int color(int argb) {
        int r=argb>>16&255,g=argb>>8&255,b=argb&255;
        if(g>125 && g-r>48 && g-b>12)return 3;
        if(r>155 && g>100 && r-b>70 && g-b>38 && g>r*.50f)return 2;
        if(r>150 && r-g>58 && r-b>35)return 1;
        return 0;
    }
    /** Classify a square centred on one lens. Unknown shape invalidates the whole row. */
    static char symbol(int[] pixels,int size){
        int[] count=new int[4];
        int lo=size,hi=-1,top=size,bottom=-1;
        for(int i=0;i<size*size;i++){
            int c=color(pixels[i]);count[c]++;
            if(c!=0){int x=i%size,y=i/size;lo=Math.min(lo,x);hi=Math.max(hi,x);
                top=Math.min(top,y);bottom=Math.max(bottom,y);}
        }
        int total=size*size, lit=total-count[0];
        if(lit<.02f*total)return '-';
        int c=count[1]>count[2]?1:2;if(count[3]>count[c])c=3;
        if(count[c]<lit*.88f || lit<.075f*total)return '?';
        int w=hi+1-lo,h=bottom+1-top;
        if(w<size*.42f || h<size*.27f)return '?';
        float density=lit/(float)(w*h);
        if(lit>total*.42f && density>.68f && Math.abs(w-h)<size*.22f)return "-RYG".charAt(c);
        if(c!=3 || density>.64f || w<h*.84f)return '?';
        // The arrowhead has more off-axis colour than the shaft. Never infer direction from position.
        int left=0,right=0,shaft=0;
        for(int x=lo;x<=hi;x++){
            boolean mid=false;
            for(int y=top;y<=bottom;y++){
                if(color(pixels[y*size+x])!=3)continue;
                if(Math.abs(y-(top+bottom)*.5f)<=h*.15f)mid=true;
                else if(x<(lo+hi)*.5f)left++;else right++;
            }
            if(mid)shaft++;
        }
        if(shaft<w*.80f || Math.max(left,right)<lit*.10f)return '?';
        if(left>right*1.65f)return 'L';
        if(right>left*1.65f)return 'T';
        return '?';
    }
}
