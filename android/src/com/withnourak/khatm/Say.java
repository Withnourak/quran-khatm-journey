package com.withnourak.khatm;
import android.speech.tts.*;
import java.util.*;
/** Reads the tafsir aloud with the phone's own Arabic voice. Nothing leaves the phone. Main thread only, apart from the progress calls. */
class Say extends UtteranceProgressListener implements TextToSpeech.OnInitListener {
  final Main a; TextToSpeech t; boolean ready; String wait; volatile int turn,last;
  Say(Main m){ a=m; }
  void say(String x){ turn++; wait=x; if(t==null){ ready=false; t=new TextToSpeech(a,this); } else if(ready) go(); }
  @Override public void onInit(final int s){ a.runOnUiThread(new Runnable(){ public void run(){ if(t==null) return;
    if(s!=TextToSpeech.SUCCESS){ end(); tell("none"); return; }
    ready=true; t.setOnUtteranceProgressListener(Say.this); go(); }}); }
  void go(){ String x=wait; wait=null; if(x==null||t==null) return;
    int k=t.setLanguage(new Locale("ar")); if(k<0) k=t.setLanguage(new Locale("ar","SA"));
    if(k<0){ end(); tell("none"); return; }
    if(!Keep.online(a)&&!local()){ tell("none"); return; }
    t.setSpeechRate(.95f); String[] p=x.split("\n"); last=p.length-1;
    for(int i=0;i<p.length;i++) if(t.speak(p[i],i==0?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,null,turn+":"+i)!=TextToSpeech.SUCCESS){ hush(); tell("fail"); return; } }
  /** Without a connection only a voice that is on the phone can speak. */
  boolean local(){ try { android.speech.tts.Voice v=t.getVoice(); if(here(v)) return true; Set<android.speech.tts.Voice> all=t.getVoices(); if(all!=null) for(android.speech.tts.Voice x:all) if(here(x)&&t.setVoice(x)==TextToSpeech.SUCCESS) return true; return v==null&&all==null; } catch(RuntimeException e){ return true; } }
  static boolean here(android.speech.tts.Voice v){ return v!=null&&"ar".equals(new Locale(v.getLocale().getLanguage()).getLanguage())&&!v.isNetworkConnectionRequired()&&(v.getFeatures()==null||!v.getFeatures().contains("notInstalled")); }
  void hush(){ turn++; wait=null; if(t!=null) t.stop(); }
  /** Lets the engine go, so a voice installed later is found the next time. */
  void end(){ turn++; wait=null; if(t!=null){ t.stop(); t.shutdown(); t=null; } ready=false; }
  void tell(String k){ a.js("window.khatmSay&&khatmSay('"+k+"')"); }
  @Override public void onStart(String id){}
  @Override public void onDone(String id){ if((turn+":"+last).equals(id)) tell("done"); }
  @SuppressWarnings("deprecation") @Override public void onError(String id){ if(id!=null&&id.startsWith(turn+":")){ turn++; tell("fail"); } }
}
