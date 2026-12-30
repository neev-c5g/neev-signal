package kr.neev.link;

/** Stable wire IDs. Never reorder a published design. */
public final class Styles {
    public static final int LENS=1, RING=2, LED=3, OUTLINE=4, COMPACT=5, TEXT=6;
    public static final int DEFAULT=RING;
    public static final String KEY="popup_style";
    private static final String[] NAMES={"", "A · 렌즈형", "B · 점등 테두리형", "C · LED형",
            "D · 윤곽형", "E · 소형", "F · 문자 병기형"};
    private Styles(){}
    public static boolean valid(int value){return value>=LENS && value<=TEXT;}
    public static int normalize(int value){return valid(value)?value:DEFAULT;}
    public static String title(int value){return NAMES[normalize(value)];}

    /** Neutral unlit lenses for unknown arrangements. Never invent a turn indication. */
    static String positions(String row) {
        String standard=row.length()==3?"RYG":row.length()==4?"RYLG":"";
        for(int i=0;i<standard.length();i++)
            if(row.charAt(i)!='-' && row.charAt(i)!=standard.charAt(i)) return row;
        return standard.isEmpty()?row:standard;
    }
    static String caption(String row) {
        StringBuilder words=new StringBuilder();
        for(int i=0;i<row.length();i++){
            char v=row.charAt(i);
            if(v=='-')continue;
            if(words.length()>0)words.append('·');
            words.append(v=='R'?"적색":v=='Y'?"황색":v=='L'?"좌회전":v=='T'?"우회전":"직진");
        }
        return words.toString();
    }
    public static final class Plan {
        public final String row, symbols, label;
        public final int style, seconds, first, pitch, panel, width, measuredWidth;
        Plan(String valid,int remaining,int design){
            row=valid;
            style=normalize(design);
            seconds=remaining;
            boolean compact=style==COMPACT, text=style==TEXT;
            symbols=compact||text?row.replace("-",""):positions(row);
            label=text?caption(row):"";
            first=text?32:compact?40:36;
            pitch=text?39:compact?56:52;
            int count=symbols.length();
            panel=text?Math.max(228,first+(count-1)*pitch+42+label.length()*21):
                    2*first+(count-1)*pitch;
            width=panel+(seconds>0?118:0);
            measuredWidth=panel+118;
        }
        public boolean lit(int index){
            return style==COMPACT || style==TEXT || row.charAt(index)!='-';
        }
    }
    public static Plan plan(String lights,int seconds,int design){
        String row=Wire.layout(lights);
        if(row.isEmpty() || (seconds!=-1 && (seconds<1 || seconds>999)))return null;
        return new Plan(row,seconds,design);
    }
}
