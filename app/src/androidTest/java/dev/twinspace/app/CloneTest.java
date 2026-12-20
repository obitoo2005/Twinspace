package dev.twinspace.app;

import android.content.Context;
import android.content.pm.*;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.File;
import static org.junit.Assert.*;

public class CloneTest {
    @Test public void independentCopies() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        PackageManager pm=context.getPackageManager();
        Signature first=null;
        for(int n:new int[]{1,2,1}) {
            File dir=new File(context.getFilesDir(),"copy"+n);
            Cloner.create(context,"dev.twinspace.sample",n,"Test "+n,dir,s->{});
            PackageInfo copy=pm.getPackageArchiveInfo(new File(dir,"base.apk").getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
            assertNotNull(copy);
            assertEquals("dev.twinspace.sample.twin"+n,copy.packageName);
            assertEquals("Test "+n,copy.applicationInfo.nonLocalizedLabel.toString());
            Signature current=copy.signingInfo.getApkContentsSigners()[0];
            if(first==null) first=current;
            else if(n==1) assertEquals(first,current);
            else assertNotEquals(first,current);
        }
    }
}
