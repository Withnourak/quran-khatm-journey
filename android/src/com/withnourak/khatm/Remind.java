package com.withnourak.khatm;
import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.util.Calendar;
/** Two daily reminders: 0 memorise, 1 review. */
public class Remind extends BroadcastReceiver {
  static final String[] DEF={"06:15","21:00"};
  static final int IMMUTABLE=0x04000000;
  static boolean on(Context c,int i){ return Store.p(c).getBoolean("r"+i,false); }
  static String time(Context c,int i){ return Store.p(c).getString("t"+i,DEF[i]); }
  static PendingIntent pi(Context c,int i){ return PendingIntent.getBroadcast(c,10+i,new Intent(c,Remind.class).putExtra("i",i),PendingIntent.FLAG_UPDATE_CURRENT|IMMUTABLE); }
  static void plan(Context c){ for(int i=0;i<2;i++) plan(c,i); }
  static void plan(Context c,int i){
    AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
    am.cancel(pi(c,i)); if(!on(c,i)) return;
    int h,m; try { String[] s=time(c,i).split(":"); h=Integer.parseInt(s[0]); m=Integer.parseInt(s[1]); } catch(Exception e){ return; }
    Calendar k=Calendar.getInstance(); k.set(Calendar.HOUR_OF_DAY,h); k.set(Calendar.MINUTE,m); k.set(Calendar.SECOND,0); k.set(Calendar.MILLISECOND,0);
    if(k.getTimeInMillis()<=System.currentTimeMillis()+1000) k.add(Calendar.DATE,1);
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,k.getTimeInMillis(),pi(c,i));
  }
  @Override public void onReceive(Context c,Intent in){
    int i=in.getIntExtra("i",0); if(i<0||i>1||!on(c,i)) return;
    plan(c,i);
    JSONObject s=Store.state(c); String today=Store.day(System.currentTimeMillis());
    JSONArray off=s.optJSONArray("off"); if(off!=null) for(int k=0;k<off.length();k++) if(today.equals(off.optString(k))) return;
    String day=s.optString("day","");
    if(i==0 && (day.isEmpty() || day.compareTo(today)>0)) return; // done for today, or not started
    if(i==1 && s.optInt("pct",0)==0 && "604".equals(s.optString("left","604"))) return; // nothing to review yet
    String title=i==0?s.optString("next","صفحة اليوم"):"حان وقت المراجعة";
    String text=i==0?s.optString("ayat","")+". بقي لك "+s.optString("left","")+" صفحة على الختم.":"راجع الصفحات المقترحة لليوم حتى لا تنساها.";
    show(c,i,title,text);
  }
  static void show(Context c,int i,String title,String text){
    NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    Notification.Builder b=null;
    if(Build.VERSION.SDK_INT>=26) try { // channel classes are newer than the compile SDK
      Class<?> ch=Class.forName("android.app.NotificationChannel");
      Object o=ch.getConstructor(String.class,CharSequence.class,int.class).newInstance("daily","التذكير اليومي",3);
      NotificationManager.class.getMethod("createNotificationChannel",ch).invoke(nm,o);
      b=Notification.Builder.class.getConstructor(Context.class,String.class).newInstance(c,"daily");
    } catch(Exception e){ return; }
    if(b==null) b=new Notification.Builder(c);
    PendingIntent open=PendingIntent.getActivity(c,1,new Intent(c,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_UPDATE_CURRENT|IMMUTABLE);
    nm.notify(20+i,b.setSmallIcon(R.drawable.note).setColor(0xFFC4522B).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build());
  }
}
