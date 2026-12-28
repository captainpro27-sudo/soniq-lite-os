package org.soniqlite;
import android.content.Context;
import android.content.pm.*;
import java.net.URL;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
final class OtaCheck {
 interface Progress { void update(String message); }
 static final long MAX=32L*1024*1024;
 static boolean validRepo(String s){return s!=null&&s.matches("[A-Za-z0-9_-]{1,100}/[A-Za-z0-9_.-]{1,100}")&&!s.endsWith("/.")&&!s.endsWith("/..");}
 static String installed(Context app){try{PackageInfo p=app.getPackageManager().getPackageInfo(app.getPackageName(),0);return p.versionName+" ("+p.versionCode+")";}catch(Exception e){return "Unknown";}}
 static String check(Context app,String repo,boolean probe,boolean download,Progress progress){Tls12Factory tls=null;File temp=null;try{
  if(!probe&&!validRepo(repo))return "Invalid repository";
  tls=new Tls12Factory(app);
  JSONObject data=get(probe?"https://api.github.com/":"https://api.github.com/repos/"+repo+"/releases/latest",262144,tls);
  if(probe)return tls.details()+"\nHTTPS connection successful.\nGitHub API responded using bundled CA and hostname validation.";
  if(data.optBoolean("draft")||data.optBoolean("prerelease"))throw new IOException("Not a stable release");
  String body=data.optString("body","");
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?m)^SONIQ_VERSION_CODE: ([0-9]{1,9})\\s*$").matcher(body);
  if(!m.find())throw new IOException("Missing SONIQ_VERSION_CODE");
  int code=Integer.parseInt(m.group(1));
  PackageManager pm=app.getPackageManager(); PackageInfo current=pm.getPackageInfo(app.getPackageName(),PackageManager.GET_SIGNATURES);
  String summary="Installed: "+installed(app)+"\nPublished: "+data.optString("tag_name","")+" ("+code+")";
  if(code<=current.versionCode)return summary+"\nNo newer release found.";
  JSONArray assets=data.getJSONArray("assets"); JSONObject asset=null;
  for(int i=0;i<assets.length();i++){JSONObject a=assets.getJSONObject(i);if("soniq-lite.apk".equals(a.optString("name"))){if(asset!=null)throw new IOException("Duplicate APK asset");asset=a;}}
  if(asset==null)throw new IOException("Missing soniq-lite.apk release asset");
  String digest=asset.optString("digest","");
  if(!digest.matches("sha256:[a-fA-F0-9]{64}"))throw new IOException("Missing GitHub SHA-256 digest");
  long size=asset.optLong("size",-1);if(size<=0||size>MAX)throw new IOException("Invalid APK size");
  if(!download)return summary+"\nUpdate available: "+size/1024+" KiB\n"+body.substring(0,Math.min(body.length(),240))+"\nSelect Download update to verify APK.";
  File dir=new File(app.getFilesDir(),"ota");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create OTA directory");
  clearPartialDownloads(dir);
  File verified=new File(dir,"verified.apk");if(verified.exists()&&!verified.delete())throw new IOException("Cannot clear previous APK");
  if(dir.getUsableSpace()<size+8*1024*1024)throw new IOException("Insufficient storage");
  temp=File.createTempFile("download-",".part",dir);
  URL url=new URL(asset.getString("browser_download_url"));
  if(!"github.com".equalsIgnoreCase(url.getHost())||!url.getPath().startsWith("/"+repo+"/releases/download/"))throw new IOException("Unexpected release URL");
  HttpsURLConnection c=openDownload(url,tls);MessageDigest md=MessageDigest.getInstance("SHA-256");long total=0;long last=0;
  try{try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(temp)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");total+=n;if(total>size)throw new IOException("APK exceeds declared size");out.write(b,0,n);md.update(b,0,n);long now=android.os.SystemClock.elapsedRealtime();if(now-last>=500){progress.update("Downloading: "+(100*total/size)+"%");last=now;}}out.getFD().sync();}}finally{c.disconnect();}
  if(total!=size||!digest.substring(7).equalsIgnoreCase(hex(md.digest())))throw new IOException("APK SHA-256 or size mismatch");
  progress.update("Checking APK identity and signing certificate...");
  PackageInfo candidate=pm.getPackageArchiveInfo(temp.getAbsolutePath(),PackageManager.GET_SIGNATURES);
  if(candidate==null||!app.getPackageName().equals(candidate.packageName)||candidate.versionCode!=code||candidate.versionCode<=current.versionCode)throw new IOException("APK package or version mismatch");
  if(current.signatures==null||candidate.signatures==null||current.signatures.length==0||!new HashSet<Signature>(Arrays.asList(current.signatures)).equals(new HashSet<Signature>(Arrays.asList(candidate.signatures))))throw new IOException("APK signing certificate mismatch");
  if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");
  if(!temp.renameTo(verified))throw new IOException("Cannot retain verified APK");
  if(!app.getSharedPreferences("ota",0).edit().putString("verifiedDigest",digest.substring(7)).putInt("verifiedCode",code).commit()){verified.delete();throw new IOException("Cannot save verification record");}
  return summary+"\nDownload verified: SHA-256, package, version and signing certificate match.\nSaved privately. Select Install update.";
 }catch(Exception | LinkageError e){if(Thread.currentThread().isInterrupted()||e instanceof InterruptedIOException&&!(e instanceof java.net.SocketTimeoutException))return "Update cancelled. Download again when ready.";return "Update failed: "+e.getClass().getSimpleName()+"\n"+String.valueOf(e.getMessage());}finally{if(temp!=null)temp.delete();}}
 static String verifyInstall(Context app)throws Exception{return verifyFile(app,new File(app.getFilesDir(),"ota/verified.apk"));}
 static String verifyFile(Context app,File f)throws Exception{
  android.content.SharedPreferences p=app.getSharedPreferences("ota",0);
  if(!f.isFile()||f.length()<=0||f.length()>MAX)throw new IOException("Download update first");
  MessageDigest md=MessageDigest.getInstance("SHA-256");
  try(InputStream in=new FileInputStream(f)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}
  if(!hex(md.digest()).equalsIgnoreCase(p.getString("verifiedDigest","")))throw new IOException("APK checksum mismatch; download again");
  PackageManager pm=app.getPackageManager();
  PackageInfo current=pm.getPackageInfo(app.getPackageName(),PackageManager.GET_SIGNATURES),candidate=pm.getPackageArchiveInfo(f.getAbsolutePath(),PackageManager.GET_SIGNATURES);
  if(candidate==null||!app.getPackageName().equals(candidate.packageName)||candidate.versionCode<=current.versionCode||candidate.versionCode!=p.getInt("verifiedCode",-1))throw new IOException("APK identity or version mismatch");
  if(current.signatures==null||candidate.signatures==null||current.signatures.length==0||!new HashSet<Signature>(Arrays.asList(current.signatures)).equals(new HashSet<Signature>(Arrays.asList(candidate.signatures))))throw new IOException("APK signing certificate mismatch");
  return candidate.versionName+" ("+candidate.versionCode+")";
 }
 static File legacyStage(Context app)throws Exception{
  verifyInstall(app);
  File dir=app.getDir("installer_stage",Context.MODE_PRIVATE);
  File apk=new File(dir,"update.apk");
  if(apk.exists()&&!apk.delete())throw new IOException("Cannot clear old staging file");
  boolean ready=false;
  try{
   try(InputStream in=new FileInputStream(new File(app.getFilesDir(),"ota/verified.apk"));FileOutputStream out=new FileOutputStream(apk)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)out.write(b,0,n);out.getFD().sync();}
   verifyFile(app,apk);
   if(!apk.setReadable(true,false)||!dir.setExecutable(true,false))throw new IOException("Cannot share staged APK with legacy installer");
   ready=true;return apk;
  }finally{if(!ready)clearStage(app);}
 }
 static void clearStage(Context app){File dir=app.getDir("installer_stage",Context.MODE_PRIVATE);File apk=new File(dir,"update.apk");if(apk.exists()){apk.setReadable(false,false);apk.setReadable(true,true);if(!apk.delete())android.util.Log.w("SoniqLite","Could not remove staged APK");}dir.setExecutable(false,false);dir.setExecutable(true,true);}
 static void reconcileInstalled(Context app){
  try{
   android.content.SharedPreferences p=app.getSharedPreferences("ota",0);
   int verified=p.getInt("verifiedCode",-1), pending=p.getInt("pendingInstallCode",-1);
   if(verified<=0&&pending<=0)return;
   PackageInfo current=app.getPackageManager().getPackageInfo(app.getPackageName(),0);
   if(verified>0&&verified<=current.versionCode){
    clearStage(app);
    File apk=new File(app.getFilesDir(),"ota/verified.apk");
    if(!apk.exists()||apk.delete())p.edit().remove("verifiedCode").remove("verifiedDigest").apply();
   }
   if(pending>0&&pending<=current.versionCode){
    p.edit().remove("pendingInstallCode").putString("lastInstallStatus","Installed version confirmed: "+current.versionName+" ("+current.versionCode+")").apply();
   }
  }catch(Exception e){android.util.Log.w("SoniqLite","OTA reconciliation failed",e);}
 }
 static String storageReport(Context app){
  android.content.SharedPreferences p=app.getSharedPreferences("ota",0);
  File dir=new File(app.getFilesDir(),"ota");
  File verified=new File(dir,"verified.apk");
  File stage=new File(app.getApplicationInfo().dataDir,"app_installer_stage/update.apk");
  File[] parts=dir.listFiles((d,n)->n.startsWith("download-")&&n.endsWith(".part"));
  long bytes=0;int count=0;
  if(parts!=null)for(File part:parts)if(part.isFile()){count++;bytes+=part.length();}
  boolean readable=!dir.exists()||parts!=null;
  return "Installed: "+installed(app)+"\nVerified APK: "+fileStatus(verified)+"\nInstaller copy: "+fileStatus(stage)
   +"\nPartial downloads: "+(readable?count+" ("+bytes+" bytes)":"Unavailable")
   +"\nVerified version code: "+p.getInt("verifiedCode",-1)
   +"\nPending install code: "+p.getInt("pendingInstallCode",-1)
   +"\nAvailable app storage: "+(app.getFilesDir().getUsableSpace()/1048576)+" MiB"
   +"\n"+p.getString("lastInstallStatus","No installation result recorded");
 }
 private static void clearPartialDownloads(File dir)throws IOException{
  File[] parts=dir.listFiles((d,n)->n.startsWith("download-")&&n.endsWith(".part"));
  if(parts==null)throw new IOException("Cannot inspect OTA directory");
  for(File part:parts)if(part.isFile()&&!part.delete())throw new IOException("Cannot remove incomplete download");
 }
 private static String fileStatus(File f){return f.exists()?f.length()+" bytes":"Absent";}
 private static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.US,"%02x",b&255));return s.toString();}
 private static HttpsURLConnection connect(URL u,Tls12Factory tls)throws Exception{if(!"https".equals(u.getProtocol())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))throw new IOException("HTTPS URL required");HttpsURLConnection c=(HttpsURLConnection)u.openConnection();c.setSSLSocketFactory(tls);c.setConnectTimeout(10000);c.setReadTimeout(10000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","SONIQ-Lite-OS/1.1.10");return c;}
 private static HttpsURLConnection openDownload(URL u,Tls12Factory tls)throws Exception{for(int i=0;i<5;i++){String h=u.getHost().toLowerCase(Locale.US);if(!h.equals("github.com")&&!h.equals("release-assets.githubusercontent.com")&&!h.equals("objects.githubusercontent.com"))throw new IOException("Unexpected download host");HttpsURLConnection c=connect(u,tls);boolean keep=false;try{int status=c.getResponseCode();if(status==200){keep=true;return c;}if(status!=301&&status!=302&&status!=303&&status!=307&&status!=308)throw new IOException("Download HTTP "+status);String location=c.getHeaderField("Location");if(location==null)throw new IOException("Missing redirect");u=new URL(u,location);}finally{if(!keep)c.disconnect();}}throw new IOException("Too many redirects");}
 private static JSONObject get(String url,int limit,Tls12Factory tls)throws Exception{HttpsURLConnection c=connect(new URL(url),tls);try{c.setRequestProperty("Accept","application/vnd.github+json");int status=c.getResponseCode();if(status!=200)throw new IOException("HTTP "+status);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Response too large");out.write(b,0,n);}return new JSONObject(out.toString("UTF-8"));}}finally{c.disconnect();}}
}
