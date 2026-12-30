import kr.neev.link.Styles;
import kr.neev.link.Wire;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;

/** Checks the shared rendering plan and sprite coordinates without Android. */
public final class StylesTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void sample(String input, String row, String positions, String label) {
        String active = row.replace("-", "");
        for (int style = 1; style <= 6; style++) {
            String where = input + " / " + Styles.title(style);
            boolean condensed = style == Styles.COMPACT || style == Styles.TEXT;
            Styles.Plan plan = Styles.plan(input, 999, style);
            check(plan != null && plan.style == style && plan.seconds == 999
                    && row.equals(plan.row), "plan " + where);
            check((condensed ? active : positions).equals(plan.symbols), "symbols " + where);
            check((style == Styles.TEXT ? label : "").equals(plan.label), "caption " + where);
            StringBuilder lit = new StringBuilder();
            for (int i = 0; i < plan.symbols.length(); i++) {
                int x = plan.first + i * plan.pitch;
                check(x >= 32 && x + 32 <= plan.panel, "clipped lamp " + where);
                check(plan.lit(i) == (condensed || row.charAt(i) != '-'), "lit index " + where);
                if (plan.lit(i)) lit.append(plan.symbols.charAt(i));
            }
            check(active.equals(lit.toString()), "missing or phantom indication " + where);
            Styles.Plan noTimer = Styles.plan(input, -1, style);
            check(noTimer.seconds == -1 && noTimer.width == plan.panel
                    && noTimer.measuredWidth == plan.measuredWidth
                    && plan.width == plan.measuredWidth && plan.width == plan.panel + 118,
                    "timer space " + where);
        }
    }

    private static void plans() {
        sample("R--", "R--", "RYG", "적색");
        sample("-Y-", "-Y-", "RYG", "황색");
        sample("--G", "--G", "RYG", "직진");
        sample("--T", "--T", "--T", "우회전");
        sample("red", "R---", "RYLG", "적색");
        sample("amber", "-Y--", "RYLG", "황색");
        sample("green", "---G", "RYLG", "직진");
        sample("arrow+green", "--LG", "RYLG", "좌회전·직진");
        sample("---T", "---T", "---T", "우회전");
        sample("---G-", "---G-", "---G-", "직진");
        sample("--L-G", "--L-G", "--L-G", "좌회전·직진");
        sample("--L--T", "--L--T", "--L--T", "좌회전·우회전");
        sample("-GL--T", "-GL--T", "-GL--T", "직진·좌회전·우회전");
        check(Styles.plan("red", 1, Styles.RING).width == 346, "default four-lamp width");
        check(Styles.plan("red", 1, Styles.COMPACT).width < 346, "compact width");
        for (String bad : new String[] {null, "", "---", "R-", "R------", "-X-", "R-G", "-LL--"}) {
            check(Styles.plan(bad, 1, Styles.TEXT) == null, "invalid layout " + bad);
        }
        for (int bad : new int[] {-2, 0, 1000}) {
            check(Styles.plan("red", bad, Styles.LENS) == null, "invalid seconds " + bad);
        }
        for (int bad : new int[] {0, 7}) {
            check(!Styles.valid(bad) && Styles.plan("green", 1, bad).style == Styles.RING,
                    "invalid style fallback " + bad);
        }
    }

    // Rows are designs A–F. Each has unlit then lit R/Y/left/G sprites.
    // The renderer mirrors the left arrow for a right turn.
    private static void atlas(File file) throws IOException {
        BufferedImage sheet = ImageIO.read(file);
        check(sheet != null && sheet.getWidth() == 1024 && sheet.getHeight() == 960
                && sheet.getColorModel().hasAlpha(), "atlas dimensions or transparency");
        for (int style = 1; style <= 6; style++) {
            for (int column = 0; column < 8; column++) {
                if (style >= Styles.COMPACT && column < 4) continue; // These plans only draw lit lamps.
                int visible = 0, colored = 0, upperLeft = 0, upperRight = 0;
                for (int y = 0; y < 128; y++) {
                    for (int x = 0; x < 128; x++) {
                        int pixel = sheet.getRGB(column * 128 + x, (style - 1) * 128 + y);
                        if ((pixel >>> 24) < 128) continue;
                        visible++;
                        int r = (pixel >>> 16) & 255, g = (pixel >>> 8) & 255, b = pixel & 255;
                        if (column == 4 && r > g + 70 && r > b + 70) colored++;
                        if (column == 5 && r > 160 && g > 100 && g > b + 60) colored++;
                        if (column >= 6 && g > r + 60 && g > b + 20) {
                            colored++;
                            if (y < 48 && x < 64) upperLeft++;
                            if (y < 48 && x >= 64) upperRight++;
                        }
                    }
                }
                String where = "style " + style + " column " + column;
                check(visible > 300 && visible < 128 * 128, "empty or opaque sprite " + where);
                if (column >= 4) check(colored > 150, "wrong lamp color " + where);
                if (column == 6) check(upperLeft > upperRight, "left arrow orientation " + where);
            }
        }

        // Seven-segment digits below the lamp rows, ordered clockwise with the centre last.
        int[] x = {28, 48, 48, 28, 8, 8, 28}, y = {10, 26, 68, 84, 68, 26, 47};
        int[] masks = {0x3f, 0x06, 0x5b, 0x4f, 0x66, 0x6d, 0x7d, 0x07, 0x7f, 0x6f};
        for (int digit = 0; digit <= 9; digit++) {
            int mask = 0;
            for (int i = 0; i < x.length; i++) {
                int pixel = sheet.getRGB(digit % 5 * 64 + x[i], 768 + digit / 5 * 96 + y[i]);
                if ((pixel >>> 24) > 128 && (pixel & 255) > 180) mask |= 1 << i;
            }
            check(mask == masks[digit], "LED digit " + digit + " mask " + mask);
        }
    }

    private static final class Selection implements Wire.StyledSource {
        Wire.Frame frame = Wire.EMPTY;
        int design = Styles.COMPACT;
        public Wire.Frame latest() { return frame; }
        public int style() { return design; }
    }

    private static void preferences() throws IOException {
        ByteBuffer requests = ByteBuffer.allocate(3 * 13);
        for (int serial = 1; serial <= 3; serial++) {
            requests.putInt(0x4e535103).putLong(serial).put((byte) Wire.HIDDEN);
        }
        ByteArrayOutputStream replies = new ByteArrayOutputStream();
        Wire.Session phone = new Wire.Session(new ByteArrayInputStream(requests.array()), replies, () -> 1100);
        Selection source = new Selection();
        phone.reply(source);
        source.frame = Wire.capture(1000, "red", 9);
        phone.reply(source);
        source.design = Styles.TEXT;
        phone.reply(source);

        long[] clock = {200};
        Wire.Session car = new Wire.Session(new ByteArrayInputStream(replies.toByteArray()),
                new ByteArrayOutputStream(), () -> clock[0]);
        check(car.poll(Wire.HIDDEN) == Wire.EMPTY && car.peerStyle() == Styles.COMPACT,
                "style changed without a visible signal");
        clock[0] += 100;
        Wire.Frame before = car.poll(Wire.HIDDEN);
        clock[0] += 100;
        Wire.Frame after = car.poll(Wire.HIDDEN);
        check(before.style == Styles.COMPACT && after.style == Styles.TEXT && car.peerStyle() == Styles.TEXT
                && before.stamp == 1000 && after.stamp == before.stamp && after.until == before.until
                && after.seconds == 9 && after.lights().equals("red"), "style override extended expiry");
    }

    public static void main(String[] args) throws IOException {
        plans();
        atlas(new File(args[0]));
        preferences();
        System.out.println("StylesTest OK  designs=6 widths=3/4/5/6 sprites=40 digits=10 styledSource");
    }
}
