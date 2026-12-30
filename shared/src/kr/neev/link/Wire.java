package kr.neev.link;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/** One outstanding car poll. Fixed-size, bounded replies never contain text or coordinates. */
public final class Wire {
    private Wire() {}
    public static final UUID SERVICE = UUID.fromString("5aa026ff-dff1-49fe-b235-6ffdd7e19853");
    public static final int TTL = 1500, MAX_RTT = 700, POLL_MS = 200;
    private static final int REQUEST = 0x4e535103, RESPONSE = 0x4e535203;
    private static final int OLD_REQUEST = 0x4e535102, OLD_RESPONSE = 0x4e535202;
    public static final int HIDDEN = 0, VISIBLE = 1, OFF_MAP = 2, OVERLAY_ERROR = 3;
    private static final String[] NAMES = {"", "red", "amber", "green", "arrow+green"};

    private static final String[] KNOWN = {"","R---","-Y--","---G","--LG"};
    private static final String SYMBOLS = "-RYGLT";

    /** Left-to-right lens positions. Only validated symbols travel over the link. */
    public static String layout(String name) {
        if (name == null) return "";
        for (int i=1;i<NAMES.length;i++) if (name.equals(NAMES[i])) return KNOWN[i];
        if (name.length()<3 || name.length()>6) return "";
        int bits=0;
        for (int i=0;i<name.length();i++) {
            int symbol=SYMBOLS.indexOf(name.charAt(i));
            if(symbol<0)return "";
            if(symbol==0)continue;
            if((bits & (1<<symbol))!=0)return "";
            bits |= 1<<symbol;
        }
        if (bits==0 || Integer.bitCount(bits & 14)>1) return "";
        return name;
    }

    public static String describe(String lights) {
        String row=layout(lights);
        StringBuilder text=new StringBuilder();
        for(int i=0;i<row.length();i++){
            char c=row.charAt(i);
            if(c=='-')continue;
            if(text.length()>0)text.append(" + ");
            text.append(c=='R'?"적색":c=='Y'?"황색":c=='L'?"좌회전":c=='T'?"우회전":"녹색");
        }
        return text.toString();
    }

    private static int encode(String raw) {
        String row=layout(raw);
        if(row.length()==0)return 0;
        for(int i=1;i<KNOWN.length;i++)if(KNOWN[i].equals(row))return i;
        int code=1;
        for(int i=0;i<row.length();i++)code=(code<<3)|SYMBOLS.indexOf(row.charAt(i));
        return code;
    }
    private static String decode(int code) {
        if(code>=0 && code<NAMES.length)return NAMES[code];
        if(code<512 || code>=(1<<19))return "";
        StringBuilder value=new StringBuilder(6);
        while(code>1 && value.length()<6){
            int v=code & 7;
            if (v>=SYMBOLS.length())return "";
            value.append(SYMBOLS.charAt(v));code>>>=3;
        }
        return code==1?layout(value.reverse().toString()):"";
    }

    public interface Clock { long now(); }
    public interface Source { Frame latest(); }
    public interface StyledSource extends Source { int style(); }
    public interface Screen { int state(); }

    public static final class Frame {
        public final long stamp, until;
        public final int code, seconds, style;
        private Frame(long stamp, long until, int code, int seconds, int style) {
            this.stamp = stamp; this.until = until; this.code = code; this.seconds = seconds;
            this.style = Styles.normalize(style);
        }
        public String lights() { return decode(code); }
        public boolean fresh(long now) { return code != 0 && now < until; }
    }

    public static final Frame EMPTY = new Frame(0, 0, 0, -1, Styles.DEFAULT);

    public static Frame capture(long stamp, String lights, int seconds) {
        return capture(stamp, lights, seconds, Styles.DEFAULT);
    }
    public static Frame capture(long stamp, String lights, int seconds, int style) {
        if (stamp <= 0 || stamp > Long.MAX_VALUE - TTL) return EMPTY;
        int code=encode(lights);
        return code==0 ? EMPTY : new Frame(stamp,stamp + TTL,code,seconds >= 1 && seconds <= 999 ? seconds : -1,style);
    }

    public static final class Session {
        private final DataInputStream in;
        private final DataOutputStream out;
        private final Clock clock;
        private long serial;
        private Frame last = EMPTY;
        private long high;
        private int requestVersion;
        private int peerStyle = Styles.DEFAULT;
        public int peerStyle(){return peerStyle;}
        public boolean legacyCar(){return requestVersion==OLD_REQUEST;}
        public Session(InputStream input, OutputStream output, Clock clock) {
            this.in = new DataInputStream(input); this.out = new DataOutputStream(output);
            this.clock = clock;
        }

        /** Phone side. Repeated polls do not turn old screen samples into fresh ones. */
        public int reply(Source source) throws IOException {
            int header=in.readInt();
            if ((header!=REQUEST && header!=OLD_REQUEST) || (requestVersion!=0 && header!=requestVersion)
                    || in.readLong()!=++serial) throw new IOException("poll");
            requestVersion=header;
            int screen = in.readUnsignedByte();
            if (screen > OVERLAY_ERROR) throw new IOException("status");
            Frame frame = source.latest();
            long now = clock.now();
            if (!frame.fresh(now) || frame.stamp > now) frame = EMPTY;
            // The car initiates each exchange. An older car still gets the exact v2 format.
            out.writeInt(legacyCar()?OLD_RESPONSE:RESPONSE); out.writeLong(serial); out.writeLong(frame.stamp);
            out.writeShort(frame == EMPTY ? 0 : (int)(now - frame.stamp));
            out.writeInt(frame.code); out.writeShort(frame.seconds);
            if(!legacyCar()){
                int style=source instanceof StyledSource?((StyledSource)source).style():frame.style;
                out.writeByte(Styles.normalize(style));
            }
            out.flush();
            return screen;
        }

        /** Car side. The car's monotonic clock measures the whole round trip as an upper bound. */
        public Frame poll(int screen) throws IOException {
            long sent = clock.now();
            out.writeInt(REQUEST); out.writeLong(++serial); out.writeByte(screen); out.flush();
            if (in.readInt() != RESPONSE || in.readLong() != serial) throw new IOException("reply");
            long stamp = in.readLong();
            int age = in.readUnsignedShort(), code = in.readInt(), seconds = in.readShort();
            int style = in.readUnsignedByte();
            long now = clock.now();
            if (!Styles.valid(style) || (code != 0 && encode(decode(code)) != code) || (seconds != -1 && (seconds < 1 || seconds > 999))
                    || (code == 0 && (stamp != 0 || age != 0 || seconds != -1))
                    || (code != 0 && (stamp <= 0 || age >= TTL))) throw new IOException("frame");
            // Preview preferences can change with no visible light. Never refresh a sample's TTL.
            peerStyle=style;
            if (code == 0) return last = EMPTY;
            if (stamp == high && last == EMPTY) return EMPTY;
            if (stamp < high || (stamp == high && (last.code != code || last.seconds != seconds)))
                throw new IOException("reordered");
            long deadline = sent + TTL - age;
            if (stamp == high) deadline = Math.min(deadline, last.until);
            high = stamp;
            if (now < sent || now - sent > MAX_RTT || deadline <= now) return last = EMPTY;
            return last = new Frame(stamp, deadline, code, seconds,style);
        }
    }
}
