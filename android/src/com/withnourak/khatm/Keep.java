package com.withnourak.khatm;
import android.content.Context;
import android.net.*;
import java.io.*;
import java.util.*;
/** Files kept on the phone for good, so the mushaf and the recitation work without a connection: page fonts and one sound file per ayah.
    The list of what is still missing is saved, and goes on the next time the app is open. Things asked for by the app itself wait for
    a connection that costs nothing; what the person asks for uses any connection. */
class Keep {
  static final String[] FONTS={"https://cdn.jsdelivr.net/npm"+Main.MUSHAF,"https://unpkg.com"+Main.MUSHAF}, VOICES={"https://everyayah.com/data"+Main.VOICE,"https://mirrors.quranicaudio.com/everyayah"+Main.VOICE};
  static final LinkedHashSet<String> want=new LinkedHashSet<String>(); static final Set<String> now=new HashSet<String>();
  static int total,workers,bad; static boolean any,loaded; static String why=""; static long told; static volatile Main who;
  static boolean voice(String n){ return n.matches("\\d{6}\\.mp3"); }
  static boolean font(String n){ return n.matches("p\\d{1,3}\\.woff2?"); }
  static File dir(Context c,String n){ File d=new File(c.getFilesDir(),n.endsWith(".mp3")?"voice":"mushaf"); d.mkdirs(); return d; }
  static File file(Context c,String n){ return new File(dir(c,n),n); }
  static NetworkInfo net(Context c){ try { NetworkInfo i=((ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE)).getActiveNetworkInfo(); return i!=null&&i.isConnected()?i:null; } catch(RuntimeException e){ return null; } }
  static boolean online(Context c){ return net(c)!=null; }
  static boolean free(Context c){ try { return online(c)&&!((ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE)).isActiveNetworkMetered(); } catch(RuntimeException e){ return false; } }
  static synchronized void load(Context c){ if(loaded) return; loaded=true; any=Store.p(c).getBoolean("keepany",false);
    try { for(String n:new String(Updater.all(new FileInputStream(new File(c.getFilesDir(),"keep.txt")),200000),"UTF-8").split(",")) if((voice(n)||font(n))&&!file(c,n).exists()) want.add(n); } catch(IOException e){} total=want.size(); }
  static synchronized void note(Context c){ StringBuilder s=new StringBuilder(); for(String n:want) s.append(n).append(','); try { FileOutputStream o=new FileOutputStream(new File(c.getFilesDir(),"keep.txt")); try { o.write(s.toString().getBytes("UTF-8")); } finally { o.close(); } } catch(IOException e){} Store.p(c).edit().putBoolean("keepany",any).commit(); }
  static synchronized void add(Main m,String names,boolean auto){ who=m; Context c=m.getApplicationContext(); load(c); int k=want.size();
    for(String n:names.split(",")) if((voice(n)||font(n))&&!file(c,n).exists()) want.add(n);
    total+=want.size()-k; if(!auto&&want.size()>0) any=true; bad=0; if(want.size()!=k||!auto) note(c); go(m); }
  static synchronized void go(Main m){ who=m; final Context c=m.getApplicationContext(); load(c); why=""; bad=0; while(workers<2&&workers<want.size()){ workers++; new Thread(new Runnable(){ public void run(){ work(c); }}).start(); } tell(true); }
  static synchronized void stop(Context c){ load(c); want.clear(); any=false; total=0; why=""; note(c); tell(true); }
  static synchronized String next(Context c){ if(want.isEmpty()){ if(any||total>0){ if(now.isEmpty()){ any=false; total=0; note(c); } } return null; }
    why=!online(c)?"net":!any&&!free(c)?"wifi":c.getFilesDir().getUsableSpace()<150L<<20?"space":bad>12?"net":""; if(why.length()>0) return null;
    for(String n:want) if(!now.contains(n)){ now.add(n); return n; } return null; }
  static void work(Context c){ try { for(String n;(n=next(c))!=null;){ boolean ok=false; try { fetch(c,n); ok=true; } catch(Exception e){}
      synchronized(Keep.class){ now.remove(n); if(ok){ want.remove(n); bad=0; } else { bad++; if(want.remove(n)) want.add(n); } } tell(false); if(!ok) try { Thread.sleep(1200); } catch(InterruptedException e){} } }
    finally { synchronized(Keep.class){ workers--; if(want.isEmpty()&&now.isEmpty()){ any=false; total=0; } note(c); } tell(true); } }
  /** One file, checked, and put in place only when it is whole. */
  static void fetch(Context c,String n) throws Exception { File f=file(c,n); if(f.exists()) return;
    if(voice(n)){ File old=new File(new File(c.getCacheDir(),"voice"),n); if(old.exists()&&old.renameTo(f)) return; }
    Exception x=null; for(String h:voice(n)?VOICES:FONTS) try { byte[] b=Updater.get(h+n,voice(n)?40000000:1000000); if(!(voice(n)?sound(b):type(b))) throw new IOException("kind"); put(c,b,f); return; } catch(Exception e){ x=e; } throw x; }
  static boolean sound(byte[] b){ return b.length>=2000&&((b[0]=='I'&&b[1]=='D'&&b[2]=='3')||(b[0]==(byte)0xFF&&(b[1]&0xE0)==0xE0)); }
  static boolean type(byte[] b){ return b.length>=9000&&b[0]=='w'&&b[1]=='O'&&b[2]=='F'; }
  static void put(Context c,byte[] b,File f) throws IOException { File t=File.createTempFile("get",".tmp",f.getParentFile()); try { FileOutputStream o=new FileOutputStream(t); try { o.write(b); } finally { o.close(); } if(!t.renameTo(f)) throw new IOException("keep"); } finally { t.delete(); } }
  static synchronized void drop(Context c){ load(c); for(Iterator<String> i=want.iterator();i.hasNext();) if(voice(i.next())) i.remove(); total=want.size(); if(total==0) any=false; note(c); wipe(new File(c.getFilesDir(),"voice")); wipe(new File(c.getCacheDir(),"voice")); tell(true); }
  static void wipe(File d){ File[] x=d.listFiles(); if(x!=null) for(File f:x) f.delete(); }
  static String list(Context c){ StringBuilder s=new StringBuilder(); String[] x=dir(c,".mp3").list(); if(x!=null) for(String n:x) if(voice(n)) s.append(n,0,6).append(','); return s.toString(); }
  static synchronized String state(Context c){ load(c); int f=0,v=0; long z=0; String[] a=dir(c,".woff2").list(); if(a!=null) for(String n:a) if(font(n)) f++; File[] q=dir(c,".mp3").listFiles(); if(q!=null) for(File x:q) if(voice(x.getName())){ v++; z+=x.length(); }
    return "{\"fonts\":"+f+",\"voices\":"+v+",\"bytes\":"+z+",\"left\":"+want.size()+",\"total\":"+Math.max(total,want.size())+",\"run\":"+(workers>0)+",\"why\":\""+why+"\"}"; }
  static void tell(boolean must){ Main m=who; long t=System.currentTimeMillis(); if(m==null||!must&&t-told<700) return; told=t; m.js("window.khatmKeep&&khatmKeep()"); }
}
