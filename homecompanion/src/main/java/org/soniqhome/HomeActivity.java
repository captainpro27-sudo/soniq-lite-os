package org.soniqhome;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.ComponentName;
import android.widget.*;
public class HomeActivity extends Activity {
 @Override public void onCreate(Bundle b){super.onCreate(b);openLite();}
 private boolean launch(String pkg,String cls){try{Intent i=new Intent(Intent.ACTION_MAIN);i.setComponent(new ComponentName(pkg,cls));i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);finish();return true;}catch(Exception e){return false;}}
 private void openLite(){if(launch("org.soniqlite","org.soniqlite.MainActivity"))return;
 LinearLayout l=new LinearLayout(this);l.setOrientation(1);setContentView(l);
 TextView t=new TextView(this);t.setText("Lite OS unavailable. Choose recovery.");l.addView(t);
 Button retry=new Button(this);retry.setText("Retry Lite OS");l.addView(retry);retry.setOnClickListener(v->openLite());
 Button guard=new Button(this);guard.setText("Recovery Guard");l.addView(guard);guard.setOnClickListener(v->{if(!launch("org.soniqguard","org.soniqguard.MainActivity"))t.setText("Recovery Guard unavailable");});
 Button factory=new Button(this);factory.setText("Original SONIQ menu");l.addView(factory);factory.setOnClickListener(v->{if(!launch("com.android.mslauncher","com.android.mslauncher.LauncherActivity"))t.setText("Original launcher unavailable");});retry.requestFocus();
 }
}
