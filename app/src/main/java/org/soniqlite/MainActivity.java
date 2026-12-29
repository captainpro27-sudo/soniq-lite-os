package org.soniqlite;
import android.app.*; import android.os.*; import android.content.*; import android.content.pm.*; import android.graphics.*; import android.graphics.Typeface; import android.graphics.drawable.*; import android.view.*; import android.widget.*; import android.provider.Settings; import java.util.*;
public class MainActivity extends Activity {
 private static MainActivity active;
 private static long lastHomePause=-10000;
 private boolean explicitExit;
 private Runnable hardwareCheck;
 private boolean lightweight; private boolean lightweightPaused;
 private final Runnable restoreHome=this::restoreNormalHome;
 private void restoreNormalHome(){if(lightweight&&resumed){cancelReadinessProbe();lightweight=false;showHome();handler.removeCallbacks(tick);tick.run();}}
 private boolean isCompanionStyleLaunch(Intent i){return i.getComponent()!=null&&getPackageName().equals(i.getComponent().getPackageName())&&MainActivity.class.getName().equals(i.getComponent().getClassName())&&i.getCategories()==null&&(i.getFlags()&Intent.FLAG_ACTIVITY_NEW_TASK)!=0;}
 private boolean beginLightweight(){
  SharedPreferences p=getPreferences(0); Intent i=getIntent();
  if(!p.getBoolean("light_persistent",false)||i==null||!Intent.ACTION_MAIN.equals(i.getAction())||(!i.hasCategory(Intent.CATEGORY_HOME)&&!isCompanionStyleLaunch(i))||SystemClock.elapsedRealtime()>60000)return false;
  String id=PowerDiagnostics.read("/proc/sys/kernel/random/boot_id");
  if(id.isEmpty()||"Unavailable".equals(id)||id.equals(p.getString("light_enabled_id",""))||id.equals(p.getString("light_used_id",""))||id.equals(p.getString("startup_handled_boot_id",""))||!IndependentStartup.allowed(p,hdmi())||!BootReceiver.nativeHome(this))return false;
  if(!p.edit().putString("light_used_id",id).putLong("light_home_ms",SystemClock.elapsedRealtime()).commit())return false;
  lightweight=true;home=true;status=null;View blank=new View(this);blank.setBackgroundColor(Color.BLACK);setContentView(blank);
  handler.postDelayed(restoreHome,12000);return true;
 }

