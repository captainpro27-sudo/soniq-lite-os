package org.soniqlite;
import java.lang.reflect.*;
import java.util.Locale;
final class HdmiResearch {
 static String inspect(){
  StringBuilder out=new StringBuilder("HDMI signal API discovery (read-only)\n");
  String[] names={"com.mstar.android.tv.TvCommonManager","com.mstar.android.tv.TvManager","com.mstar.android.tv.TvPlayerManager","com.mstar.android.tv.ITvPlayer","com.mstar.android.tvapi.common.TvManager","com.mstar.android.tvapi.common.VideoManager"};
  for(String name:names){
   try{
    Class<?> c=Class.forName(name,false,HdmiResearch.class.getClassLoader());
    out.append(name).append('\n');
    for(Method m:c.getMethods()){
     String n=m.getName().toLowerCase(Locale.US);
     if(n.contains("signal")||n.contains("source")||n.contains("hdmi")||n.contains("connect")||n.contains("nosignal")||n.equals("getinstance"))out.append(m.toString()).append('\n');
    }
   }catch(Exception|LinkageError e){out.append(name).append(": ").append(e.getClass().getSimpleName()).append('\n');}
  }
  return out.toString();
 }
}
