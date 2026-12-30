package kr.neev.signalcar;

import android.content.Context;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import kr.neev.link.SignalArt;
import kr.neev.link.Styles;

/** Main-thread display only. The service owns visibility, freshness and timing. */
public final class SignalPopup {
    // On the Gen5W map the centred clock occupies the upper 76 px.
    private static final int HEIGHT = 76;

    private final WindowManager windows;
    private final SignalArt view;
    private boolean attached;

    public SignalPopup(Context context) {
        windows = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        view = new SignalArt(context);
    }

    public boolean show(String lights, int seconds, int style) {
        if (windows == null || !view.update(lights, seconds, style)) {
            hide();
            return false;
        }
        if (attached) return true;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, HEIGHT, WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = 88;
        params.setTitle("NEEV Signal");
        view.setVisibility(View.VISIBLE);
        try {
            windows.addView(view, params);
            attached = true;
            return true;
        } catch (RuntimeException e) {
            view.setVisibility(View.GONE);
            return false;
        }
    }

    public void hide() {
        if (!attached) return;
        view.setVisibility(View.GONE);
        attached = false;
        try {
            windows.removeViewImmediate(view);
        } catch (IllegalArgumentException ignored) {
            // The system may already have removed the window.
        }
    }

    public static View preview(Context context, String lights, int seconds) {
        SignalArt sample = new SignalArt(context);
        sample.update(lights, seconds, Styles.DEFAULT);
        return sample;
    }
}
