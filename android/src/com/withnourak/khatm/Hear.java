package com.withnourak.khatm;
import ai.onnxruntime.*;
import android.content.Context;
import android.media.*;
import android.os.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.FloatBuffer;
import java.security.MessageDigest;
import java.util.*;
/** The app's own ear: a small model trained on Quran recitation, run on the phone. The sound stays in memory, goes nowhere and is not kept.
    The model is one file, fetched once and used only if its SHA-256 is the expected one. */
class Hear {
  static final String SHA="88f9df290d57b8890275d79187b77515aeeb12626a42bc76cbd0f8bfcaff00f0"; static final int SIZE=36081762;
  static volatile boolean loading,broken; static volatile int pct; static OrtSession net; static boolean using,stale;
  // If the engine ever brings the app down on some phone, it is not tried again after the third time: the phone's own service takes over.
  final Main a; volatile boolean on; Thread rec,work;
  Hear(Main m){ a=m; }
  static File file(Context c){ return new File(new File(c.getFilesDir(),"ear"),"model.onnx"); }
  /** none: this phone cannot run it. get: to be fetched. busy. ready. */
  static String state(Context c){ boolean arm=false; for(String x:Build.SUPPORTED_ABIS) if(x.startsWith("arm")) arm=true; return !arm||broken||Build.VERSION.SDK_INT<26||Store.p(c).getInt("eartry",0)>2?"none":loading?"busy":file(c).length()==SIZE?"ready":"get"; }
  /** auto: asked for by the app itself, so only over a connection that costs nothing. */
  static synchronized void get(final Main m,final boolean auto){ final Context c=m.getApplicationContext(); if(!state(c).equals("get")) return; if(auto&&!Keep.free(c)) return; if(!auto&&!Keep.online(c)){ tell(m,"net"); return; }
    if(c.getFilesDir().getUsableSpace()<120L<<20){ if(!auto) tell(m,"space"); return; } loading=true; pct=0;
    new Thread(new Runnable(){ public void run(){ String r="fail"; for(int i=0;i<4;i++) try { fetch(c,m); r="ok"; break; } catch(Exception e){ try { Thread.sleep(1500); } catch(InterruptedException x){} } loading=false; if(!auto||r.equals("ok")) tell(m,r); }}).start(); }
  static void tell(Main m,String k){ m.js("window.khatmEar&&khatmEar('"+k+"')"); }
  /** Goes on from where an earlier try stopped. */
  static void fetch(Context c,Main m) throws Exception { File f=file(c),t=new File(f.getParentFile(),"part"); f.getParentFile().mkdirs(); long had=t.length(); if(had>=SIZE){ t.delete(); had=0; }
    HttpURLConnection h=(HttpURLConnection)new URL(Updater.RAW+"ear/model.int8.onnx").openConnection(); h.setConnectTimeout(12000); h.setReadTimeout(20000); h.setUseCaches(false); h.setRequestProperty("Accept-Encoding","identity"); if(had>0) h.setRequestProperty("Range","bytes="+had+"-");
    try { int s=h.getResponseCode(); if(s!=200&&s!=206) throw new IOException("http "+s); if(s==200) had=0; InputStream in=h.getInputStream(); FileOutputStream o=new FileOutputStream(t,had>0); try { byte[] b=new byte[65536]; int n,last=-1; while((n=in.read(b))>0){ o.write(b,0,n); had+=n; if(had>SIZE) break; pct=(int)(had*100/SIZE); if(pct!=last){ last=pct; tell(m,""+pct); } } } finally { o.close(); in.close(); } } finally { h.disconnect(); }
    if(had<SIZE) throw new IOException("short"); MessageDigest d=MessageDigest.getInstance("SHA-256"); InputStream in=new FileInputStream(t); byte[] b=new byte[65536]; int n; while((n=in.read(b))>0) d.update(b,0,n); in.close(); StringBuilder x=new StringBuilder(); for(byte y:d.digest()) x.append(String.format("%02x",y)); if(!x.toString().equals(SHA)||!t.renameTo(f)){ t.delete(); throw new IOException("sum"); } }
  static synchronized OrtSession open(Context c) throws Exception { stale=false; if(net==null){ OrtSession.SessionOptions o=new OrtSession.SessionOptions(); o.setIntraOpNumThreads(Math.max(1,Math.min(4,Runtime.getRuntime().availableProcessors()/2))); o.addConfigEntry("session.intra_op.allow_spinning","0"); net=OrtEnvironment.getEnvironment().createSession(file(c).getPath(),o); } return net; }
  /** Gives the memory back once the page is left for a while. */
  static synchronized void close(){ if(using){ stale=true; return; } if(net!=null){ try { net.close(); } catch(Exception e){} net=null; } }
  static float[] run(OrtSession s,float[] x,int f) throws Exception { OrtEnvironment e=OrtEnvironment.getEnvironment(); OnnxTensor a=OnnxTensor.createTensor(e,FloatBuffer.wrap(x),new long[]{1,f,80}),b=OnnxTensor.createTensor(e,java.nio.LongBuffer.wrap(new long[]{f}),new long[]{1}); Map<String,OnnxTensor> in=new HashMap<String,OnnxTensor>(); in.put("x",a); in.put("x_lens",b);
    OrtSession.Result r=null; try { r=s.run(in); FloatBuffer o=((OnnxTensor)r.get(0)).getFloatBuffer(); float[] p=new float[o.remaining()]; o.get(p); return p; } finally { if(r!=null) r.close(); a.close(); b.close(); } }
  /** False when the microphone cannot be had; the caller then says so. */
  void start(){ if(on) return; on=true; a.w.setKeepScreenOn(true);
    final Ear e=new Ear(new Ear.Net(){ public float[] run(float[] x,int f) throws Exception { return Hear.run(net,x,f); }},new Ear.Out(){ public void heard(byte[] q,boolean last){ a.voice(last?"earf":"earp",Base64.encodeToString(q,Base64.NO_WRAP)); }});
    final boolean[] mic={false}; final Thread before=work;
    work=new Thread(new Runnable(){ public void run(){ try { if(before!=null) before.join(4000); } catch(InterruptedException x){}
      final Context c=a.getApplicationContext(); synchronized(Hear.class){ using=true; } Store.p(c).edit().putInt("eartry",Store.p(c).getInt("eartry",0)+1).commit(); try { open(c); Hear.run(net,new float[80*60],60); Store.p(c).edit().putInt("eartry",0).commit(); } catch(Throwable t){ broken=true; on=false; synchronized(Hear.class){ using=false; } a.runOnUiThread(new Runnable(){ public void run(){ a.listen(true); }}); return; }
      if(on) record(e,mic); try { while(on){ if(e.waiting()<Ear.RATE*2/5){ Thread.sleep(40); continue; } e.step(false); } if(rec!=null) rec.join(1500); e.step(true); } catch(Throwable t){ if(on) a.runOnUiThread(new Runnable(){ public void run(){ quit(""); }}); }
      boolean shut; synchronized(Hear.class){ using=false; shut=stale; } if(shut) close(); }}); work.start(); }
  void record(final Ear e,final boolean[] mic){ rec=new Thread(new Runnable(){ public void run(){ android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO); AudioRecord r=null; try { int min=AudioRecord.getMinBufferSize(Ear.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        for(int src:new int[]{MediaRecorder.AudioSource.VOICE_RECOGNITION,MediaRecorder.AudioSource.MIC}){ r=new AudioRecord(src,Ear.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,Ear.RATE*2)); if(r.getState()==AudioRecord.STATE_INITIALIZED) break; r.release(); r=null; }
        if(r==null) throw new IOException("mic"); r.startRecording(); if(r.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING) throw new IOException("mic"); a.voice("ready",""); short[] s=new short[1600]; while(on){ int n=r.read(s,0,s.length); if(n<0) throw new IOException("mic"); e.add(s,n); } }
      catch(Exception x){ if(on) a.runOnUiThread(new Runnable(){ public void run(){ quit("mic"); }}); } finally { if(r!=null){ try { r.stop(); } catch(RuntimeException x){} r.release(); } } }}); rec.start(); }
  void stop(){ if(!on) return; on=false; if(a.w!=null) a.w.setKeepScreenOn(false); }
  void quit(String why){ stop(); a.voice("fail",why); }
}
