import kr.neev.link.Wire;
import kr.neev.link.Wire.Frame;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

/** Host-only protocol tests. No Android services, sockets or real-time sleeps. */
public final class WireTest {
    private static final int REQUEST = 0x4e535103, RESPONSE = 0x4e535203;
    private static final int POLL_SIZE = 13, REPLY_SIZE = 29;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    // Run the phone synchronously on flush. Both sessions use the production codecs.
    private static final class Link {
        final PipedInputStream phoneIn = new PipedInputStream();
        final PipedInputStream carIn = new PipedInputStream();
        final Wire.Session phone, car;
        long phoneTime, carTime;
        int delay, received;
        Frame latest;

        Link() throws IOException {
            phone = new Wire.Session(phoneIn, new PipedOutputStream(carIn), () -> phoneTime);
            car = new Wire.Session(carIn, new PipedOutputStream(phoneIn) {
                @Override public void flush() throws IOException {
                    super.flush();
                    check(phoneIn.available() == POLL_SIZE, "request length");
                    received = phone.reply(() -> latest);
                    check(phoneIn.available() == 0 && carIn.available() == REPLY_SIZE, "response length");
                    carTime += delay;
                }
            }, () -> carTime);
        }

        Frame exchange(Frame frame, long now, long sent, int rtt, int screen) throws IOException {
            latest = frame;
            phoneTime = now;
            carTime = sent;
            delay = rtt;
            received = -1;
            Frame result = car.poll(screen);
            check(received == screen && carIn.available() == 0, "return status " + screen);
            return result;
        }
    }

    // The public fixtures retain only relative timing and the resulting signal state.
    // Local 17-column probe logs can be supplied separately via NEEV_SIGNAL_REPLAY_DIR.
    private static String probeState(String[] r) {
        if ("1".equals(r[3])) return "locked";
        if (!"1".equals(r[2]) || !"0".equals(r[3]) || !"2".equals(r[4])
                || !"map".equals(r[5]) || !"15".equals(r[6])) return "hidden";
        return "-".equals(r[15]) ? "hold" : "sample";
    }

    private static void replay(Path file, int rows, int samples, int unknown, int locked,
                               String phases) throws IOException {
        List<String> lines = Files.readAllLines(file);
        check(lines.size() == rows + 1, "unexpected row count " + file.getFileName());
        String header = lines.get(0);
        boolean probe = header.startsWith("epoch_ms,elapsed_ms,interactive,locked,display,root,lamps,seconds,")
                && header.endsWith(",pixels,capture_age_ms");
        check(probe || header.equals("elapsed_ms,state,seconds,pixels,capture_age_ms"),
                "unexpected header " + file.getFileName());
        Link link = new Link();
        long start = 0, previousTime = -1, stamp = 0;
        int seen = 0, missing = 0, locks = 0, seconds = -1;
        String color = "", previous = "";
        StringBuilder sequence = new StringBuilder();
        Frame source = Wire.EMPTY, shown = Wire.EMPTY;
        for (int i = 1; i <= rows; i++) {
            String[] r = lines.get(i).split(",", -1);
            String where = file.getFileName() + " line " + (i + 1);
            check(r.length == (probe ? 17 : 5), "field count " + where);
            long time = Long.parseLong(r[probe ? 1 : 0]);
            if (i == 1 && probe) start = time;
            long elapsed = time - start;
            check(i == 1 ? elapsed == 0 : elapsed > previousTime, "timing " + where);
            previousTime = elapsed;
            long now = 10000 + elapsed, sent = 1000 + elapsed;
            String event = probe ? probeState(r) : r[1];
            if ("locked".equals(event)) locks++;
            if ("locked".equals(event) || "hidden".equals(event)) {
                source = Wire.EMPTY;
                stamp = 0;
            } else if ("sample".equals(event)) {
                color = r[probe ? 15 : 3];
                String countdown = r[probe ? 7 : 2];
                seconds = "-".equals(countdown) ? -1 : Integer.parseInt(countdown);
                stamp = now - Integer.parseInt(r[probe ? 16 : 4]);
                source = Wire.capture(stamp, color, seconds);
                seen++;
                if (seconds == -1) missing++;
                if (!previous.equals(color)) sequence.append(' ').append(color);
                previous = color;
            } else {
                // No new screenshot. Keep the previous stamp and deadline.
                check("hold".equals(event), "unknown event " + where);
            }
            int state = shown.fresh(sent) ? Wire.VISIBLE : Wire.HIDDEN;
            shown = link.exchange(source, now, sent, 35, state);
            long remaining = Wire.TTL - (now - stamp);
            if (stamp == 0 || remaining <= 35) {
                check(shown == Wire.EMPTY, "expected hidden at " + where);
            } else {
                check(shown.stamp == stamp && shown.lights().equals(color) && shown.style == 2
                        && shown.seconds == seconds && shown.until == sent + remaining, where);
            }
        }
        check(seen == samples && missing == unknown && locks == locked, "counts " + file);
        check(sequence.toString().trim().equals(phases), "phases " + sequence);
        System.out.printf("%s OK  rows=%d samples=%d noSeconds=%d locked=%d%n",
                file.getFileName(), rows, seen, missing, locks);
    }

