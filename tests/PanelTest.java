package kr.neev.signalprobe;

import kr.neev.link.Wire;
import java.util.*;
import java.io.File;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** Galaxy screenshot fixtures of our own popup, not third-party navigation map captures. */
public final class PanelTest {
    static void check(boolean ok, String test) {if(!ok)throw new AssertionError(test);}
    static void row(BufferedImage image,int y,String pattern,boolean number){
        int x=540-(72+(pattern.length()-1)*52+(number?118:0))/2+36;
        StringBuilder got=new StringBuilder();
        for(int i=0;i<pattern.length();i++){
            int[] px=image.getRGB(x+i*52-17,y-17,35,35,null,0,35);
            got.append(Panel.symbol(px,35));
        }
        check(pattern.equals(got.toString()),"UI "+pattern+" -> "+got);
        check(Wire.layout(Wire.capture(100,got.toString(),-1).lights()).equals(pattern),"roundtrip");
    }
    static List<Panel.Point> nodes(int n){
        List<Panel.Point> p=new ArrayList<>();
        for(int i=0;i<n;i++)p.add(new Panel.Point(71+73*i+(i>=3?1:0),164,135));
        return p;
    }
    public static void main(String[] args)throws Exception{
        BufferedImage image=ImageIO.read(new File(args[0],"recorded.png"));
        row(image,690,"R---",true);
        row(image,1035,"R---",false);
        row(image,1380,"---G",true);
        row(image,1725,"--LG",true);
        image=ImageIO.read(new File(args[0],"layouts.png"));
        row(image,806,"R--",true);
        row(image,1380,"--L-G",true);
        row(image,1954,"--L--T",true);
        for(int n=2;n<=7;n++){
            List<Panel.Point> points=nodes(n);
            Collections.reverse(points);
            Panel panel=Panel.find(points,0,1080);
            if(n<3 || n>6)check(panel==null,"unsupported row "+n);
            else {
                check(panel!=null && panel.lamps.length==n,"row "+n);
                check(panel.nearTime(71+73*n,165) && !panel.nearTime(71+73*n,310),"time "+n);
            }
        }
        List<Panel.Point> p=nodes(5);p.remove(1);
        check(Panel.find(p,0,1080)==null,"gap");
        p=nodes(3);
        for(int i=0;i<4;i++)p.add(new Panel.Point(71+73*i,320,135));
        check(Panel.find(p,0,1080)==null,"two panels");
        int[] px=new int[35*35];
        Arrays.fill(px,0xffffb427);
        check(Panel.symbol(px,35)=='Y',"amber");
        Arrays.fill(px,0,600,0xff44ff55);
        check(Panel.symbol(px,35)=='?', "mixed");
        System.out.println("PanelTest OK  7 rendered examples, 3-6 positions, number bounds, ambiguous rows, mixed colours");
    }
}
