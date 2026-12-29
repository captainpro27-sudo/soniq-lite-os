package org.soniqlite;

import android.util.Log;
import java.lang.reflect.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Temporary listener; never sends CEC commands or changes settings. */
final class CecMonitor {
 private Object manager, listener;
 private Method unregister;
 private final AtomicBoolean accepting=new AtomicBoolean(false);
 private int count;
 private static final String TAG="SoniqCEC";
 private static String error(Throwable e){
  if(e instanceof InvocationTargetException && e.getCause()!=null)e=e.getCause();
  return e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage());
 }
 synchronized String start(){return start(false);}
 synchronized String start(boolean control){
  if(listener!=null)return "Previous listener still registered; stop first.";
  try{
   Class<?> type=Class.forName("com.mstar.android.tv.TvCecManager");
   Class<?> iface=Class.forName(control?"com.mstar.android.tv.TvCecManager$OnCecCtrlEventListener":"com.mstar.android.tvapi.common.listener.OnCecEventListener");
   for(Method m:iface.getMethods())Log.i(TAG,"Callback signature: "+m.toString());
   if(!iface.isInterface())return "Listener is not an interface; no registration attempted.";
   manager=type.getMethod("getInstance").invoke(null);
   if(manager==null)return "Native manager unavailable.";
   Method register=type.getMethod(control?"registerOnCecCtrlEventListener":"registerOnCecEventListener",iface);
   unregister=type.getMethod(control?"unregisterOnCecCtrlEventListener":"unregisterOnCecEventListener",iface);
   count=0;
   listener=Proxy.newProxyInstance(iface.getClassLoader(),new Class<?>[]{iface},(p,m,args)->{
    String n=m.getName();
    if(m.getDeclaringClass()==Object.class){
     if(n.equals("hashCode"))return System.identityHashCode(p);
     if(n.equals("equals"))return args!=null&&args.length==1&&p==args[0];
     if(n.equals("toString"))return "Lite OS CEC listener";
    }
    if(accepting.get()){
     StringBuilder line=new StringBuilder("CEC callback ").append(n);
     if(args!=null)for(Object a:args){
      line.append(" | ");
      if(a==null||a instanceof Number||a instanceof Boolean||a instanceof String||a instanceof Enum)line.append(a);
      else if(a instanceof android.os.Message){android.os.Message msg=(android.os.Message)a;line.append("Message what=").append(msg.what).append(" arg1=").append(msg.arg1).append(" arg2=").append(msg.arg2);}
      else line.append(a.getClass().getName());
     }
     synchronized(accepting){if(count++<200)Log.i(TAG,line.toString());else if(count==201)Log.i(TAG,"Callback log limit reached");}
    }
    Class<?> ret=m.getReturnType();
    if(ret==boolean.class)return false;
    if(ret==int.class)return 0;
    if(ret==long.class)return 0L;
    if(ret==short.class)return (short)0;
    if(ret==byte.class)return (byte)0;
    if(ret==char.class)return (char)0;
    if(ret==float.class)return 0f;
    if(ret==double.class)return 0d;
    return null;
   });
   accepting.set(true);
   Object result=register.invoke(manager,listener);
   Log.i(TAG,"CEC "+(control?"control":"view")+" registration returned: "+result);
   if(!Boolean.TRUE.equals(result)){String cleanup=stop();return "Registration not confirmed: "+result+"; "+cleanup;}
   return "Monitoring active. Test HDMI device activity. Stops after 60 seconds or on leaving this screen.";
  }catch(Exception|LinkageError e){String failure=error(e);String cleanup=stop();return "Registration failed: "+failure+"; "+cleanup;}
 }
 synchronized String stop(){
  accepting.set(false);
  if(listener==null)return "Monitor inactive.";
  try{
   Object result=unregister.invoke(manager,listener);
   Log.i(TAG,"CEC unregister returned: "+result);
   if(!Boolean.TRUE.equals(result))return "Unregister not confirmed; callbacks muted. Retry Stop.";
   listener=null;manager=null;unregister=null;
   return "Monitor stopped.";
  }catch(Exception|LinkageError e){return "Unregister failed; callbacks muted: "+error(e);}
 }
}