    private static void layouts() throws IOException {
        String[] names = {"red", "amber", "green", "arrow+green"};
        String[] patterns = {"R---", "-Y--", "---G", "--LG"};
        for (int i = 0; i < names.length; i++) {
            Frame f = Wire.capture(20, names[i], 4);
            check(f.code == i + 1 && patterns[i].equals(Wire.layout(f.lights())),
                    "legacy layout " + names[i]);
            Frame packed = Wire.capture(20, patterns[i], 4);
            check(packed.code == f.code && packed.lights().equals(names[i]),
                    "legacy code " + patterns[i]);
        }

        Link link = new Link();
        long phone = 7000000, car = 200;
        String[] cases = {"R--", "-Y-", "--G", "R---", "--L-", "--LG", "--L-G",
                "R----", "---G--", "--L--T", "-----T"};
        for (String layout : cases) {
            int seconds = layout.indexOf('Y') >= 0 ? -1 : 17;
            Frame source = Wire.capture(phone, layout, seconds);
            check(source != Wire.EMPTY && layout.equals(Wire.layout(layout)), "capture " + layout);
            Frame shown = link.exchange(source, phone + 60, car, 40, Wire.HIDDEN);
            check(layout.equals(Wire.layout(shown.lights())) && shown.code == source.code
                    && shown.seconds == seconds && shown.until == car + Wire.TTL - 60, "show " + layout);
            check(link.exchange(Wire.EMPTY, phone + 260, car + 200, 10, Wire.VISIBLE)
                    == Wire.EMPTY, "clear " + layout);
            check(link.exchange(source, phone + 460, car + 400, 10, Wire.HIDDEN)
                    == Wire.EMPTY, "replay after clear " + layout);
            phone += 600;
            car += 600;
        }
        Frame six = Wire.capture(phone, "--L--T", 14);
        Frame shown = link.exchange(six, phone + 50, car, 20, Wire.VISIBLE);
        check(link.exchange(six, phone + 250, car + 250, 20, Wire.VISIBLE).until == shown.until,
                "duplicate layout extended expiry");
        check(link.exchange(six, phone + Wire.TTL, car + Wire.TTL, 10, Wire.VISIBLE)
                == Wire.EMPTY, "six-lamp expiry");
        // A leading one and six three-bit values, expressed as octal digits.
        check(six.code == 01004005 && "--L--T".equals(raw(reply(1, 10, 2, 01004005, 14)).poll(0).lights()),
                "big-endian four-byte code");
        check("좌회전 + 우회전".equals(Wire.describe(six.lights())), "arrow directions");

        for (String bad : new String[] {null, "", "R-", "R------", "---", "------", "r--", "R--?",
                "--L G", "--L-XT", "R-G", "RY--", "-Y-G-", "--LL--", "T----T", "R--R"}) {
            check("".equals(Wire.layout(bad)) && Wire.capture(10, bad, 7) == Wire.EMPTY,
                    "invalid layout " + bad);
        }
        int valid = 0;
        for (int width = 3; width <= 6; width++) valid += enumerate("", width);
        check(valid == 1196, "valid layout count " + valid);
        System.out.printf("Layouts OK  legacy=%d exchanges=%d valid=%d widths=3/4/5/6%n",
                names.length, cases.length, valid);
    }

