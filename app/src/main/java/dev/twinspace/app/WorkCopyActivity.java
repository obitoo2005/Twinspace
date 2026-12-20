package dev.twinspace.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;
import java.io.*;
import java.util.*;

/** Only enabled in our managed profile. No application data or credentials cross profiles. */
public final class WorkCopyActivity extends Activity {
    static final String ACTION="dev.twinspace.app.COPY_TO_WORK";

    static void send(Activity host,ApplicationInfo source) {
        // Resolve only through Android's cross-profile forwarder. No file URI grants.
        Intent request=new Intent(ACTION).addCategory(Intent.CATEGORY_DEFAULT);
        ComponentName route=request.resolveActivity(host.getPackageManager());
        if(route==null || !"android".equals(route.getPackageName())) {
            new AlertDialog.Builder(host).setTitle("Work profile unavailable")
                    .setMessage("Set up Work profile in Twinspace first. If it’s already set up, turn on work apps and open the briefcase-marked Twinspace, then try again.")
                    .setPositiveButton("Work profile",(d,w)->new WorkProfile(host).open())
                    .setNegativeButton("Cancel",null).show();
            return;
        }
        ArrayList<String> paths=new ArrayList<>();
        paths.add(source.sourceDir);
        if(source.splitSourceDirs!=null) Collections.addAll(paths,source.splitSourceDirs);
        request.putExtra("pkg",source.packageName).putStringArrayListExtra("files",paths);
        try { host.startActivity(request); }
        catch(ActivityNotFoundException | SecurityException e) { MainActivity.report("Unable to open Work. Check your work profile or install through work Google Play."); }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if(!ProfileAdmin.ownsWork(this) || !ACTION.equals(getIntent().getAction())) {finish();return;}
        String pkg=getIntent().getStringExtra("pkg");
        ArrayList<String> paths=getIntent().getStringArrayListExtra("files");
        try {
            File[] files=validate(pkg,paths);
            new AlertDialog.Builder(this).setTitle("Copy to Work?")
                    .setMessage(pkg+"\n\nInstall the original signed app in Work with separate data. No accounts or personal files will be copied. Google Play installation may be required for sign-in.")
                    .setNegativeButton("Cancel",(d,w)->finish()).setOnCancelListener(d->finish())
                    .setPositiveButton("Copy to Work",(d,w)->install(pkg,files)).show();
        } catch(Exception e) {
            problem("Android couldn’t access the original APKs. Use Work apps → Open work Google Play instead.");
        }
    }

    private File[] validate(String pkg,List<String> paths) throws IOException {
        if(pkg==null || pkg.equals(getPackageName()) || paths==null || paths.isEmpty() || paths.size()>512)
            throw new IOException();
        File[] files=new File[paths.size()];
        Set<String> names=new HashSet<>();
        for(int i=0;i<files.length;i++) {
            File file=new File(paths.get(i)).getCanonicalFile();
            String name=file.getName();
            if(!file.getPath().startsWith("/data/app/") || !file.isFile() || !file.canRead()
                    || !names.add(name) || !name.endsWith(".apk")) throw new IOException();
            if(i==0) {
                if(!name.equals("base.apk")) throw new IOException();
                PackageInfo archive=getPackageManager().getPackageArchiveInfo(file.getPath(),0);
                if(archive==null || !pkg.equals(archive.packageName)) throw new IOException();
            } else if(!file.getParent().equals(files[0].getParent())) throw new IOException();
            files[i]=file;
        }
        return files;
    }

    private void install(String pkg,File[] files) {
        TextView status=new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setText("Preparing original APKs for Work…");
        setContentView(status);
        new Thread(()->{
            try {
                InstallReceiver.installFiles(this,files,pkg);
                runOnUiThread(this::finish);
            } catch(Exception e) {
                runOnUiThread(()->problem("Couldn’t install in Work. Check available space or use work Google Play."));
            }
        },"WorkCopy").start();
    }

    private void problem(String message) {
        if(isFinishing() || isDestroyed()) return;
        new AlertDialog.Builder(this).setTitle("Copy unavailable").setMessage(message)
                .setPositiveButton("Work apps",(d,w)->{
                    startActivity(new Intent(this,MainActivity.class)); finish();
                }).setOnCancelListener(d->finish()).setNegativeButton("Close",(d,w)->finish()).show();
    }
}
