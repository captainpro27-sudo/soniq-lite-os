package org.soniqlite;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
final class StandbyTrial {
 static boolean arm(SharedPreferences p){String id=PowerDiagnostics.read("/proc/sys/kernel/random/boot_id");if(id.equals("Unavailable")||id.isEmpty()||p.getBoolean("trial_pending",false))return false;boolean ok=p.edit().putString("trial_id",id).putLong("trial_elapsed",SystemClock.elapsedRealtime()).putLong("trial_awake",SystemClock.uptimeMillis()).putBoolean("trial_pending",true).commit();if(ok)Log.i("SoniqLite","Manual standby trial armed");return ok;}
 static void cancel(SharedPreferences p){p.edit().putBoolean("trial_pending",false).commit();}
 static void observe(SharedPreferences p){if(!p.getBoolean("trial_pending",false))return;String id=PowerDiagnostics.read("/proc/sys/kernel/random/boot_id");if(!id.equals("Unavailable")&&!id.isEmpty()&&!id.equals(p.getString("trial_id","")))finish(p);}
 static void finish(SharedPreferences p){if(!p.getBoolean("trial_pending",false))return;String id=PowerDiagnostics.read("/proc/sys/kernel/random/boot_id");if(id.equals("Unavailable")||id.isEmpty())return;long elapsed=SystemClock.elapsedRealtime()-p.getLong("trial_elapsed",0),awake=SystemClock.uptimeMillis()-p.getLong("trial_awake",0);String result;
 if(!id.equals(p.getString("trial_id","")))result="New kernel boot — not a retained-kernel resume. Current uptime: "+PowerDiagnostics.seconds(SystemClock.elapsedRealtime());
 else if(elapsed<0||awake<0)result="Inconclusive — invalid clock delta";
 else result="Same kernel session. Test interval: "+PowerDiagnostics.seconds(elapsed)+"; estimated deep sleep during interval: "+PowerDiagnostics.seconds(Math.max(0,elapsed-awake))+". Same boot ID alone does not prove suspend.";
 StringBuilder history=new StringBuilder(new java.util.Date()+" — "+result+"\n");String[] previous=p.getString("trial_history","").split("\n");for(int i=0;i<Math.min(4,previous.length);i++)if(!previous[i].isEmpty())history.append(previous[i]).append("\n");p.edit().putString("trial_result",result).putString("trial_history",history.toString()).putBoolean("trial_pending",false).commit();Log.i("SoniqLite",result);}
 static String report(SharedPreferences p){return "1. Arm test.\n2. Turn TV off using the normal remote power button. Wait 10 seconds.\n3. Power on and time until HDMI picture appears using a stopwatch.\n4. Open Lite OS > Gaming setup > Power diagnostics > Standby test. Select Finish test if still armed. A new kernel boot is classified automatically when this screen opens.\n\nStatus: "+(p.getBoolean("trial_pending",false)?"Armed — survives reboot":"Not armed")+"\nLast result: "+p.getString("trial_result","None")+"\n\nRecent results (up to five):\n"+p.getString("trial_history","None")+"\nNo power settings changed. No automatic suspend. Clock interval is not wake-to-picture time.";}
}
