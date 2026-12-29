package org.soniqlite;
import android.os.SystemClock;
import android.util.Log;
import java.lang.reflect.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
final class HdmiSignalMonitor {
 interface Report {void update(String s);}
 static final String TAG="SoniqCEC";
 static void run(AtomicBoolean stop,Report report){
  long start=SystemClock.elapsedRealtime();
  try{
   Class<?> c=Class.forName("com.mstar.android.tv.TvCommonManager");
   Object manager=c.getMethod("getInstance").invoke(null);
   Method current=c.getMethod("getCurrentTvInputSource"),source=c.getMethod("getCurrentInputSource"),status=c.getMethod("GetInputSourceStatus"),stable=c.getMethod("isSignalStable",int.class);
   Object initial=source.invoke(manager);
   int id=((Number)current.invoke(manager)).intValue();
   Log.i(TAG,"Alpha10 initial source="+initial+" id="+id+" sourceList="+Arrays.toString((int[])c.getMethod("getSourceList").invoke(manager)));
   if(initial instanceof Enum)for(Object e:initial.getClass().getEnumConstants())Log.i(TAG,"Source enum "+e+" ordinal="+((Enum)e).ordinal());
   if(initial==null||!initial.toString().toUpperCase(java.util.Locale.US).contains("HDMI")||id<0){report.update("Select an HDMI input before testing. Current: "+initial);return;}
   int loss=0,gain=0;boolean simulatedOff=false,seenStable=false;String last="";
   while(!stop.get()&&SystemClock.elapsedRealtime()-start<90000){
    int now=((Number)current.invoke(manager)).intValue();
    Object selected=source.invoke(manager);
    if(now!=id||!initial.equals(selected)){Log.i(TAG,"Source changed; stopping simulation");report.update("Input changed; test stopped.");return;}
    boolean signal=Boolean.TRUE.equals(stable.invoke(manager,id));
    String inputs=Arrays.toString((boolean[])status.invoke(manager));
    if(signal){seenStable=true;gain++;loss=0;}else{loss++;gain=0;}
    if(seenStable&&!simulatedOff&&loss>=5){simulatedOff=true;Log.i(TAG,"SIMULATED standby (no hardware action)");}
    if(simulatedOff&&gain>=2){simulatedOff=false;Log.i(TAG,"SIMULATED wake (no hardware action)");}
    String state="source="+selected+" id="+id+" stable="+signal+" inputs="+inputs+" simulatedOff="+simulatedOff;
    if(!state.equals(last)){Log.i(TAG,"t="+(SystemClock.elapsedRealtime()-start)+"ms "+state);last=state;}
    report.update(state+"\nSleep and wake the Deck once. Display is not controlled.");
    Thread.sleep(1000);
   }
   Log.i(TAG,"Alpha10 signal test ended; baseline stable observed="+seenStable);
   report.update("Signal test finished. Export SoniqCEC log.");
  }catch(Exception|LinkageError e){String msg="Signal test failed: "+e;Log.i(TAG,msg);report.update(msg);}
 }
}
