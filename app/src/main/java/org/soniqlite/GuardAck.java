package org.soniqlite;
import android.content.*;
final class GuardAck {
 static void send(Context c){try{String id=PowerDiagnostics.read("/proc/sys/kernel/random/boot_id").trim();if(id.isEmpty()||"Unavailable".equals(id))return;c.sendBroadcast(new Intent("org.soniqguard.STARTUP_ACK").setComponent(new ComponentName("org.soniqguard","org.soniqguard.AckReceiver")).putExtra("boot_id",id));}catch(Exception e){android.util.Log.w("SoniqLite","Guard acknowledgement failed",e);}}
}
