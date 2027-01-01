package com.withnourak.khatm;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.webkit.*;
import org.json.*;
import java.io.*;
import java.util.*;
public class Main extends Activity {
  static final String HOST="appassets.androidplatform.net", HOME="https://"+HOST+"/index.html";
  /** The page may reach only the mushaf fonts, the recitation and the topic titles; it can load no outside script, frame or form. */
  static final String RULES="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline' https://fonts.googleapis.com; font-src data: blob: https://"+HOST+" https://cdn.jsdelivr.net https://unpkg.com; img-src data: blob:; media-src data: blob: https://everyayah.com https://mirrors.quranicaudio.com; connect-src https://raw.githubusercontent.com/ashamsITQAN/unwan/main/ https://cdn.jsdelivr.net https://unpkg.com https://everyayah.com https://mirrors.quranicaudio.com; base-uri 'none'; form-action 'none'; frame-src 'none'; object-src 'none'";
  WebView w; android.widget.FrameLayout box; boolean checking,asked; Voice ear; Hear own; Say mouth;
  @Override protected void onCreate(Bundle b){
    super.onCreate(b);
    w=new WebView(this); w.setBackgroundColor(0xFF0F4A40); box=new android.widget.FrameLayout(this); box.setBackgroundColor(0xFF0F4A40); box.addView(w,new android.widget.FrameLayout.LayoutParams(-1,-1)); Edges.room(box); setContentView(box);
    Edges.back(this,new Runnable(){ public void run(){ back(); }});
    WebSettings s=w.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setGeolocationEnabled(false); s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW); CookieManager.getInstance().setAcceptCookie(false); s.setTextZoom(100); s.setMediaPlaybackRequiresUserGesture(false);
    w.addJavascriptInterface(new Bridge(),"KhatmApp");
    w.setWebChromeClient(new WebChromeClient());
    w.setWebViewClient(new WebViewClient(){
      @SuppressWarnings("deprecation") @Override public boolean shouldOverrideUrlLoading(WebView v,String u){ return out(u); }
      @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){ return serve(r.getUrl()); }
    });
    Updater.begin(this); w.loadUrl(HOME);
    Voice.heal(this); Remind.plan(this); check(false);
  }
  /** Links leave the app: only the app's own page opens here. */
  boolean out(String u){ Uri x=Uri.parse(u); if(HOST.equals(x.getHost())) return false; open(u); return true; }
  void open(String u){ if(!u.startsWith("https://")) return; try { startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u))); } catch(ActivityNotFoundException e){} }
  WebResourceResponse serve(Uri u){
    try {
      if(HOST.equals(u.getHost())){ String p=u.getPath();
        if("/index.html".equals(p)) { Map<String,String> h=new HashMap<String,String>(); h.put("Content-Security-Policy",RULES); h.put("X-Content-Type-Options","nosniff"); h.put("Referrer-Policy","no-referrer"); return new WebResourceResponse("text/html","UTF-8",200,"OK",h,Updater.open(this)); }
        if("/font.woff2".equals(p)) return font(); }
      if(("cdn.jsdelivr.net".equals(u.getHost())||"unpkg.com".equals(u.getHost()))&&u.getPath().contains(MUSHAF)) return mushafPage(u);
      if(("everyayah.com".equals(u.getHost())||"mirrors.quranicaudio.com".equals(u.getHost()))&&u.getPath().contains(VOICE)) return ayah(u);
      if("raw.githubusercontent.com".equals(u.getHost())&&u.getPath().startsWith(TOPICS)) return topics(u);
      if("fonts.googleapis.com".equals(u.getHost())) return new WebResourceResponse("text/css","UTF-8",new ByteArrayInputStream(("@font-face{font-family:'Noto Sans Arabic';font-weight:100 900;src:url(https://"+HOST+"/font.woff2) format('woff2')}").getBytes("UTF-8")));
    } catch(IOException e){}
    return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",new HashMap<String,String>(),new ByteArrayInputStream(new byte[0]));
  }
  /** Mushaf page fonts: fetched once from the public package, then kept on the phone so the page opens without a connection. */
  static final String MUSHAF="/@tlawat/mushaf-fonts-qpc-v4-tajweed@1.20260912.0/fonts/";
  File shelf(){ File d=new File(getFilesDir(),"mushaf"); d.mkdirs(); return d; }
  WebResourceResponse mushafPage(Uri u) throws IOException { String n=u.getLastPathSegment(); if(n==null||!n.matches("p\\d{1,3}\\.woff2?")) throw new IOException("name");
    File f=new File(shelf(),n); if(!f.exists()){ byte[] b; try { b=Updater.get("https://"+u.getHost()+u.getPath(),1000000); } catch(Exception e){ throw new IOException("net"); } if(!Keep.type(b)) throw new IOException("font"); Keep.put(this,b,f); }
    Map<String,String> h=new HashMap<String,String>(); h.put("Access-Control-Allow-Origin","*"); return new WebResourceResponse("font/woff2",null,200,"OK",h,new FileInputStream(f)); }
  /** Topic titles: the page asks once a day whether their source has a newer, reviewed version. */
  static final String TOPICS="/ashamsITQAN/unwan/main/";
  WebResourceResponse topics(Uri u) throws IOException { String n=u.getPath().substring(TOPICS.length()); if(!n.equals("version.json")&&!n.equals("data/unwan-compact.json")) throw new IOException("name");
    byte[] b; try { b=Updater.get("https://raw.githubusercontent.com"+TOPICS+n,1000000); } catch(Exception e){ throw new IOException("net"); }
    Map<String,String> h=new HashMap<String,String>(); h.put("Access-Control-Allow-Origin","*"); return new WebResourceResponse("application/json","UTF-8",200,"OK",h,new ByteArrayInputStream(b)); }
  /** Recitation, one file per ayah. Kept in the cache so a repeated ayah costs no data; the oldest go first past 300 MB. */
  static final String VOICE="/Husary_Muallim_128kbps/"; static final long ROOM=300L<<20; static final Object GATE=new Object();
  WebResourceResponse ayah(Uri u) throws IOException { String n=u.getLastPathSegment(); if(n==null||!n.matches("\\d{6}\\.mp3")) throw new IOException("name");
    File d=new File(getCacheDir(),"voice"),f=new File(d,n); d.mkdirs(); File own=Keep.file(this,n); if(own.exists()) return sound(own);
    if(!f.exists()){ byte[] b; try { b=Updater.get("https://"+u.getHost()+u.getPath(),40000000); } catch(Exception e){ throw new IOException("net"); }
      if(b.length<2000||!((b[0]=='I'&&b[1]=='D'&&b[2]=='3')||(b[0]==(byte)0xFF&&(b[1]&0xE0)==0xE0))) throw new IOException("mp3");
      synchronized(GATE){ File t=File.createTempFile("get",".tmp",getCacheDir()); FileOutputStream o=new FileOutputStream(t); try { o.write(b); } finally { o.close(); } if(!t.renameTo(f)) throw new IOException("keep"); trim(d,f); } }
    else f.setLastModified(System.currentTimeMillis());
    return sound(f); }
  WebResourceResponse sound(File f) throws IOException { Map<String,String> h=new HashMap<String,String>(); h.put("Access-Control-Allow-Origin","*"); return new WebResourceResponse("audio/mpeg",null,200,"OK",h,new FileInputStream(f)); }
  static void trim(File d,File keep){ File[] x=d.listFiles(); if(x==null) return; long n=0; for(File q:x) n+=q.length(); if(n<=ROOM) return;
    final Map<File,Long> m=new HashMap<File,Long>(); for(File q:x) m.put(q,q.lastModified()); Arrays.sort(x,new Comparator<File>(){ public int compare(File a,File b){ return m.get(a).compareTo(m.get(b)); }});
    for(File q:x){ if(n<=ROOM*3/4) break; if(q.equals(keep)) continue; long z=q.length(); if(q.delete()) n-=z; } }
  WebResourceResponse font() throws IOException { Map<String,String> h=new HashMap<String,String>(); h.put("Access-Control-Allow-Origin","*"); return new WebResourceResponse("font/woff2",null,200,"OK",h,getAssets().open("font.woff2")); }
  void js(final String x){ runOnUiThread(new Runnable(){ public void run(){ if(w!=null) w.evaluateJavascript(x,null); }}); }
  void check(final boolean manual){ if(checking) return; checking=true; final Context c=getApplicationContext();
    new Thread(new Runnable(){ public void run(){ final String k=Updater.check(c); checking=false;
      if(manual||"web".equals(k)||"apk".equals(k)) js("(function f(n){if(window.khatmUpdate)khatmUpdate('"+k+"',"+manual+","+Updater.latest+");else if(n)setTimeout(function(){f(n-1)},500)})(20)"); }}).start(); }
  void voice(String k,String t){ js("window.khatmVoice&&khatmVoice('"+k+"',"+JSONObject.quote(t)+")"); }
  void listen(boolean on){ if(!on){ if(own!=null) own.stop(); if(ear!=null) ear.stop(); return; } if(checkSelfPermission("android.permission.RECORD_AUDIO")!=0){ requestPermissions(new String[]{"android.permission.RECORD_AUDIO"},2); return; } if(Hear.state(this).equals("ready")){ if(own==null) own=new Hear(this); own.start(); return; } if(ear==null) ear=new Voice(this); ear.start(); }
  /** Back from the settings screen: go on with the update if it was allowed there. */
  @Override protected void onResume(){ super.onResume(); if(asked){ asked=false; if(Install.allowed(this)) Install.begin(this); else Install.tell("no",0); } }
  @Override protected void onStop(){ super.onStop(); if(own!=null) own.stop(); Hear.close(); if(ear!=null) ear.stop(); if(mouth!=null){ mouth.hush(); mouth.tell("done"); } Widget.refresh(this); }
  @Override protected void onDestroy(){ if(Keep.who==this) Keep.who=null; if(own!=null) own.stop(); if(ear!=null) ear.end(); if(mouth!=null) mouth.end(); if(w!=null){ w.destroy(); w=null; } super.onDestroy(); }
  void back(){ if(w!=null) w.evaluateJavascript("!!(window.khatmBack&&khatmBack())",new ValueCallback<String>(){ public void onReceiveValue(String v){ if(!"true".equals(v)) moveTaskToBack(true); }}); }
  @Override public void onBackPressed(){ back(); }
  @Override public void onRequestPermissionsResult(int q,String[] p,int[] g){ if(q==2){ if(g.length>0&&g[0]==0) listen(true); else voice("fail","mic"); return; } if(g.length>0&&g[0]!=0) js("window.khatmDenied&&khatmDenied()"); }
  /** What the page may ask of the phone. */
  class Bridge {
    @JavascriptInterface public String load(){ return Store.p(Main.this).getString("log",""); }
    @JavascriptInterface public void save(String x){ if(x!=null&&x.startsWith("{")) Store.p(Main.this).edit().putString("log",x).commit(); }
    @JavascriptInterface public void state(String x){ Store.p(Main.this).edit().putString("state",x).commit(); Widget.refresh(Main.this); }
    @JavascriptInterface public void ready(){ Store.p(Main.this).edit().putInt("tries",0).apply(); }
    @JavascriptInterface public String version(){ return "النسخة "+Updater.current(Main.this); }
    /** The person confirmed leaving: close the app. */
    @JavascriptInterface public void leave(){ runOnUiThread(new Runnable(){ public void run(){ finishAndRemoveTask(); }}); }
    /** The number of the installed app file, which can be older than the page. */
    @JavascriptInterface public String file(){ try { return getPackageManager().getPackageInfo(getPackageName(),0).versionName; } catch(Exception e){ return ""; } }
    /** Recitation: the page asks the phone to listen, and to stop. */
    @JavascriptInterface public void listen(final boolean on){ runOnUiThread(new Runnable(){ public void run(){ Main.this.listen(on); }}); }
    /** The tafsir read aloud: one sentence on each line. */
    /** The app's own ear for recitation: none, get, busy or ready; and its one file. */
    @JavascriptInterface public String ear(){ return Hear.state(Main.this); }
    @JavascriptInterface public int earPct(){ return Hear.pct; }
    @JavascriptInterface public void earGet(boolean auto){ Hear.get(Main.this,auto); }
    @JavascriptInterface public void say(final String x){ if(x==null||x.length()>60000) return; runOnUiThread(new Runnable(){ public void run(){ if(mouth==null) mouth=new Say(Main.this); mouth.say(x); }}); }
    @JavascriptInterface public void hush(){ runOnUiThread(new Runnable(){ public void run(){ if(mouth!=null) mouth.hush(); }}); }
    /** Opens the phone's own text-to-speech settings, where an Arabic voice can be added. */
    @JavascriptInterface public void voices(){ runOnUiThread(new Runnable(){ public void run(){ try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); } catch(RuntimeException e){ try { startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS)); } catch(RuntimeException x){} } }}); }
    /** The mushaf fills the whole screen: the phone's own bars step aside, and a swipe from the edge shows them for a moment. */
    @JavascriptInterface public void full(final boolean on){ runOnUiThread(new Runnable(){ public void run(){ if(w==null) return; box.setBackgroundColor(on?0xFF000000:0xFF0F4A40); w.setSystemUiVisibility(on?android.view.View.SYSTEM_UI_FLAG_FULLSCREEN|android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:0); }}); }
    /** Files for use without a connection: names separated by commas. What the app asks for on its own waits for Wi-Fi. */
    @JavascriptInterface public void keep(String names,boolean auto){ if(names!=null&&names.length()<200000) Keep.add(Main.this,names,auto); }
    @JavascriptInterface public void keepGo(){ Keep.go(Main.this); }
    @JavascriptInterface public void keepStop(){ Keep.stop(Main.this); }
    @JavascriptInterface public void keepDrop(){ Keep.drop(Main.this); }
    @JavascriptInterface public String kept(){ return Keep.state(Main.this); }
    @JavascriptInterface public String keptVoices(){ return Keep.list(Main.this); }
    @JavascriptInterface public boolean online(){ return Keep.online(Main.this); }
    /** Arabic for the phone's own listening without a connection. */
    @JavascriptInterface public void ears(){ runOnUiThread(new Runnable(){ public void run(){ Voice.pack(Main.this); }}); }
    /** This version can fetch the recitation. */
    @JavascriptInterface public boolean audio(){ return true; }
    /** How many mushaf pages are already on the phone. */
    @JavascriptInterface public int mushaf(){ String[] x=shelf().list(); return x==null?0:x.length; }
    @JavascriptInterface public void check(){ Main.this.check(true); }
    @JavascriptInterface public void apply(){ runOnUiThread(new Runnable(){ public void run(){ Updater.begin(Main.this); w.loadUrl(HOME+"?v="+Updater.current(Main.this)); }}); }
    /** Downloads the newest app file and installs it over this one. */
    @JavascriptInterface public void install(){ runOnUiThread(new Runnable(){ public void run(){ Install.begin(Main.this); }}); }
    @JavascriptInterface public void allow(){ runOnUiThread(new Runnable(){ public void run(){ Install.allow(Main.this); }}); }
    @JavascriptInterface public void openRelease(){ runOnUiThread(new Runnable(){ public void run(){ Main.this.open(Updater.RELEASE); }}); }
    @JavascriptInterface public void share(final String x){ runOnUiThread(new Runnable(){ public void run(){ startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,x),"مشاركة")); }}); }
    @JavascriptInterface public void copy(String x){ ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("khatm",x)); }
    /** Gives the page the copied text only if it is a record of this app. */
    @JavascriptInterface public String paste(){ try { ClipData d=((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip(); String x=d==null||d.getItemCount()==0?"":String.valueOf(d.getItemAt(0).coerceToText(Main.this)); return x.trim().startsWith("KHATM1:")?x:""; } catch(Exception e){ return ""; } }
    @JavascriptInterface public String reminders(){ try { JSONArray a=new JSONArray(); for(int i=0;i<2;i++) a.put(new JSONObject().put("on",Remind.on(Main.this,i)).put("t",Remind.time(Main.this,i))); return a.toString(); } catch(JSONException e){ return "[{\"on\":false,\"t\":\"06:15\"},{\"on\":false,\"t\":\"21:00\"}]"; } }
    @JavascriptInterface public void remind(int i,boolean on,String t){ if(i<0||i>1||!t.matches("\\d\\d:\\d\\d")) return;
      Store.p(Main.this).edit().putBoolean("r"+i,on).putString("t"+i,t).commit(); Remind.plan(Main.this,i);
      if(on&&Build.VERSION.SDK_INT>=33) runOnUiThread(new Runnable(){ public void run(){ if(checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1); }}); }
  }
}