    // Check every 3–6 lens arrangement against rules independent of the wire packing.
    private static int enumerate(String row, int remaining) {
        if (remaining > 0) {
            int valid = 0;
            for (char lens : "-RYGLT".toCharArray()) valid += enumerate(row + lens, remaining - 1);
            return valid;
        }
        int circles = 0, left = 0, right = 0;
        for (char lens : row.toCharArray()) {
            if (lens == 'L') left++;
            else if (lens == 'T') right++;
            else if (lens != '-') circles++;
        }
        boolean valid = circles + left + right > 0 && circles <= 1 && left <= 1 && right <= 1;
        Frame f = Wire.capture(10, row, 8);
        check(valid ? row.equals(Wire.layout(f.lights())) : f == Wire.EMPTY, row);
        return valid ? 1 : 0;
    }

    private static void timing() throws IOException {
        Frame red = Wire.capture(10000, "red", 42);
        Link link = new Link();
        Frame first = link.exchange(red, 10100, 400, 40, Wire.HIDDEN);
        check(first.until == 400 + Wire.TTL - 100 && first.fresh(first.until - 1)
                && !first.fresh(first.until), "car-local expiry");
        Frame again = link.exchange(red, 10300, 650, 15, Wire.VISIBLE);
        check(again.until == first.until && again.seconds == 42, "duplicate extended expiry");
        check(link.exchange(Wire.EMPTY, 10400, 750, 10, Wire.OFF_MAP) == Wire.EMPTY, "hide");
        check(link.exchange(red, 10500, 850, 10, Wire.OVERLAY_ERROR) == Wire.EMPTY, "reappeared");
        Frame green = Wire.capture(10600, "green", -1);
        Frame received = link.exchange(green, 10600, 950, 10, Wire.HIDDEN);
        check(received.seconds == -1 && received.lights().equals("green"), "missing seconds");

        link = new Link();
        long car = 9000000000L;
        check(link.exchange(red, 9999, car, 1, 0) == Wire.EMPTY, "future sample");
        check(link.exchange(red, 10000, car + 1, Wire.MAX_RTT, 0).until == car + 1 + Wire.TTL,
                "RTT boundary and clock offset");
        check(link.exchange(red, 10000 + Wire.TTL - 10, car + Wire.TTL - 9, 10, 1)
                == Wire.EMPTY, "expired in transit");
        check(new Link().exchange(red, 10000 + Wire.TTL, car + Wire.TTL + 1, 0, 0)
                == Wire.EMPTY, "expired at source");
        link = new Link();
        check(link.exchange(red, 10000, 1000, Wire.MAX_RTT + 1, 0) == Wire.EMPTY, "slow reply");
        check(link.exchange(red, 10800, 1800, 20, 0) == Wire.EMPTY, "slow duplicate");
        check(link.exchange(Wire.capture(11000, "green", 1), 11000, 2000, 20, 0).code == 3,
                "recovery after slow reply");
        check(link.exchange(Wire.capture(11200, "amber", -1), 11200, 2200, -1, 1)
                == Wire.EMPTY, "clock reversed");
    }

    private interface Attempt { void run() throws IOException; }

    private static void reject(String label, Attempt attempt) {
        try {
            attempt.run();
            throw new AssertionError("accepted " + label);
        } catch (IOException expected) {
            // Malformed and incomplete inputs must never produce a usable frame.
        }
    }

    private static Wire.Session raw(byte[] bytes) {
        return new Wire.Session(new ByteArrayInputStream(bytes), new ByteArrayOutputStream(), () -> 20);
    }

    private static byte[] reply(long serial, long stamp, int age, int code, int seconds) {
        return reply(serial, stamp, age, code, seconds, 2);
    }

