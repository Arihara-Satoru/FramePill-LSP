package dev.framepill.lsp;

import android.app.Activity;
import android.os.*;
import android.view.*;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class Entry implements IXposedHookLoadPackage {
    private Replay current;
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p){
        android.util.Log.i("FramePill","loaded "+p.packageName+" first="+p.isFirstApplication);
        if(p.appInfo==null || p.appInfo.uid%100000<10000
            || p.packageName.equals("com.android.systemui") || p.packageName.startsWith("dev.framepill."))return;
        XposedHelpers.findAndHookMethod(Activity.class,"onResume",new XC_MethodHook(){
            protected void afterHookedMethod(MethodHookParam param){
                Activity a=(Activity)param.thisObject;
                if(!a.getPackageName().equals(p.packageName))return;
                android.util.Log.i("FramePill","resumed "+a.getClass().getName());
                if(current!=null)current.close();
                current=new Replay(a);
                current.ui.postDelayed(current::tick,350);
            }
        });
        XposedHelpers.findAndHookMethod(Activity.class,"onPause",new XC_MethodHook(){
            protected void beforeHookedMethod(MethodHookParam param){
                if(current!=null && current.a==param.thisObject){current.close();current=null;}
            }
        });
    }
}
