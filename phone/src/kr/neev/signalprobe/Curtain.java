package kr.neev.signalprobe;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/** Delegates installation and configuration to Samsung. No vendor-private actions. */
final class Curtain {
    private static final String ID="com.samsung.android.displayassistant";
    static boolean installed(Context c){return c.getPackageManager().getLaunchIntentForPackage(ID)!=null;}
    private static boolean launch(Context c,Intent intent){
        if(intent==null)return false;
        try{c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return true;}
        catch(RuntimeException ex){return false;}
    }
    static void open(Context c){
        if(launch(c,c.getPackageManager().getLaunchIntentForPackage(ID)))return;
        if(launch(c,new Intent(Intent.ACTION_VIEW,Uri.parse("samsungapps://ProductDetail/"+ID))
                     .setPackage("com.sec.android.app.samsungapps")))return;
        if(!launch(c,new Intent(Intent.ACTION_VIEW,Uri.parse("https://galaxystore.samsung.com/detail/"+ID))))
            Toast.makeText(c,"Galaxy Store에서 디스플레이 어시스턴트를 검색해 주세요.",Toast.LENGTH_LONG).show();
    }
}
