package org.soniqlite;

import android.content.*;
import java.lang.reflect.*;

/** Independent vendor API adapter. No factory launcher calls or property writes. */
final class HardwareCompatibility {
 private static final String VO="com.mstar.android.tvapi.common.vo.";
 private static Object picture() throws Exception {
  Class<?> tv=Class.forName("com.mstar.android.tvapi.common.TvManager");
  Object manager=tv.getMethod("getInstance").invoke(null);
  return tv.getMethod("getPictureManager").invoke(manager);
 }
 static String probe(int port) throws Exception {
  HdmiInput input=new HdmiInput(port);
  Object current=input.current();
  Object p=picture();
  Class<?> window=Class.forName(VO+"VideoWindowType");
  Class<?> scaler=Class.forName(VO+"EnumScalerWindow");
  p.getClass().getMethod("selectWindow",scaler);
  p.getClass().getMethod("setDisplayWindow",window);
  p.getClass().getMethod("scaleWindow");
  p.getClass().getMethod("setUrsaVideoMute",boolean.class);
  return "Current input: "+current+"\nTarget: "+input.target+"\nPicture manager and scaling methods resolved. Write permission not yet proven.";
 }
 static void launch(Context c,int port) throws Exception {
  HdmiInput input=new HdmiInput(port);
  if(!input.target.equals(input.current()))throw new IllegalStateException("Configured HDMI not confirmed");
  c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName("mstar.tvsetting.ui","mstar.tvsetting.ui.RootActivity").setFlags(0x10200000).putExtra("isSourceChange",true));
 }
 // Explicit manual trial only. Avoid muting video: failure must not leave mute enabled.
 static void scale(int port) throws Exception {
  HdmiInput input=new HdmiInput(port);
  if(!input.target.equals(input.current()))throw new IllegalStateException("Configured HDMI not selected");
  Object p=picture(); Class<?> window=Class.forName(VO+"VideoWindowType");
  Class<?> scaler=Class.forName(VO+"EnumScalerWindow");
  Object main=null; for(Object e:scaler.getEnumConstants())if(((Enum<?>)e).name().equals("E_MAIN_WINDOW"))main=e;
  if(main==null)throw new IllegalStateException("Main scaler missing");
  Object w=window.getConstructor().newInstance();
  for(String field:new String[]{"x","y","width","height"})window.getField(field).setInt(w,65535);
  Method select=p.getClass().getMethod("selectWindow",scaler), set=p.getClass().getMethod("setDisplayWindow",window), apply=p.getClass().getMethod("scaleWindow");
  select.invoke(p,main);set.invoke(p,w);apply.invoke(p);
 }
 static String error(Throwable e){if(e instanceof InvocationTargetException && e.getCause()!=null)e=e.getCause();return e.getClass().getSimpleName()+": "+e.getMessage();}
}
