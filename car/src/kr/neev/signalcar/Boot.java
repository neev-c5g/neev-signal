package kr.neev.signalcar;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent intent){
        if(Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
            && c.getSharedPreferences("link",0).getBoolean("active",false))
            c.startService(new Intent(c,SignalReceiver.class));
    }
}
