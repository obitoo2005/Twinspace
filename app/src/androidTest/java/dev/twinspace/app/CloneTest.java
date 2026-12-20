package dev.twinspace.app;

import android.content.Context;
import android.content.pm.*;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.File;
import static org.junit.Assert.*;

public class CloneTest {
    @Test public void accountOptions() {
        assertTrue(MainActivity.isChatGPT("com.openai.chatgpt"));
        assertTrue(MainActivity.isChatGPT("com.openai.chatgpt.twin1"));
        assertTrue(MainActivity.isChatGPT("com.openai.chatgpt.twin999"));
        assertFalse(MainActivity.isChatGPT("com.openai.chatgpt.other"));
        assertFalse(MainActivity.isChatGPT("dev.twinspace.sample"));
        try(androidx.test.core.app.ActivityScenario<MainActivity> screen=
                androidx.test.core.app.ActivityScenario.launch(MainActivity.class)){
            screen.onActivity(activity->{
                for(boolean copy:new boolean[]{true,false}){
                    android.app.AlertDialog dialog=activity.showAccounts(copy,()->fail("Unexpected cloning"));
                    assertTrue(dialog.isShowing());
                    assertEquals("Original app",dialog.getButton(-1).getText().toString());
                    assertEquals("Browser",dialog.getButton(-2).getText().toString());
                    assertEquals(copy?"Open copy":"Clone anyway",dialog.getButton(-3).getText().toString());
                    dialog.dismiss();
                }
            });
        }
    }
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
