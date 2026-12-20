package dev.twinspace.app;

import android.app.*;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.content.pm.CrossProfileApps;
import android.net.Uri;
import android.os.*;

final class WorkProfile {
    private static final int SETUP=402;
    private static final String CHAT="com.openai.chatgpt";
    private static final String STORE="com.android.vending";
    private final Activity host;
    private final DevicePolicyManager policy;
    private final CrossProfileApps profiles;

    WorkProfile(Activity activity) {
        host=activity;
        policy=host.getSystemService(DevicePolicyManager.class);
        profiles=host.getSystemService(CrossProfileApps.class);
    }

    private void note(String message) {
        new AlertDialog.Builder(host).setTitle("Work profile").setMessage(message)
                .setPositiveButton("OK",null).show();
    }

    void open() {
        if(ProfileAdmin.ownsWork(host)) {
            workMenu();
            return;
        }
        if(host.getSystemService(UserManager.class).isManagedProfile()) {
            note("This profile is managed by another administrator. Open Twinspace in your personal profile.");
            return;
        }
        for(UserHandle user:profiles.getTargetUserProfiles()) {
            try {
                profiles.startMainActivity(new ComponentName(host,MainActivity.class),user);
            } catch(SecurityException | ActivityNotFoundException | IllegalStateException e) {
                note("Turn on work apps and open the briefcase-marked Twinspace in your Work tab.");
            }
            return;
        }
        if(!policy.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)) {
            note("Android can’t create a work profile here. Check whether a Work tab already exists or work apps are paused. Your phone or administrator may restrict setup. No profile was changed.");
            return;
        }
        new AlertDialog.Builder(host).setTitle("Create a work profile?")
                .setMessage("Android will make Twinspace the administrator of a separate work profile. Install official apps there with separate accounts and storage. Your personal apps stay in place.\n\nFor ChatGPT, sign in to Google Play inside Work and install ChatGPT by OpenAI. Google Play availability and sign-in depend on your device.\n\nRemoving the work profile in Android Settings deletes its apps and data.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Set up",(d,w)->{
                    Intent setup=new Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
                            .putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                                    ProfileAdmin.component(host));
                    try { host.startActivityForResult(setup,SETUP); }
                    catch(ActivityNotFoundException | SecurityException e) {
                        note("Android work profile setup is unavailable on this device.");
                    }
                }).show();
    }

    void result(int request,int code) {
        if(request!=SETUP) return;
        note(code==Activity.RESULT_OK
                ?"Finish Android setup, then tap Work profile again or open Twinspace with the briefcase badge. Choose ChatGPT to install the official app from work Google Play."
                :"Android didn’t complete setup. If a Work tab appeared, turn it on and open the briefcase-marked Twinspace.");
    }

    void workMenu() {
        boolean installed=host.getPackageManager().getLaunchIntentForPackage(CHAT)!=null;
        String[] items={installed?"Open work ChatGPT":"Install ChatGPT from Google Play",
                "Open work Google Play","Install Chrome for sign-in"};
        new AlertDialog.Builder(host).setTitle("Work apps")
                .setItems(items,(d,index)->{
                    if(index==0 && installed) launch(CHAT);
                    else if(index==1) launch(STORE);
                    else store(index==0?CHAT:"com.android.chrome");
                }).setNegativeButton("Close",null).show();
    }

    void launch(String pkg) {
        Intent intent=host.getPackageManager().getLaunchIntentForPackage(pkg);
        if(intent!=null) {
            try { host.startActivity(intent); return; }
            catch(ActivityNotFoundException | SecurityException ignored) { }
        }
        note(pkg.equals(STORE)?"Google Play is unavailable in this work profile. Check that your phone includes Google Play and work apps are enabled.":"This work app is unavailable.");
    }

    private void store(String pkg) {
        try {
            host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+pkg)).setPackage(STORE));
        } catch(ActivityNotFoundException | SecurityException e) { launch(STORE); }
    }
}
