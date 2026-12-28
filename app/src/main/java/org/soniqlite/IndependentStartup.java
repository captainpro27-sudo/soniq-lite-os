package org.soniqlite;
import android.content.*;
import android.app.ActivityManager;
import android.os.SystemClock;
import java.util.List;

/** Validated automatic HDMI boot path. No package or firmware changes. */
final class IndependentStartup {
 static boolean allowed(SharedPreferences p,int port){return p.getBoolean("auto_hdmi",false)&&p.getBoolean("hdmi_confirmed",false)&&p.getInt("gaming_hdmi",1)==port;}
 static boolean run(Context c,SharedPreferences p,int port){
  // BootReceiver already durably claims the boot before this method runs.
  if(p.getBoolean("independent_boot",false))p.edit().putBoolean("independent_boot",false).apply();
  try{
   long phase=SystemClock.elapsedRealtime(); int readinessAttempts=0, confirmationAttempts=0;
   HdmiInput input=null; Object current=null;
   for(int i=0;i<8&&allowed(p,port);i++){
    readinessAttempts++;
    try{HdmiInput candidate=new HdmiInput(port);Object value=candidate.current();if(value instanceof Enum&&!((Enum<?>)value).name().matches(".*(NONE|MAX|INVALID).*")){input=candidate;current=value;break;}}catch(Exception|LinkageError e){android.util.Log.w("SoniqLite","Startup API not ready",e);}
    Thread.sleep(250);
   }
   android.util.Log.i("SoniqLite","Startup profile: API readiness ms="+(SystemClock.elapsedRealtime()-phase)+" attempts="+readinessAttempts);
   if(input==null||!allowed(p,port)){BootReceiver.record(p,"Independent startup: input unavailable or cancelled");return false;}
   if(!input.target.equals(current)){
    long start=SystemClock.elapsedRealtime();
    try{input.select();}finally{p.edit().putLong("hdmi_request_ms",start).putLong("hdmi_call_ms",SystemClock.elapsedRealtime()-start).apply();}
   }
   phase=SystemClock.elapsedRealtime();
   boolean confirmed=false;
   for(int i=0;i<9&&allowed(p,port);i++){confirmationAttempts++;if(input.target.equals(input.current())){confirmed=true;break;}Thread.sleep(250);}
   android.util.Log.i("SoniqLite","Startup profile: HDMI confirmation ms="+(SystemClock.elapsedRealtime()-phase)+" attempts="+confirmationAttempts);
   if(!confirmed||!allowed(p,port)){BootReceiver.record(p,"Independent startup: HDMI unconfirmed; no launch");return false;}
   phase=SystemClock.elapsedRealtime();
   ActivityManager am=(ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
   List<ActivityManager.RunningTaskInfo> tasks=am.getRunningTasks(1);
   ComponentName top=tasks==null||tasks.isEmpty()?null:tasks.get(0).topActivity;
   android.util.Log.i("SoniqLite","Startup profile: final foreground query ms="+(SystemClock.elapsedRealtime()-phase));
   if(top!=null&&"mstar.tvsetting.ui.RootActivity".equals(top.getClassName())){BootReceiver.record(p,"Independent startup: HDMI confirmed; native TV already foreground");GuardAck.send(c);return true;}
   if(!allowed(p,port))return false;
   phase=SystemClock.elapsedRealtime(); HardwareCompatibility.launch(c,port); android.util.Log.i("SoniqLite","Startup profile: native launch call ms="+(SystemClock.elapsedRealtime()-phase));p.edit().putLong("boot_native_ms",SystemClock.elapsedRealtime()).apply();BootReceiver.record(p,"Independent startup: HDMI confirmed; native launch requested; picture unverified");GuardAck.send(c);return true;
  }catch(Exception|LinkageError e){BootReceiver.record(p,"Independent startup failed: "+HardwareCompatibility.error(e));return false;}
 }
}
