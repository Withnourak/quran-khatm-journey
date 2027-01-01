package com.withnourak.khatm;
import android.content.*;
import android.media.AudioManager;
import android.os.*;
import android.speech.*;
import java.util.*;
/** Listens through the phone's own speech service and hands the heard text to the page. Nothing is recorded or kept. Main thread only. */
class Voice implements RecognitionListener {
  final Main a; final Handler h=new Handler(Looper.getMainLooper()); SpeechRecognizer r; boolean on,muted; String part=""; int fails,lang;
  static final String[] LANGS={"ar-SA","ar-AE","ar"};
  Voice(Main m){ a=m; }
  void start(){ if(on) return;
    if(!SpeechRecognizer.isRecognitionAvailable(a)){ a.voice("fail","none"); return; }
    h.removeCallbacksAndMessages(null); on=true; fails=0; a.w.setKeepScreenOn(true); mute(true); next(150); }
  void stop(){ if(!on) return; on=false; h.removeCallbacksAndMessages(null); drop(); if(a.w!=null) a.w.setKeepScreenOn(false); h.postDelayed(new Runnable(){ public void run(){ if(!on) mute(false); }},900); }
  void end(){ stop(); h.removeCallbacksAndMessages(null); mute(false); }
  void drop(){ if(r!=null){ try { r.cancel(); r.destroy(); } catch(RuntimeException e){} r=null; } }
  void next(long wait){ h.postDelayed(new Runnable(){ public void run(){ if(on) listen(); }},wait); }
  void listen(){ part=""; if(r==null){ r=SpeechRecognizer.createSpeechRecognizer(a); r.setRecognitionListener(this); }
    Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,LANGS[lang]); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,LANGS[lang]); i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true); i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1); i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE,a.getPackageName());
    i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,6000L); i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,6000L); i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,60000L);
    try { r.startListening(i); } catch(RuntimeException e){ quit("mic"); } }
  /** The speech service beeps whenever it starts or stops, and it starts again after every pause. The sounds are off from before the first
      start until just after the last stop. Which stream carries the beep differs between phones, so each one is tried on its own. */
  static final int[] BEEPS={AudioManager.STREAM_MUSIC,AudioManager.STREAM_SYSTEM,AudioManager.STREAM_NOTIFICATION};
  void mute(boolean m){ if(m==muted) return; muted=m; quiet(a,m); }
  static void quiet(Context c,boolean m){ AudioManager k=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE); SharedPreferences p=Store.p(c); int had=p.getInt("hush",0),now=0;
    for(int i=0;i<BEEPS.length;i++) try { if(m){ if(k.isStreamMute(BEEPS[i])) continue; p.edit().putInt("hush",now|1<<i).commit(); k.adjustStreamVolume(BEEPS[i],AudioManager.ADJUST_MUTE,0); now|=1<<i; } else if((had&1<<i)!=0) k.adjustStreamVolume(BEEPS[i],AudioManager.ADJUST_UNMUTE,0); } catch(RuntimeException e){}
    p.edit().putInt("hush",m?now:0).commit(); }
  /** If the app was closed in the middle of a session, give the phone its sound back. */
  static void heal(Context c){ if(Store.p(c).getInt("hush",0)!=0) quiet(c,false); }
  void quit(String why){ stop(); a.voice("fail",why); }
  static String text(Bundle b){ if(b==null) return ""; ArrayList<String> x=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return x==null||x.isEmpty()||x.get(0)==null?"":x.get(0).trim(); }
  void end(String t){ if(t.length()==0) t=part; part=""; if(t.length()>0){ fails=0; a.voice("final",t); } }
  public void onReadyForSpeech(Bundle b){ if(!on) return; a.voice("ready",""); }
  public void onPartialResults(Bundle b){ if(!on) return; String t=text(b); if(t.length()>0&&!t.equals(part)){ part=t; fails=0; a.voice("partial",t); } }
  public void onResults(Bundle b){ if(!on) return; end(text(b)); next(60); }
  public void onError(int e){ if(!on) return; end("");
    if(e==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS){ quit("mic"); return; }
    if((e==12||e==13)&&lang<LANGS.length-1){ lang++; drop(); next(100); return; }
    if(e==12||e==13){ lang=0; quit("lang"); return; }
    boolean quiet=e==SpeechRecognizer.ERROR_NO_MATCH||e==SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
    if(++fails>(quiet?20:4)){ quit(e==SpeechRecognizer.ERROR_NETWORK||e==SpeechRecognizer.ERROR_NETWORK_TIMEOUT||e==SpeechRecognizer.ERROR_SERVER?"net":""); return; }
    if(!quiet) drop(); next(quiet?100:500); }
  public void onBeginningOfSpeech(){} public void onRmsChanged(float v){} public void onBufferReceived(byte[] b){} public void onEndOfSpeech(){} public void onEvent(int t,Bundle b){}
}
