package com.fujizeno.zenocode;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.*;
import com.getcapacitor.annotation.*;

@CapacitorPlugin(name = "ZenoVpn")
public class ZenoVpnPlugin extends Plugin {
    private String pendingConfig = "";

    @PluginMethod
    public void connect(PluginCall call) {
        pendingConfig = call.getString("config", "");
        Intent intent = VpnService.prepare(getContext());
        if (intent != null) {
            startActivityForResult(call, intent, "onVpnPermissionResult");
        } else {
            startServiceWithConfig(pendingConfig);
            call.resolve();
        }
    }

    @ActivityCallback
    private void onVpnPermissionResult(PluginCall call, ActivityResult result) {
        if (result.getResultCode() == Activity.RESULT_OK) {
            startServiceWithConfig(pendingConfig);
            call.resolve();
        } else {
            call.reject("VPN Permission Denied");
        }
    }

    private void startServiceWithConfig(String config) {
        Intent i = new Intent(getContext(), ZenoVpnService.class);
        i.putExtra("config", config);
        getContext().startService(i);
    }

    @PluginMethod
    public void disconnect(PluginCall call) {
        Intent i = new Intent(getContext(), ZenoVpnService.class);
        i.setAction("STOP");
        getContext().startService(i);
        call.resolve();
    }
}
