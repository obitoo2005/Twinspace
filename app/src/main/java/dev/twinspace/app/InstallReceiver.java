package dev.twinspace.app;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.widget.Toast;
import java.io.*;

public final class InstallReceiver extends BroadcastReceiver {
    static void install(Context context, File dir, String pkg) throws Exception {
        installFiles(context,dir.listFiles(),pkg);
    }
    static void installFiles(Context context, File[] files, String pkg) throws Exception {
        PackageInstaller installer=context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(pkg);
        params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
        int id=installer.createSession(params);
        try(PackageInstaller.Session session=installer.openSession(id)) {
            byte[] buffer=new byte[131072];
            for(File file:files) {
                if(!file.getName().endsWith(".apk")) continue;
                try(InputStream in=new FileInputStream(file);
                    OutputStream out=session.openWrite(file.getName(),0,file.length())) {
                    int n;
                    while((n=in.read(buffer))!=-1) out.write(buffer,0,n);
                    session.fsync(out);
                }
            }
            Intent result=new Intent(context,InstallReceiver.class).setAction("dev.twinspace.INSTALL");
            PendingIntent callback=PendingIntent.getBroadcast(context,id,result,PendingIntent.FLAG_MUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            session.commit(callback.getIntentSender());
        } catch(Exception e) {
            installer.abandonSession(id);
            throw e;
        }
    }

    @Override public void onReceive(Context context,Intent intent) {
        int status=intent.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm=intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if(confirm!=null) {
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
        }
        String message=switch(status) {
            case PackageInstaller.STATUS_SUCCESS -> "Copy installed";
            case PackageInstaller.STATUS_FAILURE_ABORTED -> "Installation canceled";
            case PackageInstaller.STATUS_FAILURE_STORAGE -> "Free up space and try again";
            case PackageInstaller.STATUS_FAILURE_CONFLICT -> "Package conflict. Try another copy number.";
            default -> "Install failed: "+intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        };
        Toast.makeText(context,message,Toast.LENGTH_LONG).show();
        MainActivity.report(message);
    }
}
