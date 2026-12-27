package com.withnourak.khatm;
import android.content.*;
/** Alarms are lost on restart: set them again. */
public class Boot extends BroadcastReceiver {
  @Override public void onReceive(Context c,Intent i){ Remind.plan(c); Widget.refresh(c); }
}
