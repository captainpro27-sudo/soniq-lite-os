package org.soniqhome;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.content.Intent;
import android.content.ComponentName;
import android.util.Log;
import android.widget.*;
public class HomeActivity extends Activity {
 private final Handler handler=new Handler();
 private long deadline;
 private int attempts;
 private TextView status;
 private final Runnable retryTask=()->attemptLite();
 @Override public void onCreate(Bundle b){super.onCreate(b);beginRetry();}
 private boolean launch(String pkg,String cls){
  try{Intent i=new Intent(Intent.ACTION_MAIN);i.setComponent(new ComponentName(pkg,cls));i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);handler.removeCallbacks(retryTask);finish();return true;}
  catch(Exception e){Log.w("SoniqHome","Launch failed: "+pkg,e);return false;}
 }
 private void beginRetry(){handler.removeCallbacks(retryTask);deadline=SystemClock.uptimeMillis()+10000;attempts=0;attemptLite();}
 private void attemptLite(){
  if(isFinishing()||isDestroyed())return;
  attempts++;
  if(launch("org.soniqlite","org.soniqlite.MainActivity")){Log.i("SoniqHome","Lite launch accepted after "+attempts+" attempt(s)");return;}
  if(status==null)showRecovery();
  long remaining=deadline-SystemClock.uptimeMillis();
  if(remaining<=0){status.setText("Lite OS unavailable. Choose recovery.");return;}
  status.setText("Waiting for Lite OS... automatic retry ("+attempts+")");
  handler.postDelayed(retryTask,Math.min(500,remaining));
 }
 private void showRecovery(){
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);setContentView(l);
  status=new TextView(this);l.addView(status);
  Button retry=new Button(this);retry.setText("Retry Lite OS");l.addView(retry);retry.setOnClickListener(v->beginRetry());
  Button guard=new Button(this);guard.setText("Recovery Guard");l.addView(guard);guard.setOnClickListener(v->{handler.removeCallbacks(retryTask);if(!launch("org.soniqguard","org.soniqguard.MainActivity"))status.setText("Recovery Guard unavailable");});
  Button factory=new Button(this);factory.setText("Original SONIQ menu");l.addView(factory);factory.setOnClickListener(v->{handler.removeCallbacks(retryTask);if(!launch("com.android.mslauncher","com.android.mslauncher.LauncherActivity"))status.setText("Original launcher unavailable");});retry.requestFocus();
 }
 @Override protected void onStop(){handler.removeCallbacks(retryTask);super.onStop();}
 @Override protected void onRestart(){super.onRestart();if(!isFinishing())beginRetry();}
 @Override protected void onDestroy(){handler.removeCallbacks(retryTask);super.onDestroy();}
}
