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
    on=true; fails=0; a.w.setKeepScreenOn(true); next(0); }
  void stop(){ if(!on) return; on=false; h.removeCallbacksAndMessages(null); drop(); mute(false); if(a.w!=null) a.w.setKeepScreenOn(false); }
  void drop(){ if(r!=null){ try { r.cancel(); r.destroy(); } catch(RuntimeException e){} r=null; } }
  void next(long wait){ h.postDelayed(new Runnable(){ public void run(){ if(on) listen(); }},wait); }
  void listen(){ part=""; if(r==null){ r=SpeechRecognizer.createSpeechRecognizer(a); r.setRecognitionListener(this); }
    Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,LANGS[lang]); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,LANGS[lang]); i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true); i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1); i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE,a.getPackageName());
    i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,6000L); i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,6000L); i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,60000L);
    try { r.startListening(i); } catch(RuntimeException e){ quit("mic"); } }
  /** The service beeps each time it starts again; only the first beep is useful. */
  void mute(boolean m){ if(m==muted) return; muted=m; try { ((AudioManager)a.getSystemService(Context.AUDIO_SERVICE)).adjustStreamVolume(AudioManager.STREAM_MUSIC,m?AudioManager.ADJUST_MUTE:AudioManager.ADJUST_UNMUTE,0); } catch(RuntimeException e){} }
  void quit(String why){ stop(); a.voice("fail",why); }
  static String text(Bundle b){ if(b==null) return ""; ArrayList<String> x=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return x==null||x.isEmpty()||x.get(0)==null?"":x.get(0).trim(); }
  void end(String t){ if(t.length()==0) t=part; part=""; if(t.length()>0){ fails=0; a.voice("final",t); } }
  public void onReadyForSpeech(Bundle b){ if(!on) return; a.voice("ready",""); h.postDelayed(new Runnable(){ public void run(){ if(on) mute(true); }},700); }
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