    private static byte[] reply(long serial, long stamp, int age, int code, int seconds, int style) {
        return ByteBuffer.allocate(REPLY_SIZE).putInt(RESPONSE).putLong(serial).putLong(stamp)
                .putShort((short) age).putInt(code).putShort((short) seconds).put((byte) style).array();
    }

    private static byte[] request(int status) {
        return ByteBuffer.allocate(POLL_SIZE).putInt(REQUEST).putLong(1).put((byte) status).array();
    }

    private static byte[] phoneReply(byte[] poll, Frame source) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Wire.Session phone = new Wire.Session(new ByteArrayInputStream(poll), out, () -> 20);
        check(phone.reply(() -> source) == Wire.VISIBLE, "phone received visible status");
        return out.toByteArray();
    }

    private static void versions() throws IOException {
        Frame red = Wire.capture(12, "red", 5, 6);
        byte[] poll = request(Wire.VISIBLE);
        byte[] response = reply(1, 12, 8, 1, 5, 6);
        check(Arrays.equals(phoneReply(poll, red), response), "v3 phone response bytes");
        check(Arrays.equals(phoneReply(poll, Wire.EMPTY), reply(1, 0, 0, 0, -1, 2)),
                "v3 empty response bytes");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Wire.Session car = new Wire.Session(new ByteArrayInputStream(response), out, () -> 500);
        check(car.poll(Wire.VISIBLE).style == 6 && Arrays.equals(out.toByteArray(), poll),
                "v3 car request bytes");

        // A v2 car never expects the style byte, even when the phone selected a custom style.
        byte[] oldPoll = ByteBuffer.allocate(13).putInt(0x4e535102).putLong(1).put((byte) 1).array();
        byte[] oldReply = ByteBuffer.allocate(28).putInt(0x4e535202).putLong(1).putLong(12)
                .putShort((short) 8).putInt(1).putShort((short) 5).array();
        check(Arrays.equals(phoneReply(oldPoll, red), oldReply), "v2 phone response bytes");
        reject("v2 reply on v3 car", () -> raw(oldReply).poll(Wire.VISIBLE));
        byte[] padded = Arrays.copyOf(oldReply, REPLY_SIZE);
        padded[REPLY_SIZE - 1] = 6;
        reject("v2 header with v3 payload", () -> raw(padded).poll(Wire.VISIBLE));
    }

    private static void styles() throws IOException {
        check(Wire.capture(12, "red", 5).style == 2, "default style");
        check(Wire.capture(12, "---", 5, 6) == Wire.EMPTY, "styled empty capture");
        for (int style : new int[] {Integer.MIN_VALUE, -1, 0, 7, 255, Integer.MAX_VALUE}) {
            Frame corrected = Wire.capture(12, "red", 5, style);
            check(corrected.code == 1 && corrected.seconds == 5 && corrected.style == 2,
                    "capture style fallback " + style);
        }
        for (int style : new int[] {0, 7, 127, 128, 255}) {
            reject("invalid style " + style, () -> raw(reply(1, 12, 8, 1, 5, style)).poll(1));
            reject("invalid empty style " + style, () -> raw(reply(1, 0, 0, 0, -1, style)).poll(1));
        }

        Link link = new Link();
        long deadline = 500 + Wire.TTL - 50;
        for (int style = 1; style <= 6; style++) {
            Frame source = Wire.capture(10000, "--L--T", 18, style);
            // The car clock advances more between polls, so recalculating would extend expiry.
            Frame shown = link.exchange(source, 10050 + 180 * (style - 1),
                    500 + 190 * (style - 1), 10, Wire.VISIBLE);
            check(source.style == style && shown.style == style && shown.until == deadline
                    && shown.stamp == 10000 && shown.seconds == 18 && "--L--T".equals(shown.lights()),
                    "style-only update " + style);
        }
        Frame changed = Wire.capture(10000, "--L--T", 18, 1);
        check(link.exchange(changed, 11400, deadline - 10, 10, Wire.VISIBLE) == Wire.EMPTY,
                "style change at expiry");
        check(link.exchange(changed, 11450, deadline + 40, 10, Wire.HIDDEN) == Wire.EMPTY,
                "style change revived expired sample");
        System.out.println("Styles OK  styles=1..6 default=2 v3=29B v2=28B");
    }

    private static void invalid() throws IOException {
        check(Wire.capture(0, "green", 1) == Wire.EMPTY
                && Wire.capture(Long.MAX_VALUE, "red", 1) == Wire.EMPTY
                && Wire.capture(12, "unknown", 1) == Wire.EMPTY, "invalid capture");
        for (int n : new int[] {-2, 0, 1000}) {
            check(Wire.capture(12, "red", n).seconds == -1, "invalid countdown " + n);
            reject("wire countdown " + n, () -> raw(reply(1, 12, 0, 1, n)).poll(0));
        }
        check(raw(reply(1, 12, 0, 1, 999)).poll(0).seconds == 999, "maximum countdown");
        byte[] valid = reply(1, 12, 0, 1, 5);
        check(raw(valid).poll(0).lights().equals("red"), "reference packet");
        Wire.Session replay = raw(ByteBuffer.allocate(2 * REPLY_SIZE).put(valid).put(valid).array());
        check(replay.poll(0).seconds == 5, "first reply");
        reject("reused reply serial", () -> replay.poll(1));
        for (int i = 0; i < valid.length; i++) {
            byte[] prefix = Arrays.copyOf(valid, i);
            reject("truncated reply " + i, () -> raw(prefix).poll(0));
        }
        valid[3] = 1;
        reject("v1 reply header", () -> raw(valid).poll(0));
        // Invalid symbol, all off, conflicting circles, and a second encoding of the short red code.
        for (int code : new int[] {01006, 01000, 01103, 011000, -1, 1 << 19, Integer.MAX_VALUE}) {
            reject("invalid packed code " + code, () -> raw(reply(1, 12, 0, code, 1)).poll(0));
        }
        for (byte[] bad : new byte[][] {reply(0, 12, 0, 1, 1), reply(2, 12, 0, 1, 1),
                reply(1, 12, Wire.TTL, 1, 1), reply(1, 0, 0, 1, 1), reply(1, 12, 0, 5, 1),
                reply(1, 12, 0, 0, -1), reply(1, 0, 1, 0, -1), reply(1, 0, 0, 0, 1)}) {
            reject(Arrays.toString(bad), () -> raw(bad).poll(0));
        }
        for (int status : new int[] {4, 255}) {
            reject("bad screen status", () -> raw(request(status)).reply(() -> Wire.EMPTY));
        }
        byte[] poll = request(Wire.OFF_MAP);
        Wire.Session phone = raw(ByteBuffer.allocate(2 * POLL_SIZE).put(poll).put(poll).array());
        check(phone.reply(() -> Wire.EMPTY) == Wire.OFF_MAP, "reference request");
        reject("reused request serial", () -> phone.reply(() -> Wire.EMPTY));
        reject("truncated request", () -> raw(Arrays.copyOf(poll, POLL_SIZE - 1)).reply(() -> Wire.EMPTY));
        poll[3] = 1;
        reject("v1 request header", () -> raw(poll).reply(() -> Wire.EMPTY));
        for (Frame altered : new Frame[] {Wire.capture(99, "red", 4), Wire.capture(100, "green", 4),
                Wire.capture(100, "red", 3)}) {
            Link link = new Link();
            link.exchange(Wire.capture(100, "red", 4), 100, 1000, 5, 0);
            reject("reordered or changed sample", () -> link.exchange(altered, 300, 1200, 5, 1));
        }
    }

    public static void main(String[] args) throws IOException {
        Path data = Paths.get(args[0]);
        replay(data.resolve("curtain_run.csv"), 615, 237, 31, 0,
                "red green arrow+green amber red green arrow+green amber red");
        replay(data.resolve("measurements.csv"), 444, 104, 10, 110, "red arrow+green amber red");
        layouts();
        versions();
        styles();
        timing();
        invalid();
        System.out.println("WireTest OK  timing, status, duplicates, malformed and truncated packets");
    }
}
