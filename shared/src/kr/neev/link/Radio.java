package kr.neev.link;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.os.SystemClock;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Secure Classic Bluetooth. Both ends require a locally selected, already bonded peer. */
public final class Radio extends Thread {
    public interface Endpoint extends Wire.Source, Wire.Screen {
        void update(Radio from, Wire.Frame frame, int screen, String message);
    }
    private static final Wire.Clock CLOCK = new Wire.Clock() {
        public long now() { return SystemClock.elapsedRealtime(); }
    };
    private final String address;
    private final Endpoint endpoint;
    private final boolean car;
    private volatile boolean stopped;
    private volatile BluetoothServerSocket server;
    private volatile BluetoothSocket socket;
    private volatile long timeoutAt;
    private volatile int peerStyle=Styles.DEFAULT;
    private volatile boolean oldReceiver;
    private volatile boolean linked;
    public boolean connected(){return linked && !stopped;}
    public int peerStyle(){return peerStyle;}
    public boolean oldReceiver(){return oldReceiver;}
    public Radio(String selected, boolean receiver, Endpoint owner) {
        super("Signal-" + (receiver ? "car" : "phone"));
        address = selected; car = receiver; endpoint = owner;
    }
    public static List<BluetoothDevice> bonded() {
        List<BluetoothDevice> list = new ArrayList<BluetoothDevice>();
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a != null && a.isEnabled()) {
            java.util.Set<BluetoothDevice> bonded=a.getBondedDevices();
            if(bonded!=null)list.addAll(bonded);
        }
        return list;
    }
    public static String label(BluetoothDevice d) {
        String n = d.getName(), addr = d.getAddress();
        return (n == null || n.length() == 0 ? "Bluetooth" : n) + "  ·  " + addr.substring(Math.max(0,addr.length()-5));
    }
    private static void close(Closeable s) {
        if (s != null) try { s.close(); } catch (Exception ignored) {}
    }
    public void halt() {
        stopped = true;
        interrupt();
        new Thread("Signal-close") {
            public void run() { close(socket); close(server); }
        }.start();
    }
    private void report(String message) {
        linked=false;
        oldReceiver=false;
        if (!stopped) endpoint.update(this, Wire.EMPTY, Wire.HIDDEN, message);
    }
    private void open(BluetoothAdapter a, BluetoothDevice paired) throws IOException {
        if (car) {
            server = a.listenUsingRfcommWithServiceRecord("NEEV Signal", Wire.SERVICE);
            report("휴대폰 연결 대기 중");
            while (!stopped) {
                socket = server.accept();
                BluetoothDevice remote = socket.getRemoteDevice();
                if (Peer.accepts(address, remote.getAddress(),
                        remote.getBondState() == BluetoothDevice.BOND_BONDED)) break;
                close(socket); socket = null;
            }
            close(server); server = null;
        } else {
            report("차량 연결 중");
            socket = paired.createRfcommSocketToServiceRecord(Wire.SERVICE);
            if (stopped) return;
            timeoutAt = CLOCK.now() + 12000;
            socket.connect();
        }
        if (stopped) return;
        if (paired.getBondState() != BluetoothDevice.BOND_BONDED) throw new IOException("bond");
        timeoutAt = CLOCK.now() + 2400;
        Wire.Session wire = new Wire.Session(socket.getInputStream(), new BufferedOutputStream(socket.getOutputStream()), CLOCK);
        while (!stopped) {
            if (car) {
                Wire.Frame frame = wire.poll(endpoint.state());
                peerStyle=wire.peerStyle();
                linked=true;
                if (!stopped) endpoint.update(this, frame, Wire.HIDDEN, "휴대폰 연결됨");
                SystemClock.sleep(Wire.POLL_MS);
            } else {
                int screen = wire.reply(endpoint);
                oldReceiver=wire.legacyCar();
                if (!stopped) endpoint.update(this, Wire.EMPTY, screen, "차량 연결됨");
            }
            timeoutAt = CLOCK.now() + 1800;
        }
    }
    @Override public void run() {
        Thread watchdog = new Thread("Signal-deadline") {
            public void run() {
                while (!stopped) {
                    BluetoothSocket target = socket;
                    long deadline = timeoutAt;
                    if (target != null && deadline != 0 && CLOCK.now() >= deadline
                            && target == socket && deadline == timeoutAt) close(target);
                    SystemClock.sleep(150);
                }
            }
        };
        watchdog.start();
        try {
            while (!stopped) {
                try {
                    BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
                    if (a == null || !a.isEnabled()) report("블루투스를 켜 주세요");
                    else {
                        BluetoothDevice paired = a.getRemoteDevice(address);
                        if (paired.getBondState() != BluetoothDevice.BOND_BONDED) report("페어링을 확인해 주세요");
                        else open(a, paired);
                    }
                } catch (SecurityException e) { report("블루투스 권한이 필요합니다"); }
                catch (IOException | RuntimeException e) { report(car ? "수신 재시도 중" : "차량 응답 대기 중"); }
                finally {
                    timeoutAt = 0;
                    close(socket); socket = null;
                    close(server); server = null;
                }
                if (!stopped) try { Thread.sleep(car ? 1200 : 4000); }
                catch (InterruptedException wake) { break; }
            }
        } finally { stopped = true; }
    }
}
