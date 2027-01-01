package com.withnourak.khatm;
import android.app.PendingIntent;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
/** Fetches the newest app file and hands it to Android's own installer, which accepts it only if it carries this app's signing key.
    Runs only after the person presses the update button. */
public class Install extends BroadcastReceiver {
  static volatile boolean busy; static volatile WeakReference<Main> who=new WeakReference<Main>(null);
  static void tell(String k,int n){ Main m=who.get(); if(m!=null) m.js("window.khatmApk&&khatmApk('"+k+"',"+n+")"); }
  /** Android asks the person once whether this app may install updates. */
  static boolean allowed(Context c){ if(Build.VERSION.SDK_INT<26) return true;
    try { return (Boolean)PackageManager.class.getMethod("canRequestPackageInstalls").invoke(c.getPackageManager()); } catch(Exception e){ return false; } }
  static void allow(Main m){ m.asked=true; try { m.startActivity(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES",Uri.parse("package:"+m.getPackageName()))); } catch(RuntimeException e){ m.asked=false; tell("fail",0); } }
  static void begin(Main m){ who=new WeakReference<Main>(m); if(busy) return; if(!allowed(m)){ tell("perm",0); return; }
    busy=true; final Context c=m.getApplicationContext();
    new Thread(new Runnable(){ public void run(){ File f=new File(c.getCacheDir(),"update.apk");
      try { tell("get",0); fetch(f); String bad=check(c,f); if(bad!=null){ tell(bad,0); return; } tell("put",0); commit(c,f); }
      catch(Exception e){ tell("fail",0); } finally { f.delete(); busy=false; } }}).start(); }
  static void fetch(File f) throws IOException {
    HttpURLConnection h=(HttpURLConnection)new URL(Updater.RAW+"download/khatm.apk?t="+System.currentTimeMillis()/60000).openConnection(); h.setConnectTimeout(12000); h.setReadTimeout(20000); h.setUseCaches(false); h.setRequestProperty("Accept-Encoding","identity");
    try { if(h.getResponseCode()!=200) throw new IOException("http"); int all=h.getContentLength(),got=0,was=-1,n; byte[] b=new byte[32768];
      InputStream in=h.getInputStream(); FileOutputStream o=new FileOutputStream(f);
      try { while((n=in.read(b))>0){ o.write(b,0,n); got+=n; if(got>60000000) throw new IOException("large"); int p=all>0?(int)(got*100L/all):0; if(p/5!=was/5||was<0){ was=p; tell("get",p); } } o.getFD().sync(); } finally { o.close(); in.close(); }
      if(all>0&&got!=all) throw new IOException("short"); } finally { h.disconnect(); } }
  /** Must be this app, and not older than the version that was announced. */
  static String check(Context c,File f){ PackageInfo p=c.getPackageManager().getPackageArchiveInfo(f.getPath(),0);
    if(p==null||!c.getPackageName().equals(p.packageName)) return "fail"; return p.versionCode<Math.max(Updater.APP,Updater.file)?"wait":null; }
  static void commit(Context c,File f) throws Exception { PackageInstaller k=c.getPackageManager().getPackageInstaller();
    for(PackageInstaller.SessionInfo s:k.getMySessions()) try { k.abandonSession(s.getSessionId()); } catch(RuntimeException e){}
    PackageInstaller.SessionParams q=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); q.setAppPackageName(c.getPackageName()); q.setSize(f.length());
    if(Build.VERSION.SDK_INT>=31) try { PackageInstaller.SessionParams.class.getMethod("setRequireUserAction",int.class).invoke(q,2); } catch(Exception e){} // 2: not required, where Android allows it
    int id=k.createSession(q); PackageInstaller.Session s=k.openSession(id); boolean ok=false;
    try { OutputStream o=s.openWrite("app",0,f.length()); InputStream in=new FileInputStream(f); byte[] b=new byte[65536]; int n;
      try { while((n=in.read(b))>0) o.write(b,0,n); s.fsync(o); } finally { in.close(); o.close(); }
      Store.p(c).edit().putBoolean("self",true).commit();
      s.commit(PendingIntent.getBroadcast(c,30,new Intent(c,Install.class),PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?0x02000000:0)).getIntentSender()); ok=true;
    } finally { if(!ok) s.abandon(); s.close(); } }
  @Override public void onReceive(Context c,Intent i){ int s=i.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
    if(s==PackageInstaller.STATUS_PENDING_USER_ACTION){ Intent go=i.getParcelableExtra(Intent.EXTRA_INTENT); Main m=who.get();
      try { if(m!=null) m.startActivity(go); else c.startActivity(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); tell("ask",0); } catch(RuntimeException e){ tell("fail",0); } return; }
    if(s==PackageInstaller.STATUS_SUCCESS) return; // the new version is in place; Boot says so
    Store.p(c).edit().remove("self").commit(); tell(s==PackageInstaller.STATUS_FAILURE_ABORTED?"stop":"fail",s); }
}
