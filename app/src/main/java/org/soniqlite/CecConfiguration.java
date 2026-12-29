package org.soniqlite;

import java.lang.reflect.*;
import java.util.Arrays;

final class CecConfiguration {
 private static String error(Throwable e) {
  if(e instanceof InvocationTargetException && e.getCause()!=null)e=e.getCause();
  return e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage());
 }
 static String read(boolean devices) {
  StringBuilder out=new StringBuilder(devices?"CEC device probe (read-only)\n":"CEC configuration (read-only)\n");
  try {
   Class<?> type=Class.forName("com.mstar.android.tv.TvCecManager");
   Object manager=type.getMethod("getInstance").invoke(null);
   if(manager==null)return out.append("Manager unavailable").toString();
   out.append("Native manager accessible\n");
   if(!devices){
    Object config=type.getMethod("getCecConfiguration").invoke(manager);
    if(config==null)return out.append("Configuration returned null").toString();
    out.append("Configuration type: ").append(config.getClass().getName()).append('\n');
    for(Field f:config.getClass().getFields()){
     if(Modifier.isStatic(f.getModifiers()))continue;
     try{
      Object v=f.get(config);
      out.append(f.getName()).append(" = ");
      if(v==null || v instanceof Number || v instanceof Boolean || v instanceof Character || v instanceof String || v instanceof Enum)out.append(v);
      else out.append("<").append(v.getClass().getName()).append(">");
      out.append('\n');
     }catch(Exception e){out.append(f.getName()).append(": ").append(error(e)).append('\n');}
    }
    for(Field f:config.getClass().getDeclaredFields())out.append("Declared field: ").append(f.toString()).append('\n');
    for(Method m:config.getClass().getDeclaredMethods())out.append("Declared method: ").append(m.toString()).append('\n');
   }else{
    Method name=type.getMethod("getDeviceName",int.class);
    out.append("Candidate logical addresses 0–14; argument semantics unverified. Names alone do not establish presence.\n");
    for(int i=0;i<15;i++){
     try{out.append("Address ").append(i).append(": ").append(name.invoke(manager,i)).append('\n');}
     catch(Exception e){out.append("Address ").append(i).append(": ").append(error(e)).append('\n');break;}
    }
    out.append("List count/index arguments not yet verified; not invoked.\n");
   }
  }catch(Exception|LinkageError e){out.append("Probe unavailable: ").append(error(e));}
  return out.toString();
 }
}