 // Alpha4: observe readiness; optional conservative early launch.
 private java.util.concurrent.atomic.AtomicBoolean earlyCancel=new java.util.concurrent.atomic.AtomicBoolean(true);
 private boolean earlyQueued;
 private long readinessDeadline;
 private String lastReadiness;
 private java.lang.reflect.Method readinessGetter;
 private final Runnable readinessProbe=new Runnable(){public void run(){
  if(!lightweight||!resumed||SystemClock.elapsedRealtime()>readinessDeadline)return;
  try{
   if(readinessGetter==null)readinessGetter=Class.forName("android.os.SystemProperties").getMethod("get",String.class,String.class);
   String[] keys={"mstar.hw.init","mstar.audio.init","init.svc.tvservice","init.svc.bootanim","service.bootanim.exit","mstar.videoadvert.finished","mstar.lvds-off","sys.boot_completed"};
   StringBuilder state=new StringBuilder();
   for(String key:keys)state.append(key).append('=').append(readinessGetter.invoke(null,key,"Unavailable")).append(' ');
   String snapshot=state.toString();
   if(!snapshot.equals(lastReadiness)){lastReadiness=snapshot;android.util.Log.i("SoniqLite","Readiness profile: elapsed ms="+SystemClock.elapsedRealtime()+" "+snapshot);}
   if(!earlyQueued&&getPreferences(0).getBoolean("alpha4_early",false)&&snapshot.equals("mstar.hw.init=1 mstar.audio.init=1 init.svc.tvservice=running init.svc.bootanim=stopped service.bootanim.exit=1 mstar.videoadvert.finished=1 mstar.lvds-off=0 sys.boot_completed=1 ")){
    earlyQueued=true; final java.util.concurrent.atomic.AtomicBoolean token=earlyCancel; final Context app=getApplicationContext(); final SharedPreferences prefs=getPreferences(0);
    new Thread(()->BootReceiver.tryEarly(app,prefs,token),"alpha4-early").start();
   }
   handler.postDelayed(this,250);
  }catch(Exception|LinkageError e){android.util.Log.w("SoniqLite","Readiness profile unavailable",e);}
 }};
 private void startReadinessProbe(){
  if(!lightweight||(!getPreferences(0).getBoolean("alpha3_readiness",false)&&!getPreferences(0).getBoolean("alpha4_early",false)))return;
  earlyCancel.set(true);earlyCancel=new java.util.concurrent.atomic.AtomicBoolean(false);
  readinessDeadline=SystemClock.elapsedRealtime()+8000;lastReadiness=null;
  handler.removeCallbacks(readinessProbe);handler.post(readinessProbe);
 }
 private void cancelReadinessProbe(){earlyCancel.set(true);handler.removeCallbacks(readinessProbe);}
 private void cancelHardwareCheck(){if(hardwareCheck!=null){handler.removeCallbacks(hardwareCheck);hardwareCheck=null;}}
 static boolean isHomeVisible(){return (active!=null&&active.resumed&&active.home&&!active.explicitExit)||SystemClock.elapsedRealtime()-lastHomePause<500;}
 LinearLayout root; boolean home=true; int blue=0xff2684ff; int theme=0; TextView status; Handler handler=new Handler(); final Runnable tick=new Runnable(){public void run(){updateStatus();handler.postDelayed(this,30000);}};
 int panel(){return theme==1?0xff111111:theme==2?0xff24435a:0xff202d40;}
 void updateStatus(){if(status==null)return;String connection="Network disconnected";try{android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);android.net.NetworkInfo eth=cm.getNetworkInfo(android.net.ConnectivityManager.TYPE_ETHERNET);android.net.NetworkInfo wifi=cm.getNetworkInfo(android.net.ConnectivityManager.TYPE_WIFI);if(eth!=null&&eth.isConnected())connection="Ethernet connected";else if(wifi!=null&&wifi.isConnected())connection="Wi-Fi connected";else {android.net.NetworkInfo n=cm.getActiveNetworkInfo();if(n!=null&&n.isConnected())connection=n.getTypeName()+" connected";}}catch(Exception e){connection="Network status unavailable";}status.setText(android.text.format.DateFormat.getTimeFormat(this).format(new Date())+"  |  "+connection);}

 @Override protected void onResume(){super.onResume();active=this;lastHomePause=-10000;explicitExit=false;resumed=true;handler.removeCallbacks(tick);if(lightweight&&lightweightPaused){restoreHome.run();}else if(!lightweight)tick.run();startReadinessProbe();}
 @Override protected void onPause(){stopCecMonitoring();cancelReadinessProbe();cancelHardwareCheck();lastHomePause=home&&!explicitExit?SystemClock.elapsedRealtime():-10000;resumed=false;if(lightweight)lightweightPaused=true;if(active==this)active=null;handler.removeCallbacks(tick);super.onPause();}
 @Override protected void onDestroy(){stopCecMonitoring();cecExecutor.shutdown();cancelReadinessProbe();cancelHardwareCheck();stopMenuWatch();handler.removeCallbacks(tick);handler.removeCallbacks(restoreHome);super.onDestroy();}
 @Override protected void onNewIntent(Intent i){cancelReadinessProbe();cancelHardwareCheck();super.onNewIntent(i);setIntent(i);lightweight=false;handler.removeCallbacks(restoreHome);showHome();}
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 public void onCreate(Bundle b){super.onCreate(b); OtaCheck.reconcileInstalled(this); theme=getPreferences(0).getInt("theme",0); if(!beginLightweight())showHome(); }
 TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);return t;}
 GradientDrawable bg(int c,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(10));d.setStroke(dp(2),stroke);return d;}
 void base(String title,String subtitle){stopCecMonitoring();root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(64),dp(36),dp(64),dp(36));root.setBackgroundColor(theme==1?0xff050505:theme==2?0xff102b3b:0xff101722);setContentView(root);TextView h=text(title,30);h.setTypeface(null,Typeface.BOLD);LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.addView(h,new LinearLayout.LayoutParams(0,-2,1));status=text("",16);header.addView(status);root.addView(header);updateStatus();TextView sub=text(subtitle,15);sub.setTextColor(0xff9eb9d7);root.addView(sub);}
 LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setOrientation(0);root.addView(r,new LinearLayout.LayoutParams(-1,0,1));return r;}
 TextView tile(LinearLayout r,String title,String desc,final Runnable action){TextView t=text(title+(desc.isEmpty()?"":"\n"+desc),22);t.setGravity(Gravity.CENTER);t.setPadding(dp(8),dp(6),dp(8),dp(6));t.setFocusable(true);t.setClickable(true);t.setBackground(bg(panel(),0xff35465c));t.setOnFocusChangeListener((v,f)->{v.setBackground(bg(f?0xff164e91:panel(),f?blue:0xff35465c));});t.setOnClickListener(v->action.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.setMargins(dp(6),dp(6),dp(6),dp(6));r.addView(t,p);return t;}
 void icon(TextView t,Drawable d,int size){if(d!=null){d=d.mutate();d.setBounds(0,0,dp(size),dp(size));t.setCompoundDrawables(null,d,null,null);t.setCompoundDrawablePadding(dp(8));}}
 TextView homeTile(LinearLayout r,String title,int res,Runnable action){TextView t=tile(r,title,"",action);icon(t,new TileIcon(title),48);return t;}
 class TileIcon extends Drawable {final String kind; final Paint p=new Paint(3);TileIcon(String k){kind=k;}
 public void draw(Canvas c){c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/48f,getBounds().height()/48f);p.setColor(0xffd7eaff);p.setStrokeWidth(2.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
 if(kind.equals("Live TV")){c.drawRoundRect(new RectF(5,8,43,34),3,3,p);c.drawLine(24,34,24,41,p);c.drawLine(15,41,33,41,p);}
 else if(kind.equals("HDMI")){Path q=new Path();q.moveTo(5,14);q.lineTo(43,14);q.lineTo(43,27);q.lineTo(36,34);q.lineTo(12,34);q.lineTo(5,27);q.close();c.drawPath(q,p);for(int x=11;x<=37;x+=5)c.drawLine(x,20,x,25,p);}
 else if(kind.equals("Apps")){for(int x=6;x<40;x+=20)for(int y=6;y<40;y+=20)c.drawRoundRect(new RectF(x,y,x+15,y+15),2,2,p);}
 else if(kind.equals("Network")){for(int r=10;r<=34;r+=12)c.drawArc(new RectF(24-r,34-r,24+r,34+r),225,90,false,p);p.setStyle(Paint.Style.FILL);c.drawCircle(24,35,2.5f,p);}
 else if(kind.equals("System")){c.drawRect(12,12,36,36,p);c.drawRect(18,18,30,30,p);for(int x=15;x<=33;x+=9){c.drawLine(x,6,x,12,p);c.drawLine(x,36,x,42,p);c.drawLine(6,x,12,x,p);c.drawLine(36,x,42,x,p);}}
 else if(kind.equals("Favourites")){Path q=new Path();for(int j=0;j<10;j++){double a=-Math.PI/2+j*Math.PI/5;float r=j%2==0?19:8;float x=24+(float)Math.cos(a)*r,y=24+(float)Math.sin(a)*r;if(j==0)q.moveTo(x,y);else q.lineTo(x,y);}q.close();c.drawPath(q,p);}
 else if(kind.equals("TV settings")){for(int y=12;y<=36;y+=12){c.drawLine(6,y,42,y,p);int x=y==24?32:17;p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,4,p);p.setStyle(Paint.Style.STROKE);}}
 else{c.drawRoundRect(new RectF(5,7,43,41),4,4,p);c.drawCircle(15,17,4,p);Path q=new Path();q.moveTo(7,36);q.lineTo(22,23);q.lineTo(30,30);q.lineTo(42,19);c.drawPath(q,p);}c.restore();}
 public void setAlpha(int a){p.setAlpha(a);}public void setColorFilter(ColorFilter f){p.setColorFilter(f);}public int getOpacity(){return PixelFormat.TRANSLUCENT;}}
 void showHome(){lightweight=false;handler.removeCallbacks(restoreHome);if(getPreferences(0).getBoolean("gaming_home",true)){gamingHome();return;}home=true;base("SONIQ  /  Lite OS","Gaming Edition "+OtaCheck.installed(this)+"  •  "+new String[]{"Modern Dark","Ultra Minimal","Dashboard"}[theme]);
 LinearLayout r=row();TextView first=homeTile(r,"Steam Deck",android.R.drawable.ic_menu_view,()->switchHdmi());homeTile(r,"HDMI",android.R.drawable.ic_menu_share,()->openSource());homeTile(r,"Apps",android.R.drawable.ic_menu_agenda,()->apps());homeTile(r,"Favourites",android.R.drawable.btn_star_big_on,()->favourites());
 r=row();homeTile(r,"TV settings",android.R.drawable.ic_menu_preferences,()->openTvMenu());homeTile(r,"Network",android.R.drawable.ic_menu_search,()->intent(new Intent(Settings.ACTION_WIFI_SETTINGS)));homeTile(r,"System",android.R.drawable.ic_menu_info_details,()->info());homeTile(r,"Appearance",android.R.drawable.ic_menu_gallery,()->chooseTheme());
 LinearLayout footer=new LinearLayout(this);root.addView(footer,new LinearLayout.LayoutParams(-1,dp(64)));tile(footer,"Gaming setup","",()->gamingSetup());tile(footer,"Original SONIQ home","",()->openOriginalHome());first.requestFocus();
 }

 // Gaming mode: fixed vendor API, no root, no persistent input setting writes.
 int hdmi(){return Math.max(1,Math.min(3,getPreferences(0).getInt("gaming_hdmi",1)));}
 void gamingHome(){home=true;base("SONIQ / Lite OS","Standalone Gaming Edition "+OtaCheck.installed(this)+"");
  LinearLayout r=row();TextView first=tile(r,"Steam Deck","HDMI "+hdmi(),()->switchHdmi());first.setTextSize(30);icon(first,new TileIcon("HDMI"),48);
  r=row();tile(r,"Inputs","",()->openSource());tile(r,"Picture / sound","",()->openTvMenu());tile(r,"Gaming setup","",()->gamingSetup());
  r=row();tile(r,"Gaming profile","",()->profileStatus());tile(r,"System / recovery","",()->maintenance());first.requestFocus();}
 private boolean cecBusy;
 private final CecMonitor cecMonitor=new CecMonitor();
 private final java.util.concurrent.ExecutorService cecExecutor=java.util.concurrent.Executors.newSingleThreadExecutor();
 private boolean cecMonitoring;
 private int cecGeneration;
 private TextView cecMonitorReport;
 private final Runnable cecTimeout=()->stopCecMonitoring();
 void stopCecMonitoring(){if(!cecMonitoring)return;cecMonitoring=false;final int generation=++cecGeneration;handler.removeCallbacks(cecTimeout);final TextView report=cecMonitorReport;cecExecutor.execute(()->{String result=cecMonitor.stop();android.util.Log.i("SoniqCEC",result);handler.post(()->{if(generation==cecGeneration&&report!=null&&report.isShown())report.setText(result);});});}
 void startCecMonitoring(TextView report){if(cecMonitoring||cecBusy)return;cecMonitoring=true;cecMonitorReport=report;final int generation=++cecGeneration;report.setText("Registering native listener...");handler.postDelayed(cecTimeout,60000);cecExecutor.execute(()->{String result=cecMonitor.start();android.util.Log.i("SoniqCEC",result);handler.post(()->{if(generation==cecGeneration&&report.isShown())report.setText(result);});});}
 void cecMonitorPage(){home=false;base("CEC event monitor","Temporary native callback logging • no power commands");final TextView report=text("Select Start, then test the HDMI device.",20);root.addView(report,new LinearLayout.LayoutParams(-1,0,1));LinearLayout controls=row();tile(controls,"Start","60 seconds",()->startCecMonitoring(report));tile(controls,"Stop","",()->{if(cecMonitoring)stopCecMonitoring();else {cecExecutor.execute(()->{String result=cecMonitor.stop();android.util.Log.i("SoniqCEC",result);handler.post(()->{if(report.isShown())report.setText(result);});});}});tile(controls,"Back","",()->cecDiagnostics()).requestFocus();}
 void cecDiagnostics(){home=false;base("HDMI-CEC diagnostics","Native configuration and device probe • read-only");final LinearLayout page=root;final TextView report=text("Select Read settings or Probe devices.",16);ScrollView scroll=new ScrollView(this);scroll.addView(report);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout controls=new LinearLayout(this);root.addView(controls,new LinearLayout.LayoutParams(-1,dp(64)));tile(controls,"Read settings","",()->runCecProbe(page,report,0));tile(controls,"Probe devices","",()->runCecProbe(page,report,1));tile(controls,"API discovery","",()->runCecProbe(page,report,2));tile(controls,"Event monitor","",()->cecMonitorPage());tile(controls,"Back","",()->maintenance()).requestFocus();}
 void runCecProbe(final LinearLayout page,final TextView report,final int mode){if(cecBusy){report.setText("A CEC probe is already running.");return;}cecBusy=true;report.setText("Reading native interface...");new Thread(()->{String result;try{result=mode==2?CecDiagnostics.discover():CecConfiguration.read(mode==1);}catch(Exception|LinkageError e){result="Probe failed: "+e.getClass().getSimpleName();}final String output=result;for(String line:output.split("\\n"))android.util.Log.i("SoniqCEC",line);handler.post(()->{cecBusy=false;if(!isFinishing()&&!isDestroyed()&&root==page)report.setText(output);});},"cec-probe").start();}

 void maintenance(){home=false;base("System / recovery","Factory firmware remains installed");LinearLayout r=row();tile(r,"System information","",()->info());tile(r,"Startup timing","",()->startupTiming());tile(r,"HDMI-CEC diagnostics","",()->cecDiagnostics());r=row();tile(r,"Original SONIQ home","",()->openOriginalHome());tile(r,"Wi-Fi","",()->intent(new Intent(Settings.ACTION_WIFI_SETTINGS)));tile(r,"Software update","",()->softwareUpdate());r=row();tile(r,"Launcher status","",()->launcherTransition());tile(r,"Recovery Guard","",()->intent(new Intent().setClassName("org.soniqguard","org.soniqguard.MainActivity")));tile(r,"Startup safety","",()->startupSafety());tile(r,"Back","",()->showHome()).requestFocus();}
 void softwareUpdate(){home=false;base("Software update","Download, verify and approve installation");
  final LinearLayout screen=root; final SharedPreferences prefs=getSharedPreferences("ota",0);
  final TextView result=text("Installed: "+OtaCheck.installed(this)+"\nRepository: "+prefs.getString("repo","Not configured")+"\n"+prefs.getString("lastInstallStatus","No installation result recorded"),20);
  root.addView(result,new LinearLayout.LayoutParams(-1,0,1));LinearLayout r=row();
  tile(r,"Configure repository","owner/repository",()->{final EditText input=new EditText(this);input.setSingleLine(true);input.setText(prefs.getString("repo",""));new AlertDialog.Builder(this).setTitle("GitHub repository").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{String repo=input.getText().toString().trim();if(!repo.isEmpty()&&!OtaCheck.validRepo(repo)){Toast.makeText(this,"Use owner/repository",Toast.LENGTH_LONG).show();return;}prefs.edit().putString("repo",repo).apply();softwareUpdate();}).show();});
  tile(r,"Test HTTPS","GitHub API",()->runOtaCheck(screen,result,"",true,false));
  tile(r,"Check for updates","",()->runOtaCheck(screen,result,prefs.getString("repo",""),false,false));r=row();tile(r,"Download update","Verify APK",()->runOtaCheck(screen,result,prefs.getString("repo",""),false,true));tile(r,"Cancel","",()->{if(otaThread!=null)otaThread.interrupt();});tile(r,"Install update","Approval required",()->installOta(screen,result));tile(r,"Back","",()->maintenance()).requestFocus();r=row();tile(r,"OTA storage","Read-only diagnostics",()->{if(otaBusy){Toast.makeText(this,"Wait for the current update operation",Toast.LENGTH_SHORT).show();return;}new AlertDialog.Builder(this).setTitle("OTA storage diagnostics").setMessage(OtaCheck.storageReport(this)).setPositiveButton("OK",null).show();});}
 private static final int OTA_INSTALL_REQUEST=817;
 private void installOta(final LinearLayout screen,final TextView result){
  if(otaBusy)return;
  if(Settings.Secure.getInt(getContentResolver(),"install_non_market_apps",-1)==0){
   new AlertDialog.Builder(this).setTitle("Installation permission").setMessage("Android blocks unknown-source apps. In SONIQ application settings enable Allow installation of app store apps temporarily, then return and select Install update again. Disable it after the update.").setNegativeButton("Cancel",null).setPositiveButton("Settings",(d,w)->{try{startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));}catch(Exception e){result.setText("Open SONIQ application settings manually.");}}).show();return;
  }
  otaBusy=true;result.setText("Rechecking downloaded APK...");
  new Thread(()->{try{final String version=OtaCheck.verifyInstall(getApplicationContext());handler.post(()->{
   if(isFinishing()||isDestroyed()||root!=screen){otaBusy=false;return;}
   AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Install Lite OS "+version).setMessage("A temporary read-only APK copy will be shared with the legacy Android installer. Approve the Android installation prompt. No reboot is requested.").setNegativeButton("Cancel",(d,w)->otaBusy=false).setPositiveButton("Continue",(d,w)->{
    result.setText("Preparing legacy installer...");
    new Thread(()->{try{final java.io.File apk=OtaCheck.legacyStage(getApplicationContext());handler.post(()->{
     if(isFinishing()||isDestroyed()||root!=screen){OtaCheck.clearStage(this);otaBusy=false;return;}
     try{Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(android.net.Uri.fromFile(apk),"application/vnd.android.package-archive");i.setPackage("com.android.packageinstaller");SharedPreferences op=getSharedPreferences("ota",0);if(!op.edit().putInt("pendingInstallCode",op.getInt("verifiedCode",-1)).putString("lastInstallStatus","Awaiting Android installation").commit())throw new IllegalStateException("Cannot record installation");startActivityForResult(i,OTA_INSTALL_REQUEST);result.setText("Follow Android installer instructions.");}catch(Exception e){OtaCheck.clearStage(this);getSharedPreferences("ota",0).edit().remove("pendingInstallCode").putString("lastInstallStatus","Installer could not open").apply();otaBusy=false;result.setText("Legacy installer unavailable: "+e.getClass().getSimpleName());}
    });}catch(Exception e){handler.post(()->{otaBusy=false;result.setText("Staging failed: "+e.getMessage());});}},"ota-stage").start();
   }).create();dialog.setOnCancelListener(d->otaBusy=false);dialog.show();
  });}catch(Exception e){final String message=e.getMessage();handler.post(()->{otaBusy=false;if(!isFinishing()&&root==screen)result.setText("Installation blocked: "+message);});}},"ota-install-check").start();
 }
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==OTA_INSTALL_REQUEST){OtaCheck.clearStage(this);OtaCheck.reconcileInstalled(this);SharedPreferences op=getSharedPreferences("ota",0);if(op.contains("pendingInstallCode"))op.edit().remove("pendingInstallCode").putString("lastInstallStatus","Installer returned; newer installed version not confirmed").apply();otaBusy=false;if(!isFinishing())softwareUpdate();}}
 private boolean otaBusy; private Thread otaThread;
 private void runOtaCheck(final LinearLayout screen,final TextView result,final String repo,final boolean probe,final boolean download){if(otaBusy)return;if(!probe&&!OtaCheck.validRepo(repo)){result.setText("Configure a public GitHub repository first.");return;}otaBusy=true;result.setText("Checking HTTPS connection...");otaThread=new Thread(()->{String message=OtaCheck.check(getApplicationContext(),repo,probe,download,m->handler.post(()->{if(!isFinishing()&&root==screen)result.setText(m);}));handler.post(()->{otaBusy=false;if(!isFinishing()&&root==screen)result.setText(message);});},"ota-check");otaThread.start();}
 void startupSafety(){home=false;base("Startup safety","Local settings backup; no firmware or package changes");SharedPreferences p=getPreferences(0);LinearLayout r=row();tile(r,"Safe mode","Disable automatic HDMI",()->new AlertDialog.Builder(this).setTitle("Disable automatic startup?").setMessage("Manual HDMI remains available. Re-enable auto startup in Gaming setup when ready.").setNegativeButton("Cancel",null).setPositiveButton("Disable",(d,w)->{boolean ok=StartupSafety.safe(p);Toast.makeText(this,ok?"Automatic startup disabled":"Save failed",Toast.LENGTH_LONG).show();startupSafety();}).show());tile(r,"Check configuration",StartupSafety.status(this,p),()->new AlertDialog.Builder(this).setTitle("Startup configuration").setMessage(StartupSafety.status(this,p)+"\nLast startup: "+p.getString("boot_outcome","Not recorded")).setPositiveButton("OK",null).show());r=row();tile(r,"Backup settings","Local app storage",()->new AlertDialog.Builder(this).setTitle("Replace local settings backup?").setNegativeButton("Cancel",null).setPositiveButton("Backup",(d,w)->{Toast.makeText(this,StartupSafety.backup(this,p)?"Backup saved":"Backup failed",Toast.LENGTH_LONG).show();startupSafety();}).show());tile(r,"Restore settings","Auto startup stays off",()->new AlertDialog.Builder(this).setTitle("Restore local backup?").setMessage("HDMI must be tested again before enabling automatic startup.").setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->{boolean ok=StartupSafety.restore(this,p);if(ok)theme=p.getInt("theme",0);Toast.makeText(this,ok?"Restored; auto startup off":"No valid backup or save failed",Toast.LENGTH_LONG).show();startupSafety();}).show());r=row();tile(r,"Export diagnostics","ADB-readable text",()->{boolean ok=StartupSafety.export(this,p);Toast.makeText(this,ok?"Saved startup_report.txt":"Export failed",Toast.LENGTH_LONG).show();});tile(r,"Recovery Guard","",()->intent(new Intent().setClassName("org.soniqguard","org.soniqguard.MainActivity")));tile(r,"Back","",()->maintenance()).requestFocus();}
 void profileStatus(){home=false;base("Gaming profile","Five tested apps; two temporary native service candidates");StringBuilder b=new StringBuilder();for(int i=0;i<5;i++){int state=packageState(OPTIONAL[i][1]);b.append(OPTIONAL[i][0]).append(": ").append(state==0?"Disabled":state==1?"Enabled":state==-1?"Not installed":"Unknown").append("\n");}b.append("\nBrowser Server / Livecap: temporary ADB tests passed. Retained at boot.\nExternally disabled apps are not automatically adopted or restored.");ScrollView scroll=new ScrollView(this);scroll.addView(text(b.toString(),20));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(72)));tile(r,"Apply apps","",()->gamingProfile());tile(r,"Manage / restore","",()->optimise());tile(r,"Back","",()->showHome()).requestFocus();}
 void gamingSetup(){home=false;base("Gaming setup","Select the connected port, test it, then enable startup if successful.");
  LinearLayout r=row();for(int i=1;i<=3;i++){final int port=i;tile(r,"HDMI "+i,hdmi()==i?"Selected":"",()->{getPreferences(0).edit().putInt("gaming_hdmi",port).putBoolean("native_boot",false).putBoolean("independent_boot",false).putBoolean("direct_boot_hdmi",false).putBoolean("full_screen_boot",false).putBoolean("auto_hdmi",false).putBoolean("light_persistent",false).putBoolean("hdmi_confirmed",false).commit();gamingSetup();});}
  r=row();tile(r,"Test HDMI","",()->switchHdmi());tile(r,"Confirm test worked","",()->confirmHdmi());
  r=row();tile(r,"Auto startup",getPreferences(0).getBoolean("auto_hdmi",false)?"On":"Off",()->{if(getPreferences(0).getBoolean("auto_hdmi",false)){getPreferences(0).edit().putBoolean("auto_hdmi",false).putBoolean("light_persistent",false).commit();gamingSetup();}else if(getPreferences(0).getBoolean("hdmi_confirmed",false)&&BootReceiver.nativeHome(this)){getPreferences(0).edit().putBoolean("auto_hdmi",true).commit();gamingSetup();}else Toast.makeText(this,"Confirm HDMI and restore native HOME first",Toast.LENGTH_LONG).show();});
  tile(r,"Home layout",getPreferences(0).getBoolean("gaming_home",true)?"Gaming":"Classic",()->{getPreferences(0).edit().putBoolean("gaming_home",!getPreferences(0).getBoolean("gaming_home",true)).commit();showHome();});
  r=row();tile(r,"Early HDMI trial",getPreferences(0).getBoolean("alpha4_early",false)?"On":"Off",()->{SharedPreferences prefs=getPreferences(0);if(!prefs.edit().putBoolean("alpha4_early",!prefs.getBoolean("alpha4_early",false)).commit())Toast.makeText(this,"Save failed",Toast.LENGTH_LONG).show();gamingSetup();});tile(r,"Readiness profiling",getPreferences(0).getBoolean("alpha3_readiness",false)?"On":"Off",()->{SharedPreferences prefs=getPreferences(0);if(!prefs.edit().putBoolean("alpha3_readiness",!prefs.getBoolean("alpha3_readiness",false)).commit())Toast.makeText(this,"Save failed",Toast.LENGTH_LONG).show();gamingSetup();});
  r=row();tile(r,"Lightweight startup",getPreferences(0).getBoolean("light_persistent",false)?"On":"Off",()->toggleLightweight());tile(r,"Startup timing","",()->startupTiming());tile(r,"Power diagnostics","",()->powerDiagnostics());tile(r,"Back","",()->showHome()).requestFocus();}
 private void toggleLightweight(){
  SharedPreferences p=getPreferences(0); boolean enabled=p.getBoolean("light_persistent",false);
  String id=PowerDiagnostics.read("/proc/sys/kernel/random/boot_id");
  if(!enabled&&(id.isEmpty()||"Unavailable".equals(id)||!BootReceiver.nativeHome(this)||!IndependentStartup.allowed(p,hdmi()))){Toast.makeText(this,"Enable confirmed auto startup and native HOME first",Toast.LENGTH_LONG).show();return;}
  if(!p.edit().putBoolean("light_persistent",!enabled).putString("light_enabled_id",id).remove("light_once").remove("light_armed_id").remove("early_once").commit())Toast.makeText(this,"Could not save startup setting",Toast.LENGTH_LONG).show();
  gamingSetup();
 }
 void confirmHdmi(){home=false;base("Confirm HDMI test","Only confirm if the Steam Deck picture and sound actually worked on HDMI "+hdmi()+".");LinearLayout r=row();tile(r,"Cancel","",()->gamingSetup()).requestFocus();tile(r,"Confirm","",()->{getPreferences(0).edit().putBoolean("hdmi_confirmed",true).commit();gamingSetup();});}
 void switchHdmi(){switchHdmi(false);}
 void switchHdmi(boolean automatic){explicitExit=true;stopMenuWatch();final int port=hdmi();long started=SystemClock.elapsedRealtime();try{
  HdmiInput input=new HdmiInput(port);Object actual=input.current();boolean changed=!input.target.equals(actual);
  if(changed){if(automatic && (!(actual instanceof Enum)||((Enum<?>)actual).name().contains("NONE")||((Enum<?>)actual).name().contains("MAX")||((Enum<?>)actual).name().contains("INVALID"))){BootReceiver.record(getPreferences(0),"Input unknown — left untouched");finish();return;}input.select();if(!input.target.equals(input.current()))throw new IllegalStateException("Source not yet confirmed");}
  Intent tv=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName("mstar.tvsetting.ui","mstar.tvsetting.ui.RootActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(tv);
  if(automatic){if(changed)getPreferences(0).edit().putLong("hdmi_request_ms",SystemClock.elapsedRealtime()).putLong("hdmi_call_ms",SystemClock.elapsedRealtime()-started).apply();BootReceiver.record(getPreferences(0),changed?"HDMI switch requested":"Already correct — returned to native TV");}
  android.util.Log.i("SoniqLite","HDMI "+port+(changed?" request issued":" already selected")+"; picture not verified");
 }catch(Exception|LinkageError e){android.util.Log.w("SoniqLite","Direct HDMI unavailable",e);if(automatic){BootReceiver.record(getPreferences(0),"Automatic HDMI failed — no retry");finish();return;}getPreferences(0).edit().putBoolean("auto_hdmi",false).putBoolean("light_persistent",false).putBoolean("hdmi_confirmed",false).apply();Toast.makeText(this,"Direct HDMI unavailable. Select input manually.",Toast.LENGTH_LONG).show();openSource();}}
 void powerDiagnostics(){home=false;base("Power diagnostics","Read-only • No suspend or power settings are changed");final LinearLayout page=root;TextView body=text("Reading capabilities...",18);body.setPadding(dp(8),dp(12),dp(8),dp(12));ScrollView scroll=new ScrollView(this);scroll.setFocusable(true);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(64)));tile(r,"Refresh","",()->powerDiagnostics());tile(r,"HOME details","",()->launcherTransition());tile(r,"Back","",()->gamingSetup()).requestFocus();new Thread(()->{String report=PowerDiagnostics.report(this);handler.post(()->{if(!isDestroyed()&&root==page)body.setText(report);});}).start();}
 void standbyTest(){home=false;base("Standby test","Manual remote power test — no native suspend calls");
  final android.content.SharedPreferences prefs=getPreferences(0);
  StandbyTrial.observe(prefs);
  ScrollView scroll=new ScrollView(this);scroll.setFocusable(true);scroll.addView(text(StandbyTrial.report(prefs),20));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(64)));
  tile(r,"Arm test","",()->{if(StandbyTrial.arm(prefs))Toast.makeText(this,"Test saved. Use remote power off, wait 10 seconds, then power on.",Toast.LENGTH_LONG).show();else Toast.makeText(this,"Could not save test",Toast.LENGTH_LONG).show();standbyTest();});
  tile(r,"Finish test","",()->{StandbyTrial.finish(prefs);standbyTest();});
  tile(r,"Cancel test","",()->{StandbyTrial.cancel(prefs);standbyTest();});
  tile(r,"Safety","",()->standbySafety());
  tile(r,"Back","",()->powerDiagnostics()).requestFocus();}
 void standbySafety(){home=false;base("Standby safety","Native suspend is not enabled");ScrollView scroll=new ScrollView(this);scroll.addView(text("Native STR methods exist, but the vendor suspend sequence and remote wake path are not verified.\n\nNo experimental suspend calls are made by this release. Normal remote power behaviour is unchanged.\n\nIf the TV becomes unresponsive during a normal power test, try the remote power button. If it is still unresponsive, disconnect mains power only when no update or firmware write is in progress, wait 30 seconds, then reconnect. This is not a verified firmware recovery procedure.\n\nKeep the v0.6.3 source and original firmware backups. Do not disable factory launchers or change power properties for this test.",20));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(64)));tile(r,"Back","",()->standbyTest()).requestFocus();}
 void launcherTransition(){home=false;base("Launcher status","Gaming Edition "+OtaCheck.installed(this)+"");
  ScrollView scroll=new ScrollView(this);scroll.setFocusable(true);scroll.addView(text(PowerDiagnostics.launchers(this)+"\nCompanion HOME: "+(BootReceiver.nativeHome(this)?"Active":"NOT ACTIVE - configure HOME Companion over root ADB")+"\nFactory process: "+factoryProcessStatus()+"\nAuto startup: "+(getPreferences(0).getBoolean("auto_hdmi",false)?"On":"Off")+"\nLast startup: "+getPreferences(0).getString("boot_outcome","Not recorded"),18));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(64)));tile(r,"Refresh","",()->launcherTransition());tile(r,"Hardware","",()->hardwareIndependence());tile(r,"Default HOME","Android settings",()->homeRecovery());tile(r,"Back","",()->maintenance()).requestFocus();}
 void homeRecovery(){
  new AlertDialog.Builder(this).setTitle("Restore default HOME").setMessage("SONIQ HOME Companion must be installed and configured as the preferred HOME handler using its HomeConfig utility over root ADB. Lite OS is now a normal application. Standard HOME settings are unavailable on this firmware.").setPositiveButton("OK",null).show();
 }
 String factoryProcessStatus(){try{android.app.ActivityManager am=(android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE);java.util.List<android.app.ActivityManager.RunningAppProcessInfo> list=am.getRunningAppProcesses();if(list==null)return "Unknown";for(android.app.ActivityManager.RunningAppProcessInfo proc:list)if("com.android.mslauncher".equals(proc.processName)||proc.processName.startsWith("com.android.mslauncher:"))return "Running";return "Not reported by Android";}catch(Exception e){return "Unknown";}}
 void hardwareIndependence(){home=false;base("Hardware independence","Direct MStar control • factory APK retained");
  final SharedPreferences p=getPreferences(0); final int port=hdmi();
  root.addView(text("HDMI "+port+"\n"+p.getString("hardware_result","Not tested")+"\nProbe reads native APIs. Native HDMI selects and verifies the configured input directly. Use normal HDMI or reboot to recover picture if necessary.",18));
  LinearLayout r=row();tile(r,"Probe APIs","Read only",()->{try{p.edit().putString("hardware_result",HardwareCompatibility.probe(port)).commit();}catch(Exception|LinkageError e){p.edit().putString("hardware_result",HardwareCompatibility.error(e)).commit();}hardwareIndependence();}).requestFocus();
  tile(r,"Native HDMI","Select and verify",()->independentHdmi(port));
  r=row();tile(r,"Independent startup",p.getBoolean("auto_hdmi",false)?"On":"Off",()->independentStartupSetup());tile(r,"Back","",()->launcherTransition());}
 void independentStartupSetup(){gamingSetup();}
 void independentHdmi(final int port){
  cancelHardwareCheck();stopMenuWatch();
  final SharedPreferences p=getPreferences(0);
  final HdmiInput input;
  final Object before;
  try{input=new HdmiInput(port);before=input.current();if(!input.target.equals(before))input.select();}
  catch(Exception|LinkageError e){p.edit().putString("hardware_result","Input selection failed: "+HardwareCompatibility.error(e)).commit();hardwareIndependence();return;}
  home=false;base("Independent HDMI","Checking native input • HDMI "+port);
  root.addView(text("Previous input: "+before+"\nWaiting for: "+input.target,20));
  LinearLayout r=row();tile(r,"Cancel","Stop verification",()->{cancelHardwareCheck();p.edit().putString("hardware_result","Cancelled; input may have changed. Use normal HDMI to recover.").commit();hardwareIndependence();}).requestFocus();
  hardwareCheck=new Runnable(){int samples=0;public void run(){
   if(hardwareCheck!=this||!resumed)return;
   try{Object actual=input.current();samples++;
    if(input.target.equals(actual)){
     hardwareCheck=null;explicitExit=true;
     p.edit().putString("hardware_result","Input confirmed: "+actual+" (previous: "+before+"); native launch requested. Verify picture/audio.").commit();
     HardwareCompatibility.launch(MainActivity.this,port);return;
    }
    if(samples<9){handler.postDelayed(this,250);return;}
    throw new IllegalStateException("Input not confirmed after "+samples+" checks; last input: "+actual);
   }catch(Exception|LinkageError e){hardwareCheck=null;explicitExit=false;p.edit().putString("hardware_result","Independent HDMI failed: "+HardwareCompatibility.error(e)+". Use normal HDMI to recover.").commit();hardwareIndependence();}
  }};handler.post(hardwareCheck);
 }

 void launcherDiagnostics(){home=false;base("HOME launchers","Read-only • Factory launchers remain enabled");ScrollView scroll=new ScrollView(this);scroll.setFocusable(true);scroll.addView(text(PowerDiagnostics.launchers(this),20));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(64)));tile(r,"Back","",()->powerDiagnostics()).requestFocus();}
 void startupTiming(){home=false;base("Startup timing","Android elapsed time since kernel boot; not power-to-picture time.");long broadcast=getPreferences(0).getLong("boot_broadcast_ms",-1);long boot=getPreferences(0).getLong("boot_lite_ms",-1),request=getPreferences(0).getLong("hdmi_request_ms",-1);root.addView(text("Current uptime: "+SystemClock.elapsedRealtime()/1000.0+" s\nLast boot broadcast: "+(broadcast<0?"Not recorded":broadcast/1000.0+" s")+"\nLast automatic input check: "+(boot<0?"Not recorded":boot/1000.0+" s")+"\nLightweight HOME: "+(PowerDiagnostics.read("/proc/sys/kernel/random/boot_id").equals(getPreferences(0).getString("light_used_id",""))?"Used at "+getPreferences(0).getLong("light_home_ms",-1)+" ms":"Not used")+"\nStartup path: "+getPreferences(0).getString("startup_path","Not recorded")+"\nBoot decision: "+getPreferences(0).getString("boot_outcome","Not recorded")+"\nLast HDMI request: "+(request<0?"Not recorded":request/1000.0+" s")+"\nTop activity at check: "+getPreferences(0).getString("boot_top","Not recorded")+"\nForeground at full-screen launch: "+getPreferences(0).getString("boot_launch_top","Not recorded")+"\nCheck finished (ms since boot): "+getPreferences(0).getLong("boot_check_end_ms",-1)+"\nNative TV launch request (ms): "+getPreferences(0).getLong("boot_native_ms",-1)+"\nLast request duration: "+getPreferences(0).getLong("hdmi_call_ms",0)+" ms\nUse a stopwatch for actual power-to-picture timing.",22));LinearLayout r=row();tile(r,"Back","",()->gamingSetup()).requestFocus();}
 // Only monitor a settings session explicitly opened from Lite OS.
 boolean watching, sawMenu, recovering, resumed; int attempts; long nextAttempt, recoveryDeadline, focusSince; String lastTop=""; long deadline, openedAt; int exitSamples;
 final Runnable menuWatch=new Runnable(){public void run(){
  if(!watching)return;
  long now=SystemClock.elapsedRealtime();
  if(now>deadline){android.util.Log.i("SoniqLite","Settings session timeout");stopMenuWatch();return;}
  try{
   ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
   List<ActivityManager.RunningTaskInfo> tasks=am.getRunningTasks(1);
   ComponentName top=tasks.isEmpty()?null:tasks.get(0).topActivity;
   if(top!=null){String pkg=top.getPackageName(), cls=top.getClassName();
    if(!cls.equals(lastTop)){lastTop=cls;android.util.Log.i("SoniqLite","Settings top: "+cls);}
    boolean nativeExit=pkg.equals("mstar.tvsetting.ui")&&(cls.endsWith(".RootActivity")||cls.endsWith(".NoSignalActivity"));
    if(recovering){
     if(pkg.equals(getPackageName())&&resumed&&hasWindowFocus()){
      if(focusSince==0)focusSince=now;
      if(now-focusSince>=600){android.util.Log.i("SoniqLite","Foreground recovery verified");stopMenuWatch();return;}
     }else{
      focusSince=0;
      if(!nativeExit&&!pkg.equals(getPackageName())){android.util.Log.i("SoniqLite","Recovery cancelled: "+cls);stopMenuWatch();return;}
      if(nativeExit&&now>=nextAttempt&&attempts<4){
       attempts++;nextAttempt=now+1000;
       android.util.Log.i("SoniqLite","Foreground recovery attempt "+attempts+" top="+cls);
       if(attempts%2==0){try{am.moveTaskToFront(getTaskId(),0);}catch(RuntimeException e){android.util.Log.w("SoniqLite","Task reorder failed",e);}}
       else{startActivity(new Intent(MainActivity.this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));}
      }
     }
     if(now>=recoveryDeadline){android.util.Log.w("SoniqLite","Foreground recovery timeout; attempts="+attempts);stopMenuWatch();return;}
    }else if(pkg.equals("mstar.tvsetting.ui")&&cls.endsWith(".MainMenuActivity")){if(!sawMenu)android.util.Log.i("SoniqLite","Native menu observed");sawMenu=true;exitSamples=0;}
    else if(nativeExit){
     if(sawMenu&&++exitSamples>=3){
      recovering=true;attempts=0;focusSince=0;nextAttempt=now+600;recoveryDeadline=now+6500;deadline=recoveryDeadline+1000;
      android.util.Log.i("SoniqLite","Settings exit detected: "+cls+"; recovery armed");
     }
    }else if(pkg.equals(getPackageName())){exitSamples=0;if(sawMenu||now-openedAt>3000){stopMenuWatch();return;}}
    else if(!pkg.equals("mstar.tvsetting.ui")){exitSamples=0;if(sawMenu||now-openedAt>3000){stopMenuWatch();return;}}
    else exitSamples=0;
   }
  }catch(RuntimeException e){android.util.Log.w("SoniqLite","Settings monitor unavailable",e);stopMenuWatch();return;}
  handler.postDelayed(this,200);
 }};
 void stopMenuWatch(){if(watching)android.util.Log.i("SoniqLite","Settings session stopped; observed="+sawMenu+" top="+lastTop);watching=false;recovering=false;handler.removeCallbacks(menuWatch);}
 void openTvMenu(){
  stopMenuWatch();watching=true;sawMenu=false;exitSamples=0;lastTop="";openedAt=SystemClock.elapsedRealtime();deadline=openedAt+600000;
  Intent i=new Intent("mstar.tvsetting.ui.intent.action.mainmenuActivity").setClassName("mstar.tvsetting.ui","mstar.tvsetting.ui.MainMenuActivity");
  try{startActivity(i);android.util.Log.i("SoniqLite","Settings session started (1.1.6)");handler.post(menuWatch); }
  catch(SecurityException|ActivityNotFoundException e){stopMenuWatch();Toast.makeText(this,"Native settings unavailable",Toast.LENGTH_LONG).show();android.util.Log.w("SoniqLite","Settings launch failed",e);}
 }
 void chooseTheme(){new AlertDialog.Builder(this).setTitle("Interface theme").setSingleChoiceItems(new String[]{"Modern Dark","Ultra Minimal","Dashboard"},theme,(d,w)->{theme=w;getPreferences(0).edit().putInt("theme",w).apply();d.dismiss();showHome();}).setNegativeButton("Cancel",null).show();}
 Set<String> pins(){return new HashSet<String>(getPreferences(0).getStringSet("pins",Collections.<String>emptySet()));}
 void togglePin(String key){Set<String> p=pins();boolean added=p.add(key);if(!added)p.remove(key);getPreferences(0).edit().putStringSet("pins",p).apply();Toast.makeText(this,added?"Added to favourites":"Removed from favourites",Toast.LENGTH_SHORT).show();}
 void favourites(){appList(true);}
 void openOriginalHome(){explicitExit=true;lastHomePause=-10000;stopMenuWatch();Intent i=new Intent(Intent.ACTION_MAIN);i.addCategory(Intent.CATEGORY_HOME);i.setClassName("com.android.mslauncher","com.android.mslauncher.LauncherActivity");intent(i);}
 void openSource(){stopMenuWatch();Intent i=new Intent("com.mstar.tvsetting.hotkey.intent.action.InputSourceListViewActivity");i.setClassName("com.mstar.tvsetting.hotkey","com.mstar.tvsetting.hotkey.InputSourceListViewActivity");intent(i);}
 @Override public boolean dispatchKeyEvent(KeyEvent event){if(lightweight&&event.getAction()==KeyEvent.ACTION_DOWN){cancelReadinessProbe();restoreHome.run();return true;}if(event.getKeyCode()==KeyEvent.KEYCODE_MENU){if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)openTvMenu();return true;}if(event.getKeyCode()==KeyEvent.KEYCODE_TV_INPUT){if(event.getAction()==KeyEvent.ACTION_DOWN && event.getRepeatCount()==0)openSource();return true;}return super.dispatchKeyEvent(event);}
 void launch(String pkg){Intent i=getPackageManager().getLaunchIntentForPackage(pkg);if(i==null){Toast.makeText(this,"No public launch activity: "+pkg,Toast.LENGTH_LONG).show();return;}intent(i);}
 void intent(Intent i){explicitExit=true;stopMenuWatch();try{startActivity(i);}catch(SecurityException e){Toast.makeText(this,"TV firmware restricts this activity. Use the original remote or ADB.",Toast.LENGTH_LONG).show();android.util.Log.w("SoniqLite","Activity permission denied: "+i,e);}catch(ActivityNotFoundException e){Toast.makeText(this,"TV activity not available",Toast.LENGTH_LONG).show();android.util.Log.w("SoniqLite","Activity missing: "+i,e);}}
 final android.util.LruCache<String,Bitmap> iconCache=new android.util.LruCache<String,Bitmap>(48);
 List<ResolveInfo> cachedApps; long appsLoaded;
 List<ResolveInfo> appItems(){long now=SystemClock.elapsedRealtime();if(cachedApps==null||now-appsLoaded>30000){Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);cachedApps=getPackageManager().queryIntentActivities(q,0);Collections.sort(cachedApps,new ResolveInfo.DisplayNameComparator(getPackageManager()));appsLoaded=now;iconCache.evictAll();}return cachedApps;}
 Drawable appIcon(ResolveInfo a,String key){Bitmap b=iconCache.get(key);if(b==null){Drawable d=a.loadIcon(getPackageManager());int n=Math.min(128,dp(48));b=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);d.setBounds(0,0,n,n);d.draw(new Canvas(b));iconCache.put(key,b);}return new BitmapDrawable(getResources(),b);}
 Set<String> hidden(){return new HashSet<String>(getPreferences(0).getStringSet("hidden",Collections.<String>emptySet()));}
 void manageHidden(){List<ResolveInfo> items=appItems();ArrayList<String> keys=new ArrayList<>(),labels=new ArrayList<>();for(ResolveInfo a:items){if(a.activityInfo.packageName.equals(getPackageName()))continue;keys.add(a.activityInfo.packageName+"/"+a.activityInfo.name);labels.add(a.loadLabel(getPackageManager()).toString());}Set<String> h=hidden();boolean[] checked=new boolean[keys.size()];for(int j=0;j<checked.length;j++)checked[j]=h.contains(keys.get(j));new AlertDialog.Builder(this).setTitle("Hide apps from Lite OS only").setMultiChoiceItems(labels.toArray(new String[0]),checked,(d,w,v)->checked[w]=v).setPositiveButton("Save",(d,w)->{for(int j=0;j<checked.length;j++){if(checked[j])h.add(keys.get(j));else h.remove(keys.get(j));}getPreferences(0).edit().putStringSet("hidden",h).apply();}).setNegativeButton("Cancel",null).show();}
 void apps(){appList(false);}
 void appList(boolean onlyPins){home=false;base(onlyPins?"Favourites":"Applications","OK to open  •  Hold OK to pin or unpin  •  Back to home");ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);List<ResolveInfo> items=appItems();Set<String> pinned=pins(), hiddenKeys=hidden();LinearLayout r=null;TextView first=null;int count=0;for(ResolveInfo a:items){if(a.activityInfo.packageName.equals(getPackageName()))continue;final String key=a.activityInfo.packageName+"/"+a.activityInfo.name;if(hiddenKeys.contains(key)||(onlyPins&&!pinned.contains(key)))continue;final Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.activityInfo.packageName,a.activityInfo.name);if(count%4==0){r=new LinearLayout(this);list.addView(r,new LinearLayout.LayoutParams(-1,dp(132)));}TextView t=tile(r,(pinned.contains(key)?"★ ":"")+a.loadLabel(getPackageManager()).toString(),"",()->intent(i));t.setTextSize(19);t.setMaxLines(2);t.setEllipsize(android.text.TextUtils.TruncateAt.END);icon(t,appIcon(a,key),48);t.setOnLongClickListener(v->{togglePin(key);if(onlyPins)appList(true);else t.setText((pins().contains(key)?"★ ":"")+a.loadLabel(getPackageManager()).toString());return true;});if(first==null)first=t;count++;}if(r!=null&&count%4!=0)for(int j=count%4;j<4;j++)r.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));if(first!=null)first.requestFocus();else list.addView(text("No favourites yet. Open Apps and hold OK on an application.",20));}
 void meter(String label,long free,long total){root.addView(text(label+": "+free/1048576+" MiB available / "+total/1048576+" MiB",22));ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);bar.setProgress(total>0?(int)Math.max(0,Math.min(100,100.0*free/total)):0);bar.getProgressDrawable().setColorFilter(blue,android.graphics.PorterDuff.Mode.SRC_IN);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(18));p.setMargins(0,dp(8),0,dp(24));root.addView(bar,p);}
 long[] snapshot(){ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);StatFs fs=new StatFs(Environment.getDataDirectory().getPath());return new long[]{m.availMem,fs.getAvailableBytes()};}
 void comparison(){long[] now=snapshot();long ram=getPreferences(0).getLong("baseline_ram",-1),disk=getPreferences(0).getLong("baseline_disk",-1);choice("Resource comparison",ram<0?"No baseline saved. Save one before disabling apps.":"Available RAM change: "+((now[0]-ram)/1048576)+" MiB\nAvailable data storage change: "+((now[1]-disk)/1048576)+" MiB\nSnapshots vary with running apps; not proof of savings.","Save baseline",()->{long[] b=snapshot();getPreferences(0).edit().putLong("baseline_ram",b[0]).putLong("baseline_disk",b[1]).commit();info();});}
 void info(){home=false;base("System information","Read-only snapshot • Refresh for current values");ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);StatFs s=new StatFs(Environment.getDataDirectory().getPath());root.addView(text("Android "+Build.VERSION.RELEASE+"  •  "+Build.CPU_ABI+"  •  RAM "+(m.lowMemory?"low":"normal"),18));meter("RAM",m.availMem,m.totalMem);android.os.Debug.MemoryInfo mem=new android.os.Debug.MemoryInfo();android.os.Debug.getMemoryInfo(mem);root.addView(text("Lite OS process PSS: "+mem.getTotalPss()+" KiB",18));meter("Data storage",s.getAvailableBytes(),s.getTotalBytes());root.addView(new View(this),new LinearLayout.LayoutParams(1,0,1));LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(64)));tile(r,"Optimise","",()->optimise());tile(r,"Hidden apps","",()->manageHidden());tile(r,"Compare","",()->comparison());tile(r,"Refresh","",()->info());tile(r,"Back","",()->showHome()).requestFocus();}
 // Only these exact packages can be selected. All other packages are protected.
 static final String[][] OPTIONAL={
 {"Netflix","com.netflix.mediaclient","Disables Netflix streaming."},
 {"YouTube","com.google.android.youtube.tv","Disables the installed YouTube TV app."},
 {"Print Spooler","com.android.printspooler","Disables Android printing."},
 {"Cinavision","com.cinavision.service","Disables optional Cinavision services."},
 {"SONIQ phone remote","com.soniq.tvremotecontrolserver","Disables phone remote server, not the physical remote."},
 {"Shopping Mall","com.jawmask.android.soniqtv","Disables the SONIQ shopping app."},
 {"Sound Recorder","com.android.soundrecorder","Disables sound recording."},
 {"Email","com.android.email","Disables the built-in email client."},
 {"Exchange","com.android.exchange","Disables Exchange email synchronisation."}};
 Set<String> managed(){return new HashSet<String>(getPreferences(0).getStringSet("optimisation_requested",Collections.<String>emptySet()));}
 int packageState(String pkg){try{PackageManager pm=getPackageManager();ApplicationInfo ai=pm.getApplicationInfo(pkg,PackageManager.GET_DISABLED_COMPONENTS);return ai.enabled?1:0;}catch(PackageManager.NameNotFoundException e){return -1;}catch(RuntimeException e){return -2;}}
 void optimise(){reconcileRestores();home=false;cachedApps=null;iconCache.evictAll();base("System optimisation","Optional apps only • Manual approval • No automatic changes");ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);Set<String> tracked=managed();int disabled=0;for(String[] item:OPTIONAL){final String[] entry=item;int state=packageState(entry[1]);boolean owned=tracked.contains(entry[1]);if(state==0&&owned)disabled++;LinearLayout r=new LinearLayout(this);list.addView(r,new LinearLayout.LayoutParams(-1,dp(78)));String label=state==1?"Enabled":state==0?(owned?"Disabled • tracked":"Disabled • external"):state==-1?"Not installed":"Unknown";TextView t=tile(r,entry[0],label,()->{if(packageState(entry[1])==1)confirmDisable(entry);else if(packageState(entry[1])==0&&managed().contains(entry[1]))restoreOne(entry);else new AlertDialog.Builder(this).setTitle(entry[0]).setMessage("No managed change available. "+entry[2]).setPositiveButton("OK",null).show();});t.setTextSize(18);}
 LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(64)));tile(r,"Restore all ("+disabled+")","",()->restoreAll());tile(r,"Root test","",()->rootTest());tile(r,"Gaming profile","",()->gamingProfile());tile(r,"Refresh","",()->optimise());tile(r,"System","",()->info()).requestFocus();}
 void gamingProfile(){ArrayList<String> pkgs=new ArrayList<>();for(int i=0;i<5;i++)if(packageState(OPTIONAL[i][1])==1)pkgs.add(OPTIONAL[i][1]);if(pkgs.isEmpty()){Toast.makeText(this,"No enabled gaming profile candidates",Toast.LENGTH_SHORT).show();return;}choice("Gaming profile","Five tested optional apps only. Enabled candidates: "+pkgs.toString()+". ADB may be required. Restore all reverses tracked disables. Test HDMI and remote after changes.","Approve",()->{if(busy)return;Set<String> tracked=managed();tracked.addAll(pkgs);if(getPreferences(0).edit().putStringSet("optimisation_requested",tracked).commit())operate(pkgs,false);});}
 boolean busy=false;
 void choice(String title,String message,String action,Runnable run){home=false;base(title,"Manual approval required");TextView body=text(message,20);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(80)));TextView cancel=tile(r,"Cancel","",()->optimise());TextView go=tile(r,action,"",run);cancel.setId(View.generateViewId());go.setId(View.generateViewId());cancel.setNextFocusRightId(go.getId());go.setNextFocusLeftId(cancel.getId());cancel.requestFocus();}
 boolean allowed(String pkg){for(String[] e:OPTIONAL)if(e[1].equals(pkg))return true;return false;}
 // Fixed commands only; no user-supplied shell input. API 19 compatible timeout.
 String rootPath=null;
 String runCommand(String[] args){java.lang.Process proc=null;try{proc=new ProcessBuilder(args).redirectErrorStream(true).start();proc.getOutputStream().close();final java.lang.Process child=proc;final java.io.ByteArrayOutputStream output=new java.io.ByteArrayOutputStream();Thread reader=new Thread(()->{try{byte[] buf=new byte[512];int n;while((n=child.getInputStream().read(buf))!=-1){synchronized(output){if(output.size()<4096)output.write(buf,0,n);}}}catch(java.io.IOException ignored){}});reader.setDaemon(true);reader.start();long end=SystemClock.elapsedRealtime()+8000;while(SystemClock.elapsedRealtime()<end){try{int code=proc.exitValue();reader.join(500);synchronized(output){return "Exit "+code+": "+output.toString("UTF-8").trim();}}catch(IllegalThreadStateException e){Thread.sleep(50);}}return "Timeout after 8 seconds";}catch(Exception e){return e.getClass().getSimpleName()+": command could not run";}finally{if(proc!=null)proc.destroy();}}
 String privileged(String command){return rootPath==null?"No verified root binary":runCommand(new String[]{rootPath,"-c",command});}
 String rootReport="Not tested";
 boolean rootAvailable(){rootPath=null;StringBuilder report=new StringBuilder("App UID: "+android.os.Process.myUid()+"\n");for(String path:new String[]{"/system/xbin/su","/system/bin/su","/sbin/su"}){if(!new java.io.File(path).exists()){report.append(path).append(": unavailable\n");continue;}String result=runCommand(new String[]{path,"-c","id"});report.append(path).append(": ").append(result).append("\n");if(result.contains("not allowed to su")){getPreferences(0).edit().putBoolean("root_denied",true).apply();break;}if(result.matches("(?s)^Exit 0: .*\\buid=0(?:\\(root\\))?(?:\\s|$).*")){rootPath=path;break;}}rootReport=report.toString();android.util.Log.i("SoniqLite",rootReport);return rootPath!=null;}
 void rootTest(){choice("Root capability test","Read-only UID checks using existing su binaries. No packages will change. Allow up to 24 seconds.","Test",()->{if(busy)return;busy=true;base("Root capability test","Checking existing binaries. Please wait.");final LinearLayout page=root;new Thread(()->{boolean ok=rootAvailable();final String report=rootReport;handler.post(()->{busy=false;if(!isFinishing()&&!isDestroyed()&&root==page)commands("Root test result",(ok?"Root UID confirmed; package permission not yet verified.":"Root not confirmed; use ADB fallback.")+"\n\n"+report);});}).start();});}
 void confirmDisable(String[] entry){reconcileRestores();choice("Disable "+entry[0]+"?",entry[2]+" No data is deleted. Only proceed if you do not use this feature.","Disable",()->{if(busy||packageState(entry[1])!=1)return;Set<String> tracked=managed();tracked.add(entry[1]);if(!getPreferences(0).edit().putStringSet("optimisation_requested",tracked).commit()){Toast.makeText(this,"Could not save recovery record",Toast.LENGTH_LONG).show();return;}operate(Collections.singletonList(entry[1]),false);});}
 void restoreOne(String[] entry){choice("Restore "+entry[0]+"?","Re-enable this tracked optional app.","Restore",()->operate(Collections.singletonList(entry[1]),true));}
 void restoreAll(){ArrayList<String> pkgs=new ArrayList<>();for(String[] entry:OPTIONAL)if(managed().contains(entry[1])&&packageState(entry[1])==0)pkgs.add(entry[1]);if(pkgs.isEmpty()){Toast.makeText(this,"No tracked disabled apps",Toast.LENGTH_SHORT).show();return;}choice("Restore tracked apps?","Restore "+pkgs.size()+" tracked optional apps. Externally disabled apps are excluded.","Restore",()->operate(pkgs,true));}
 void reconcileRestores(){Set<String> pending=new HashSet<String>(getPreferences(0).getStringSet("restore_pending",Collections.<String>emptySet()));Set<String> tracked=managed();for(String pkg:new HashSet<String>(pending))if(allowed(pkg)&&packageState(pkg)==1){tracked.remove(pkg);pending.remove(pkg);}getPreferences(0).edit().putStringSet("restore_pending",pending).putStringSet("optimisation_requested",tracked).commit();}
 void operate(List<String> pkgs,boolean enable){if(busy)return;if(enable){Set<String> pending=new HashSet<String>(getPreferences(0).getStringSet("restore_pending",Collections.<String>emptySet()));pending.addAll(pkgs);if(!getPreferences(0).edit().putStringSet("restore_pending",pending).commit())return;}busy=true;home=false;base("Package operation","Checking permissions and package state. Please wait.");final LinearLayout page=root;new Thread(()->{boolean access=!getPreferences(0).getBoolean("root_denied",false)&&rootAvailable();StringBuilder fallback=new StringBuilder();StringBuilder results=new StringBuilder();for(String pkg:pkgs){if(!allowed(pkg)||!managed().contains(pkg)||packageState(pkg)!=(enable?0:1))continue;String cmd="pm "+(enable?"enable ":"disable ")+pkg;if(access)results.append(pkg).append(": ").append(privileged(cmd)).append("\n");int actual=packageState(pkg);if(enable&&actual==1){Set<String> tracked=managed();tracked.remove(pkg);getPreferences(0).edit().putStringSet("optimisation_requested",tracked).commit();}results.append(pkg).append(": ").append(actual==1?"Enabled":actual==0?"Disabled":"Unknown").append("\n");if(actual!=(enable?1:0)){if(fallback.length()>0)fallback.append("\n");fallback.append("adb shell /system/xbin/su -c \"").append(cmd).append("\"");}}handler.post(()->{busy=false;cachedApps=null;iconCache.evictAll();if(isFinishing()||isDestroyed()||root!=page)return;if(fallback.length()>0)commands("ADB fallback",results+"\nRun on PC:\n"+fallback+"\nadb shell pm list packages -d\n\nRefresh after running. Restore with pm enable.");else commands("Operation verification",results.length()==0?"No eligible package changes.":results.toString());});}).start();}
 void commands(String title,String cmd){home=false;base(title,"Diagnostics and verification");TextView body=text(cmd,18);body.setPadding(dp(16),dp(12),dp(16),dp(12));body.setFocusable(false);ScrollView scroll=new ScrollView(this);scroll.setFocusable(false);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout r=new LinearLayout(this);root.addView(r,new LinearLayout.LayoutParams(-1,dp(80)));TextView close=tile(r,"Close","",()->optimise());TextView refresh=tile(r,"Refresh","",()->optimise());close.setId(View.generateViewId());refresh.setId(View.generateViewId());close.setNextFocusRightId(refresh.getId());refresh.setNextFocusLeftId(close.getId());close.requestFocus();}
 @Override public void onBackPressed(){if(!home)showHome();else if(!BootReceiver.nativeHome(this)&&!getIntent().hasCategory(Intent.CATEGORY_HOME))super.onBackPressed();}
}
