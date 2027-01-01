package com.withnourak.khatm;
import android.content.*;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
/** Gets page updates from the project's GitHub repository. A page is used only if the owner's signature and its SHA-256 match. */
final class Updater {
  static final int APP=30, API=1;
  static final String RAW="https://raw.githubusercontent.com/Withnourak/quran-khatm-journey/main/";
  static final String RELEASE="https://github.com/Withnourak/quran-khatm-journey/raw/main/download/khatm.apk";
  static volatile int latest=0,file=0;
  static File page(Context c){ return new File(c.getFilesDir(),"page.html"); }
  static byte[] all(InputStream in,int max) throws IOException { ByteArrayOutputStream o=new ByteArrayOutputStream(); byte[] b=new byte[16384]; int n; while((n=in.read(b))>0){ o.write(b,0,n); if(o.size()>max) throw new IOException("large"); } in.close(); return o.toByteArray(); }
  static byte[] get(String u,int max) throws Exception {
    HttpURLConnection h=(HttpURLConnection)new URL(u).openConnection(); h.setConnectTimeout(12000); h.setReadTimeout(20000); h.setUseCaches(false);
    try { int s=h.getResponseCode(); if(s==404) throw new FileNotFoundException(); if(s!=200) throw new IOException("http "+s); return all(h.getInputStream(),Math.max(max,4000000)); } finally { h.disconnect(); }
  }
  static String sha(byte[] b) throws Exception { StringBuilder s=new StringBuilder(); for(byte x:MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x",x)); return s.toString(); }
  static int bundled(Context c){ try { return new JSONObject(new String(all(c.getAssets().open("version.json"),10000),"UTF-8")).getInt("web"); } catch(Exception e){ return 0; } }
  /** The version in use: a downloaded page counts only if newer than the one in the app. */
  static int current(Context c){ int w=Store.p(c).getInt("web",0), b=bundled(c); return w>b&&page(c).exists()?w:b; }
  /** Returns none, web, apk, private or fail. */
  static String check(Context c){
    try {
      JSONObject v=new JSONObject(new String(get(RAW+"version.json?t="+System.currentTimeMillis()/60000,10000),"UTF-8"));
      SharedPreferences p=Store.p(c); int web=v.getInt("web"); latest=web; file=v.optInt("apk",1);
      // A new page comes first, even when a new app file is also waiting: the page never waits for an install.
      String rest=v.optInt("apk",1)>APP?"apk":"none";
      if(web<=current(c)||v.optInt("api",1)>API||web==p.getInt("bad",0)) return rest;
      byte[] b=get(RAW+"index.html?v="+web,4000000);
      if(!Seal.ok(web,v.getString("sha256"),v.optInt("api",1),v.optInt("apk",1),v.optString("sig"))) return rest; // not signed by the owner
      if(!sha(b).equalsIgnoreCase(v.getString("sha256"))) return rest; // GitHub has not refreshed both files yet
      File t=new File(c.getFilesDir(),"page.tmp"); FileOutputStream o=new FileOutputStream(t); o.write(b); o.getFD().sync(); o.close();
      if(!t.renameTo(page(c))) return "fail";
      p.edit().putInt("web",web).putInt("tries",0).commit(); return "web";
    } catch(FileNotFoundException e){ return "private"; } catch(Exception e){ return "fail"; }
  }
  /** Opens the page to show. A downloaded page that did not start twice in a row is dropped for the one in the app. */
  static InputStream open(Context c) throws IOException {
    SharedPreferences p=Store.p(c); int w=p.getInt("web",0);
    if(w>bundled(c)&&page(c).exists()) return new FileInputStream(page(c));
    return c.getAssets().open("index.html");
  }
  static void begin(Context c){ SharedPreferences p=Store.p(c); int w=p.getInt("web",0); if(w<=bundled(c)) return;
    int n=p.getInt("tries",0); if(n>=2){ page(c).delete(); p.edit().putInt("bad",w).putInt("web",0).putInt("tries",0).commit(); }
    else p.edit().putInt("tries",n+1).commit(); }
}
