package com.withnourak.khatm;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.*;
/** Everything the app keeps on the phone. */
final class Store {
  static SharedPreferences p(Context c){ return c.getSharedPreferences("khatm", Context.MODE_PRIVATE); }
  static JSONObject state(Context c){ try { return new JSONObject(p(c).getString("state","{}")); } catch(Exception e){ return new JSONObject(); } }
  static String day(long t){ return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(t)); }
  /** Whole days from today to an ISO date, or -1. */
  static int daysTo(String iso){ try {
      SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd", Locale.US); f.setTimeZone(TimeZone.getTimeZone("UTC"));
      return (int)((f.parse(iso).getTime()-f.parse(day(System.currentTimeMillis())).getTime())/86400000L);
    } catch(Exception e){ return -1; } }
}
