package com.withnourak.khatm;
import android.app.Activity;
import android.os.Build;
import android.view.*;
import java.lang.reflect.*;
/** What current Android versions ask of an app: room for the phone's bars and camera, and the new back gesture. Newer classes than the compile SDK are reached by name. */
final class Edges {
  static void room(View box){ box.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener(){ public WindowInsets onApplyWindowInsets(View v,WindowInsets i){
      int l=i.getSystemWindowInsetLeft(),t=i.getSystemWindowInsetTop(),r=i.getSystemWindowInsetRight(),b=i.getSystemWindowInsetBottom();
      if(Build.VERSION.SDK_INT>=30) try { Class<?> k=Class.forName("android.view.WindowInsets$Type"); int m=0; for(String n:new String[]{"systemBars","displayCutout","ime"}) m|=(Integer)k.getMethod(n).invoke(null);
        Object x=WindowInsets.class.getMethod("getInsets",int.class).invoke(i,m); Class<?> c=x.getClass(); l=c.getField("left").getInt(x); t=c.getField("top").getInt(x); r=c.getField("right").getInt(x); b=c.getField("bottom").getInt(x);
      } catch(Exception e){}
      v.setPadding(l,t,r,b); return i.consumeSystemWindowInsets(); }}); }
  static void back(final Activity a,final Runnable go){ if(Build.VERSION.SDK_INT<33) return;
    try { Class<?> k=Class.forName("android.window.OnBackInvokedCallback"),d=Class.forName("android.window.OnBackInvokedDispatcher");
      Object p=Proxy.newProxyInstance(k.getClassLoader(),new Class<?>[]{k},new InvocationHandler(){ public Object invoke(Object me,Method m,Object[] x){ String n=m.getName();
        if("onBackInvoked".equals(n)) go.run(); else if("hashCode".equals(n)) return System.identityHashCode(me); else if("equals".equals(n)) return me==x[0]; else if("toString".equals(n)) return "back"; return null; }});
      d.getMethod("registerOnBackInvokedCallback",int.class,k).invoke(Activity.class.getMethod("getOnBackInvokedDispatcher").invoke(a),0,p);
    } catch(Exception e){} }
}
