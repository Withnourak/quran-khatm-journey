package com.withnourak.khatm;
import android.content.*;
import android.media.AudioManager;
import android.os.*;
import android.speech.*;
import java.util.*;
/** Listens through the phone's own speech service and hands the heard text to the page. Nothing is recorded or kept. Main thread only. */
class Voice implements RecognitionListener {
  final Main a; final Handler h=new Handler(Looper.getMainLooper()); SpeechRecognizer r; boolean on,muted,off,own; String part="",past=""; int fails,lang;
  static final String[] LANGS={"ar-SA","ar-AE","ar"};
  Voice(Main m){ a=m; }
  void start(){ if(on) return;
    boolean was=off; off=!Keep.online(a); own=off&&device(a); if(off!=was) lang=0;
    if(!own&&!SpeechRecognizer.isRecognitionAvailable(a)){ a.voice("fail","none"); return; }
    h.removeCallbacksAndMessages(null); on=true; fails=0; a.w.setKeepScreenOn(true); mute(true); next(150); }
  void stop(){ if(!on) return; on=false; h.removeCallbacksAndMessages(null); drop(); if(a.w!=null) a.w.setKeepScreenOn(false); h.postDelayed(new Runnable(){ public void run(){ if(!on) mute(false); }},900); }
  void end(){ stop(); h.removeCallbacksAndMessages(null); mute(false); }
  /** Listening on the phone itself, without a connection: Android 12 and later, where the phone has it. */
  static boolean device(Context c){ try { return Build.VERSION.SDK_INT>=31&&(Boolean)SpeechRecognizer.class.getMethod("isOnDeviceRecognitionAvailable",Context.class).invoke(null,c); } catch(Exception e){ return false; } }
  static SpeechRecognizer local(Context c){ try { return (SpeechRecognizer)SpeechRecognizer.class.getMethod("createOnDeviceSpeechRecognizer",Context.class).invoke(null,c); } catch(Exception e){ return null; } }
  /** Asks Android for the Arabic pack where it can be asked; elsewhere opens the phone's voice settings. */
  static void pack(final Main m){ if(Build.VERSION.SDK_INT>=33&&device(m)){ final SpeechRecognizer s=local(m); if(s!=null) try { Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,LANGS[0]);
        SpeechRecognizer.class.getMethod("triggerModelDownload",Intent.class).invoke(s,i); m.js("window.khatmEars&&khatmEars('get')"); new Handler(Looper.getMainLooper()).postDelayed(new Runnable(){ public void run(){ try { s.destroy(); } catch(RuntimeException e){} }},8000); return; } catch(Exception e){ try { s.destroy(); } catch(RuntimeException x){} } }
    for(String k:new String[]{"android.settings.VOICE_INPUT_SETTINGS",android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS,android.provider.Settings.ACTION_SETTINGS}) try { m.startActivity(new Intent(k)); return; } catch(RuntimeException e){} }
  void drop(){ if(r!=null){ try { r.cancel(); r.destroy(); } catch(RuntimeException e){} r=null; } }
  void next(long wait){ h.postDelayed(new Runnable(){ public void run(){ if(on) listen(); }},wait); }
  void listen(){ part=past=""; if(r==null){ r=own?local(a):null; if(r==null) r=SpeechRecognizer.createSpeechRecognizer(a); r.setRecognitionListener(this); }
    Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,LANGS[lang]); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,LANGS[lang]); i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true); i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1); i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE,a.getPackageName());
    i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,6000L); i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,6000L); i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,60000L);
    // Android 13 and later can keep one session open across the pauses between ayahs, so nothing stops, starts again or beeps there
    if(Build.VERSION.SDK_INT>=33) i.putExtra("android.speech.extra.SEGMENTED_SESSION",RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS);
    if(off) i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
    try { r.startListening(i); } catch(RuntimeException e){ quit("mic"); } }
  /** The speech service beeps whenever it starts or stops, and it starts again after every pause. The sounds are off from before the first
      start until just after the last stop. Which stream carries the beep differs between phones, so each one is tried on its own. */
  static final int[] BEEPS={AudioManager.STREAM_MUSIC,AudioManager.STREAM_SYSTEM,AudioManager.STREAM_NOTIFICATION,10}; // 10: accessibility
  void mute(boolean m){ if(m==muted) return; muted=m; quiet(a,m); }
  static void quiet(Context c,boolean m){ AudioManager k=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE); SharedPreferences p=Store.p(c); int had=p.getInt("hush",0),now=0;
    for(int i=0;i<BEEPS.length;i++) try { int s=BEEPS[i]; if(m){ if(k.isStreamMute(s)) continue; p.edit().putInt("hush",now|1<<i).commit(); k.adjustStreamVolume(s,AudioManager.ADJUST_MUTE,0); now|=1<<i; } else if((had&1<<i)!=0) k.adjustStreamVolume(s,AudioManager.ADJUST_UNMUTE,0); } catch(RuntimeException e){}
    // some phones do not honour the mute above: take the media volume down by hand, and put it back afterwards
    try { int s=AudioManager.STREAM_MUSIC,v=k.getStreamVolume(s); if(m){ if(!k.isStreamMute(s)&&v>0){ p.edit().putInt("vol",v).commit(); k.setStreamVolume(s,0,0); } } else { int old=p.getInt("vol",0); if(old>0&&v==0) k.setStreamVolume(s,old,0); p.edit().remove("vol").commit(); } } catch(RuntimeException e){}
    p.edit().putInt("hush",m?now:0).commit(); }
  /** If the app was closed in the middle of a session, give the phone its sound back. */
  static void heal(Context c){ if(Store.p(c).getInt("hush",0)!=0||Store.p(c).getInt("vol",0)!=0) quiet(c,false); }
  void quit(String why){ stop(); a.voice("fail",why); }
  static String text(Bundle b){ if(b==null) return ""; ArrayList<String> x=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return x==null||x.isEmpty()||x.get(0)==null?"":x.get(0).trim(); }
  void end(String t){ if(t.length()==0) t=part; part=""; if(t.length()>0){ fails=0; a.voice("final",t); } }
  public void onReadyForSpeech(Bundle b){ if(!on) return; a.voice("ready",""); }
  public void onPartialResults(Bundle b){ if(!on) return; String t=rest(text(b)); if(t.length()>0&&!t.equals(part)){ part=t; fails=0; a.voice("partial",t); } }
  /** Inside one long session some services repeat what was already handed over: only the new words go on. */
  String rest(String t){ return past.length()>0&&t.startsWith(past)?t.substring(past.length()).trim():t; }
  public void onSegmentResults(Bundle b){ if(!on) return; String t=text(b),n=rest(t); if(n.length()==0&&part.length()==0) return; boolean whole=past.length()>0&&t.startsWith(past); end(n); past=whole?t:(past+" "+t).trim(); }
  public void onEndOfSegmentedSession(){ if(!on) return; end(""); next(60); }
  public void onResults(Bundle b){ if(!on) return; end(rest(text(b))); next(60); }
  public void onError(int e){ if(!on) return; end("");
    if(e==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS){ quit("mic"); return; }
    if((e==12||e==13)&&lang<LANGS.length-1){ lang++; drop(); next(100); return; }
    if(e==12||e==13){ lang=0; if(off&&own){ own=false; drop(); next(100); return; } quit(off?"pack":"lang"); return; }
    if(off&&(e==SpeechRecognizer.ERROR_NETWORK||e==SpeechRecognizer.ERROR_NETWORK_TIMEOUT||e==SpeechRecognizer.ERROR_SERVER||e==11)){ if(own){ own=false; drop(); next(200); return; } quit("pack"); return; }
    boolean quiet=e==SpeechRecognizer.ERROR_NO_MATCH||e==SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
    if(++fails>(quiet?20:4)){ quit(e==SpeechRecognizer.ERROR_NETWORK||e==SpeechRecognizer.ERROR_NETWORK_TIMEOUT||e==SpeechRecognizer.ERROR_SERVER?"net":""); return; }
    if(!quiet) drop(); next(quiet?100:500); }
  public void onBeginningOfSpeech(){} public void onRmsChanged(float v){} public void onBufferReceived(byte[] b){} public void onEndOfSpeech(){} public void onEvent(int t,Bundle b){}
}
