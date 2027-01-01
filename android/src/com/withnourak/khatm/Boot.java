package com.withnourak.khatm;
import android.content.*;
/** Alarms are lost on restart: set them again. */
public class Boot extends BroadcastReceiver {
  @Override public void onReceive(Context c,Intent i){ Remind.plan(c); Widget.refresh(c);
    if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())&&Store.p(c).getBoolean("self",false)){ Store.p(c).edit().remove("self").commit(); Remind.show(c,5,"اكتمل التحديث","المس لفتح رحلة الختم."); } }
}
