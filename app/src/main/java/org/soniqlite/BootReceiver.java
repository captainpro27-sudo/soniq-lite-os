package org.soniqlite;
import android.content.*;
import android.os.SystemClock;
public class BootReceiver extends BroadcastReceiver {
 static boolean nativeHome(Context c){try{android.content.pm.ResolveInfo r=c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);return r!=null&&r.activityInfo!=null&&"org.soniqhome".equals(r.activityInfo.packageName)&&"org.soniqhome.HomeActivity".equals(r.activityInfo.name);}catch(Exception e){return false;}}
 static final Object STARTUP_LOCK=new Object();
 private static volatile boolean handledThisProcess=false;
 private static String earlyAcceptedBoot="";
 static void tryEarly(Context c,SharedPreferences p,java.util.concurrent.atomic.AtomicBoolean cancelled){
  synchronized(STARTUP_LOCK){
   try{
    String id=PowerDiagnostics.read("/proc/sys/kernel/random/boot_id"); int port=p.getInt("gaming_hdmi",1);
    if(cancelled.get()||handledThisProcess||id.isEmpty()||"Unavailable".equals(id)||id.equals(earlyAcceptedBoot)||id.equals(p.getString("alpha4_accepted_boot",""))||id.equals(p.getString("startup_handled_boot_id",""))||!id.equals(p.getString("light_used_id",""))||port<1||port>3||!p.getBoolean("alpha4_early",false)||!p.getBoolean("light_persistent",false)||!IndependentStartup.allowed(p,port)||!nativeHome(c))return;
    // Conservative trial: never change input before the standard receiver.
    HdmiInput input=new HdmiInput(port);if(!input.target.equals(input.current()))return;
    android.app.ActivityManager am=(android.app.ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
    java.util.List<android.app.ActivityManager.RunningTaskInfo> tasks=am.getRunningTasks(1);
    if(tasks==null||tasks.isEmpty()||tasks.get(0).topActivity==null||!new ComponentName(c,MainActivity.class).equals(tasks.get(0).topActivity))return;
    if(cancelled.get()||handledThisProcess||!IndependentStartup.allowed(p,port)||!p.getBoolean("alpha4_early",false))return;
    HardwareCompatibility.launch(c,port);
    earlyAcceptedBoot=id;
    boolean saved=p.edit().putString("alpha4_accepted_boot",id).putString("startup_path","Alpha4 readiness gated").putLong("boot_native_ms",SystemClock.elapsedRealtime()).commit();
    record(p,"Alpha5 early launch accepted; picture unverified; durable record="+saved); // Acknowledge only after standard receiver verifies foreground.
   }catch(Exception|LinkageError e){android.util.Log.w("SoniqLite","Alpha4 early attempt failed; standard fallback retained",e);}
  }
 }

 private static synchronized boolean claimBoot(SharedPreferences p){
  if(handledThisProcess)return false;
  String id=PowerDiagnostics.read("/proc/sys/kernel/random/boot_id");
  if(!id.isEmpty()&&!"Unavailable".equals(id)){
   if(id.equals(p.getString("startup_handled_boot_id","")))return false;
   if(!p.edit().putString("startup_handled_boot_id",id).commit())return false;
  }
  handledThisProcess=true;return true;
 }
 @Override public void onReceive(Context c,Intent i){
  if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))return;
  final SharedPreferences p=c.getSharedPreferences("MainActivity",0);
  final long received=SystemClock.elapsedRealtime();
  if(!claimBoot(p)){android.util.Log.i("SoniqLite","Duplicate boot ignored");return;}
  android.util.Log.i("SoniqLite","Startup profile: boot claim ms="+(SystemClock.elapsedRealtime()-received));
  final PendingResult pending=goAsync();
  new Thread(()->{try{synchronized(STARTUP_LOCK){
  String bootId=PowerDiagnostics.read("/proc/sys/kernel/random/boot_id");
  if(!bootId.isEmpty()&&!"Unavailable".equals(bootId)&&(bootId.equals(earlyAcceptedBoot)||bootId.equals(p.getString("alpha4_accepted_boot","")))){
   p.edit().putLong("boot_broadcast_ms",received).apply();
   int port=p.getInt("gaming_hdmi",1);
   if(!IndependentStartup.allowed(p,port)||!nativeHome(c)){record(p,"Alpha5 early verification cancelled; no acknowledgement");return;}
   // Allow the accepted activity request a bounded interval to become foreground.
   for(int attempt=0;attempt<8;attempt++){
    if(!IndependentStartup.allowed(p,port))return;
    try{
     android.app.ActivityManager am=(android.app.ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
     java.util.List<android.app.ActivityManager.RunningTaskInfo> tasks=am.getRunningTasks(1);
     ComponentName top=tasks==null||tasks.isEmpty()?null:tasks.get(0).topActivity;
     HdmiInput input=new HdmiInput(port);
     if(new ComponentName("mstar.tvsetting.ui","mstar.tvsetting.ui.RootActivity").equals(top)&&input.target.equals(input.current())){
      record(p,"Alpha5 early foreground and HDMI confirmed; picture unverified");GuardAck.send(c);return;
     }
    }catch(Exception|LinkageError e){android.util.Log.w("SoniqLite","Alpha5 early verification pending",e);}
    Thread.sleep(250);
   }
   // Do not issue a second native launch after an accepted request: leave Guard armed.
   record(p,"Alpha5 early request unconfirmed; Recovery Guard acknowledgement withheld");return;
  }
  p.edit().putLong("boot_broadcast_ms",received).remove("early_once").remove("light_once").remove("light_armed_id").putString("startup_path","BOOT_COMPLETED standard").remove("boot_check_end_ms").remove("boot_native_ms").remove("boot_top").remove("boot_launch_top").remove("boot_lite_ms").remove("hdmi_request_ms").remove("hdmi_call_ms").putString("boot_outcome","Auto HDMI off or unconfirmed").apply();
  if(!p.getBoolean("auto_hdmi",false)||!p.getBoolean("hdmi_confirmed",false)){p.edit().putBoolean("independent_boot",false).commit();return;}
   long diagnosticStart=SystemClock.elapsedRealtime();
   try { android.app.ActivityManager am=(android.app.ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE); java.util.List<android.app.ActivityManager.RunningTaskInfo> tasks=am.getRunningTasks(1); if(!tasks.isEmpty()&&tasks.get(0).topActivity!=null)p.edit().putString("boot_top",tasks.get(0).topActivity.flattenToShortString()).apply(); } catch(Exception ignored){}
   android.util.Log.i("SoniqLite","Startup profile: initial foreground query ms="+(SystemClock.elapsedRealtime()-diagnosticStart));
   int port=p.getInt("gaming_hdmi",1);
   if(port<1||port>3){StartupSafety.safe(p);record(p,"Startup blocked: invalid HDMI port; auto startup disabled");return;}
   p.edit().putLong("boot_lite_ms",SystemClock.elapsedRealtime()).putString("boot_outcome","Checking input").apply();
   long homeStart=SystemClock.elapsedRealtime(); boolean homeValid=nativeHome(c);
   android.util.Log.i("SoniqLite","Startup profile: HOME verification ms="+(SystemClock.elapsedRealtime()-homeStart));
   if(!homeValid){record(p,"Startup blocked: restore SONIQ HOME Companion as preferred HOME using HomeConfig");return;}
   IndependentStartup.run(c,p,port);

  }}catch(Exception|LinkageError e){record(p,"Startup check failed — left untouched");}finally{try{p.edit().putLong("boot_check_end_ms",SystemClock.elapsedRealtime()).apply();PowerDiagnostics.recordBoot(p,received);}finally{pending.finish();}}}).start();
 }
 static void record(SharedPreferences p,String s){p.edit().putString("boot_outcome",s).apply();android.util.Log.i("SoniqLite",s);}
}
