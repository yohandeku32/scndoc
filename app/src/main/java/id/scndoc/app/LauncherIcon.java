package id.scndoc.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import java.util.Arrays;

final class LauncherIcon {
    private LauncherIcon() {}

    static void sync(Context context, boolean dark) {
        PackageManager pm=context.getPackageManager();
        String prefix=context.getPackageName()+".Launcher";
        ComponentName light=new ComponentName(context,prefix+"Light");
        ComponentName night=new ComponentName(context,prefix+"Dark");
        ComponentName next=dark?night:light, previous=dark?light:night;
        try {
            if(enabled(pm,next,!dark)&&!enabled(pm,previous,dark))return;
            if(Build.VERSION.SDK_INT>=33){
                Api33.switchBoth(pm,next,previous);
            }else{
                // Always leave a launchable entry, even if the second call fails.
                pm.setComponentEnabledSetting(next,PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
                pm.setComponentEnabledSetting(previous,PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
            }
        }catch(IllegalArgumentException|SecurityException error){
            Log.w("SCNDOC","Launcher icon could not be changed",error);
        }
    }

    private static boolean enabled(PackageManager pm,ComponentName component,boolean initial){
        int state=pm.getComponentEnabledSetting(component);
        return state==PackageManager.COMPONENT_ENABLED_STATE_DEFAULT?initial:
            state==PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    @android.annotation.TargetApi(33)
    private static class Api33 {
        static void switchBoth(PackageManager pm,ComponentName next,ComponentName previous){
            pm.setComponentEnabledSettings(Arrays.asList(
                new PackageManager.ComponentEnabledSetting(next,PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP),
                new PackageManager.ComponentEnabledSetting(previous,PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP)));
        }
    }
}
