package com.withnourak.khatm;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import org.json.JSONObject;
public class Widget extends AppWidgetProvider {
  @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){ for(int id:ids) m.updateAppWidget(id,view(c)); }
  static void refresh(Context c){ AppWidgetManager m=AppWidgetManager.getInstance(c); if(m==null) return; for(int id:m.getAppWidgetIds(new ComponentName(c,Widget.class))) m.updateAppWidget(id,view(c)); }
  static RemoteViews view(Context c){
    JSONObject s=Store.state(c); RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
    int d=Store.daysTo(s.optString("end",""));
    v.setTextViewText(R.id.left,s.optString("left","604")); v.setTextViewText(R.id.days,d<0?"–":String.valueOf(d));
    v.setProgressBar(R.id.bar,100,s.optInt("pct",0),false);
    v.setTextViewText(R.id.next,s.optString("next","افتح التطبيق لتبدأ"));
    v.setOnClickPendingIntent(R.id.root,PendingIntent.getActivity(c,2,new Intent(c,Main.class),PendingIntent.FLAG_UPDATE_CURRENT|Remind.IMMUTABLE));
    return v;
  }
}
