package dev.twinspace.app;

import android.app.admin.*;
import android.content.*;
import android.os.UserManager;

public final class ProfileAdmin extends DeviceAdminReceiver {
    static ComponentName component(Context c) {
        return new ComponentName(c,ProfileAdmin.class);
    }

    static boolean ownsWork(Context c) {
        return c.getSystemService(UserManager.class).isManagedProfile()
                && c.getSystemService(DevicePolicyManager.class).isProfileOwnerApp(c.getPackageName());
    }

    static boolean initialize(Context c) {
        if(!ownsWork(c)) return false;
        DevicePolicyManager manager=c.getSystemService(DevicePolicyManager.class);
        ComponentName admin=component(c);
        manager.setProfileName(admin,"Twinspace");
        // The system image determines which optional apps are present.
        for(String pkg:new String[]{"com.google.android.gms","com.google.android.gsf",
                "com.android.vending","com.android.chrome","org.mozilla.firefox"}) {
            try { manager.enableSystemApp(admin,pkg); }
            catch(IllegalArgumentException | SecurityException ignored) { /* absent or not a system package */ }
        }
        enableCopies(c);
        manager.setProfileEnabled(admin);
        return true;
    }

    static void enableCopies(Context c) {
        if(!ownsWork(c)) return;
        android.content.pm.PackageManager pm=c.getPackageManager();
        ComponentName activity=new ComponentName(c,WorkCopyActivity.class);
        if(pm.getComponentEnabledSetting(activity)==android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return;
        IntentFilter filter=new IntentFilter(WorkCopyActivity.ACTION);
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        c.getSystemService(DevicePolicyManager.class).addCrossProfileIntentFilter(component(c),
                filter,DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT);
        pm.setComponentEnabledSetting(activity,android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                android.content.pm.PackageManager.DONT_KILL_APP);
    }

    @Override public void onProfileProvisioningComplete(Context context,Intent intent) {
        initialize(context);
    }
}
