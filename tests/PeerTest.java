import kr.neev.link.Peer;

public final class PeerTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        // Same visible address suffix. Only the full selected address is authoritative.
        String a="02:00:01:11:AA:BB", b="02:00:02:11:AA:BB";
        check(Peer.accepts(a, a.toLowerCase(java.util.Locale.ROOT), true));
        check(!Peer.accepts(a,b,true) && !Peer.accepts(b,a,true));
        check(!Peer.accepts(a,a,false) && !Peer.accepts("",a,true));
        check(!Peer.accepts(null,a,true) && !Peer.accepts(a,null,true));
        Peer active=new Peer(a,a,a,true,null);
        Peer audio=new Peer(b,a,a,true,true);
        Peer waiting=new Peer(b,b,"",true,null);
        Peer offline=new Peer(a,b,"",true,false);
        Peer previous=new Peer(a,b,a,true,true);
        Peer other=new Peer(a,b,"",false,true);
        check(active.selected && active.linked && active.online && active.status.contains("NEEV"));
        check(audio.online && !audio.selected && !audio.linked && !audio.status.contains("NEEV"));
        check(waiting.selected && !waiting.online && waiting.status.contains("미확인"));
        check(!offline.online && !offline.selected && offline.status.contains("연결 안 됨"));
        check(!previous.linked && !previous.selected);
        check(active.rank < audio.rank && audio.rank < other.rank && other.rank < waiting.rank);
        System.out.println("PeerTest OK  full address, bond, switching, NEEV vs Bluetooth, unknown status, priority");
    }
}
