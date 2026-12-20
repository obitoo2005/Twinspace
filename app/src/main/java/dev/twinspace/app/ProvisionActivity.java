package dev.twinspace.app;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.os.Bundle;
import java.util.ArrayList;

public final class ProvisionActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String action=getIntent().getAction();
        setResult(RESULT_CANCELED);
        if(DevicePolicyManager.ACTION_GET_PROVISIONING_MODE.equals(action)) {
            ArrayList<Integer> allowed=getIntent().getIntegerArrayListExtra(
                    DevicePolicyManager.EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES);
            int work=DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE;
            if(allowed==null || allowed.contains(work)) {
                setResult(RESULT_OK,new Intent().putExtra(DevicePolicyManager.EXTRA_PROVISIONING_MODE,work));
            }
        } else if(DevicePolicyManager.ACTION_ADMIN_POLICY_COMPLIANCE.equals(action)
                && ProfileAdmin.initialize(this)) {
            setResult(RESULT_OK);
        }
        finish();
    }
}
