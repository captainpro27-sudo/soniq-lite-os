package org.soniqlite;

import java.lang.reflect.Method;
import java.util.TreeSet;
import java.util.Locale;

/** Read-only discovery; never invokes a vendor CEC method. */
final class CecDiagnostics {
 static String discover() {
  StringBuilder out = new StringBuilder("HDMI-CEC discovery (read-only)\n");
  try {
   Class<?> sm = Class.forName("android.os.ServiceManager");
   String[] names = (String[]) sm.getMethod("listServices").invoke(null);
   if (names == null) out.append("Service list unavailable\n");
   else {
    TreeSet<String> matches = new TreeSet<>();
    for (String name : names) {
     String lower = name.toLowerCase(Locale.US);
     if (lower.contains("cec") || lower.contains("hdmi") || lower.contains("mstar") || lower.contains("tv")) matches.add(name);
    }
    out.append("Related Binder services: ").append(matches).append('\n');
   }
  } catch (Exception | LinkageError e) { out.append("Service enumeration unavailable: ").append(e.getClass().getSimpleName()).append('\n'); }
  String[] candidates = {"com.mstar.android.tv.TvCecManager","com.mstar.android.tv.TvCommonManager","com.mstar.android.tv.TvManager","com.mstar.android.tv.ITvCec","android.hardware.hdmi.HdmiControlManager"};
  for (String name : candidates) {
   out.append('\n').append(name).append(": ");
   try {
    Class<?> type = Class.forName(name, false, CecDiagnostics.class.getClassLoader());
    out.append("present\n");
    TreeSet<String> methods = new TreeSet<>();
    for (Method m : type.getMethods()) {
     String lower = m.getName().toLowerCase(Locale.US);
     if (name.toLowerCase(Locale.US).contains("cec") || lower.contains("cec") || lower.contains("hdmi")) {
      if (m.getDeclaringClass() != Object.class) methods.add(m.toString());
     }
    }
    for (String method : methods) out.append(method).append('\n');
   } catch (Exception | LinkageError e) { out.append(e.getClass().getSimpleName()).append('\n'); }
  }
  out.append("\nPresence does not prove CEC traffic or device support.");
  return out.toString();
 }
}
