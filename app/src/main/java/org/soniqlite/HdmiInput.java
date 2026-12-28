package org.soniqlite;
final class HdmiInput {
 final Class<?> manager,source; final Object instance,target;
 final java.lang.reflect.Method currentMethod;
 HdmiInput(int port)throws Exception{
  manager=Class.forName("com.mstar.android.tv.TvCommonManager");source=Class.forName("com.mstar.android.tvapi.common.vo.TvOsType$EnumInputSource");instance=manager.getMethod("getInstance").invoke(null);
  String wanted="E_INPUT_SOURCE_HDMI"+(port==1?"":String.valueOf(port));Object found=null;for(Object e:source.getEnumConstants())if(((Enum<?>)e).name().equals(wanted))found=e;
  if(found==null)throw new IllegalStateException("HDMI enum missing");target=found;
  currentMethod=manager.getMethod("getCurrentInputSource");
 }
 Object current()throws Exception{return currentMethod.invoke(instance);}
 void select()throws Exception{manager.getMethod("setInputSource",source).invoke(instance,target);}
}
