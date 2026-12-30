package kr.neev.link;

/** A paired device may be linked over Bluetooth without having a live NEEV session. */
public final class Peer {
    public static boolean matches(String selected, String address) {
        return selected!=null && !selected.isEmpty() && selected.equalsIgnoreCase(address);
    }

    public static boolean accepts(String selected, String remote, boolean bonded) {
        return bonded && matches(selected, remote);
    }

    public final boolean selected, linked, online;
    public final String status;
    public final int rank;

    public Peer(String address, String choice, String session, boolean phone, Boolean bluetooth) {
        selected = matches(choice, address);
        linked = selected && matches(session, address);
        online = linked || Boolean.TRUE.equals(bluetooth);
        String state = linked ? "NEEV 신호등 연결됨"
                : online ? "블루투스 연결됨"
                : bluetooth == null ? "연결 상태 미확인" : "블루투스 연결 안 됨";
        status = (phone ? "휴대폰" : "등록 기기") + "  ·  " + state;
        rank = (linked ? 0 : online ? 4 : 8) + (phone ? 0 : 2) + (selected ? 0 : 1);
    }
}
