package org.soniqhome;
import android.content.*;
import android.content.pm.*;
import java.lang.reflect.*;
import java.util.*;
public class HomeConfig {
 public static void main(String[] args){try{run(args);}catch(Throwable e){e.printStackTrace();System.exit(1);}}
 private static void run(String[] args)throws Exception{
  Class<?> sm=Class.forName("android.os.ServiceManager");
  Object binder=sm.getMethod("getService",String.class).invoke(null,"package");
  Class<?> stub=Class.forName("android.content.pm.IPackageManager$Stub");
  Object pm=stub.getMethod("asInterface",android.os.IBinder.class).invoke(null,binder);
  Class<?> api=Class.forName("android.content.pm.IPackageManager");
  Intent i=new Intent(Intent.ACTION_MAIN);i.addCategory(Intent.CATEGORY_HOME);
  Object raw=api.getMethod("queryIntentActivities",Intent.class,String.class,int.class,int.class).invoke(pm,i,null,PackageManager.MATCH_DEFAULT_ONLY,0);
  List<?> list=raw instanceof List?(List<?>)raw:(List<?>)raw.getClass().getMethod("getList").invoke(raw);
  ArrayList<ComponentName> names=new ArrayList<ComponentName>();int best=0;
  ComponentName target=new ComponentName("org.soniqhome","org.soniqhome.HomeActivity");
  for(Object o:list){ResolveInfo ri=(ResolveInfo)o;names.add(new ComponentName(ri.activityInfo.packageName,ri.activityInfo.name));best=Math.max(best,ri.match);}
  if(!names.contains(target))throw new IllegalStateException("Companion not registered");
  Method resolve=api.getMethod("resolveIntent",Intent.class,String.class,int.class,int.class);
  if(args.length==1&&"set".equals(args[0])){
   IntentFilter filter=new IntentFilter(Intent.ACTION_MAIN);filter.addCategory(Intent.CATEGORY_HOME);filter.addCategory(Intent.CATEGORY_DEFAULT);
   api.getMethod("replacePreferredActivity",IntentFilter.class,int.class,ComponentName[].class,ComponentName.class).invoke(pm,filter,best,names.toArray(new ComponentName[0]),target);
  }else if(args.length!=1||!"status".equals(args[0]))throw new IllegalArgumentException("Use set or status");
  ResolveInfo ri=(ResolveInfo)resolve.invoke(pm,i,null,PackageManager.MATCH_DEFAULT_ONLY,0);
  System.out.println("HOME: "+(ri==null?"none":ri.activityInfo.packageName+"/"+ri.activityInfo.name));
 }
}
