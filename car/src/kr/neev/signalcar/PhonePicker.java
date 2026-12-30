package kr.neev.signalcar;

import android.app.Activity;
import android.app.Dialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AbsListView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import kr.neev.link.Radio;
import kr.neev.link.Peer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** A read-only snapshot of paired devices. Selection is handled by the activity. */
public final class PhonePicker {
    public interface Callback { void select(BluetoothDevice device); }

    private static final int BG = 0xff09131f, PANEL = 0xff122337, BUTTON = 0xff233c55;
    private static final int WHITE = 0xfff4f8ff, MUTED = 0xffb8cbde, MINT = 0xff67ebc9;
    private final Activity activity;
    private final Callback callback;
    private final float scale;

    public PhonePicker(Activity activity, Callback callback) {
        this.activity = activity;
        this.callback = callback;
        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        scale = Math.max(.7f, Math.min(dm.widthPixels / 1240f, dm.heightPixels / 650f));
    }

    public void show(String selectedAddress, String connectedAddress) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                notice("차량에서 블루투스를 사용할 수 없습니다.");
                return;
            }
            if (!adapter.isEnabled()) {
                notice("차량 설정에서 블루투스를 먼저 켜 주세요.");
                return;
            }
            List<BluetoothDevice> paired = Radio.bonded();
            if (paired.isEmpty()) {
                notice("차량 설정에서 휴대폰과 먼저 페어링해 주세요.");
                return;
            }
            Method query = connectionQuery();
            List<Item> items = new ArrayList<>();
            for (BluetoothDevice device : paired) {
                items.add(new Item(device, selectedAddress, connectedAddress, query));
            }
            Collections.sort(items);
            open(items);
        } catch (SecurityException e) {
            notice("NEEV 신호등에 블루투스 권한이 필요합니다.");
        } catch (RuntimeException e) {
            notice("등록 기기 목록을 열 수 없습니다. 차량의 블루투스 설정을 확인해 주세요.");
        }
    }

    // A bonded device is not necessarily connected. Some head units expose
    // a public per-device query, others cannot report this information.
    private static Method connectionQuery() {
        try {
            return BluetoothDevice.class.getMethod("isConnected");
        } catch (NoSuchMethodException | SecurityException e) {
            return null;
        }
    }

    private static Boolean connected(Method query, BluetoothDevice device) {
        if (query == null) return null;
        try {
            Object state = query.invoke(device);
            return state instanceof Boolean ? (Boolean) state : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static boolean phone(BluetoothDevice device) {
        try {
            BluetoothClass type = device.getBluetoothClass();
            return type != null && type.getMajorDeviceClass() == BluetoothClass.Device.Major.PHONE;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static final class Item implements Comparable<Item> {
        final BluetoothDevice device;
        final String name;
        final Peer info;

        Item(BluetoothDevice device, String selectedAddress, String connectedAddress, Method query) {
            this.device = device;
            name = Radio.label(device);
            String address = device.getAddress();
            info = new Peer(address, selectedAddress, connectedAddress, phone(device), connected(query, device));
        }

        @Override public int compareTo(Item other) {
            if (info.rank != other.info.rank) return info.rank - other.info.rank;
            int order = name.compareToIgnoreCase(other.name);
            return order != 0 ? order : device.getAddress().compareTo(other.device.getAddress());
        }
    }

    private void open(List<Item> items) {
        Dialog dialog = new Dialog(activity, android.R.style.Theme_Holo_Dialog_NoActionBar);
        LinearLayout panel = box(true);
        panel.setPadding(px(24), px(20), px(24), px(22));
        panel.setBackground(round(BG));
        LinearLayout header = box(false);
        LinearLayout title = box(true);
        title.addView(text("휴대폰 선택", 31, WHITE, true));
        TextView hint = text("등록 기기 " + items.size() + "대  ·  선택하면 신호 수신을 시작합니다.", 20, MUTED, false);
        hint.setPadding(0, px(6), 0, 0);
        title.addView(hint);
        header.addView(title, flex());
        TextView cancel = text("취소", 24, WHITE, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(pressable(BUTTON));
        cancel.setFocusable(true);
        cancel.setOnClickListener(v -> dialog.dismiss());
        header.addView(cancel, px(124), px(68));
        panel.addView(header, MATCH_PARENT, WRAP_CONTENT);

        ListView list = new ListView(activity);
        list.setDivider(new ColorDrawable(BG));
        list.setDividerHeight(px(8));
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setScrollbarFadingEnabled(false);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        list.setAdapter(new ArrayAdapter<Item>(activity, 0, items) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                return row(getItem(position));
            }
        });
        list.setOnItemClickListener((parent, view, index, id) -> {
            dialog.dismiss();
            callback.select(items.get(index).device);
        });
        int total = items.size() * px(96) + (items.size() - 1) * px(8);
        LinearLayout.LayoutParams bounds = new LinearLayout.LayoutParams(MATCH_PARENT, Math.min(total, px(446)));
        bounds.topMargin = px(18);
        panel.addView(list, bounds);
        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setLayout(px(980), WRAP_CONTENT);
        dialog.show();
    }

    private View row(Item item) {
        LinearLayout row = box(false);
        row.setLayoutParams(new AbsListView.LayoutParams(MATCH_PARENT, px(96)));
        row.setBackground(pressable(item.info.selected ? 0xff15393e : PANEL));
        row.setPadding(px(22), 0, px(22), 0);
        LinearLayout details = box(true);
        TextView name = text(item.name, 26, WHITE, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        details.addView(name);
        TextView status = text(item.info.status, 20, item.info.online ? MINT : MUTED, false);
        status.setPadding(0, px(5), 0, 0);
        details.addView(status);
        row.addView(details, flex());
        TextView tag = text(item.info.selected ? "수신 기기로 선택됨" : "선택", 21, item.info.selected ? BG : WHITE, true);
        tag.setGravity(Gravity.CENTER);
        tag.setBackground(round(item.info.selected ? MINT : BUTTON));
        tag.setPadding(px(18), px(10), px(18), px(10));
        row.addView(tag);
        return row;
    }

    private LinearLayout box(boolean vertical) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private LinearLayout.LayoutParams flex() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
        params.rightMargin = px(16);
        return params;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size));
        view.setIncludeFontPadding(false);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private StateListDrawable pressable(int normal) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, round(0xff386083));
        states.addState(new int[]{android.R.attr.state_selected}, round(0xff285372));
        states.addState(new int[]{android.R.attr.state_focused}, round(0xff285372));
        states.addState(new int[0], round(normal));
        return states;
    }

    private GradientDrawable round(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(px(16));
        return shape;
    }

    private int px(int units) { return Math.round(units * scale); }
    private void notice(String message) { Toast.makeText(activity, message, Toast.LENGTH_LONG).show(); }
}
