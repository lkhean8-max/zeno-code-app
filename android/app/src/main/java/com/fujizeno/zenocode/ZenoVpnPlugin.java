package com.fujizeno.zenocode;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.*;
import com.getcapacitor.annotation.*;
import libv2ray.Libv2ray;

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
            call.reject("User denied VPN permission");
        }
    }

    private void startServiceWithConfig(String config) {
        Intent i = new Intent(getContext(), ZenoVpnService.class);
        i.putExtra("config", config);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getContext().startForegroundService(i);
        } else {
            getContext().startService(i);
        }
    }

    @PluginMethod
    public void disconnect(PluginCall call) {
        Intent i = new Intent(getContext(), ZenoVpnService.class);
        i.setAction("STOP");
        getContext().startService(i);
        call.resolve();
    }

    @PluginMethod
    public void getStatus(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("running", ZenoVpnService.isRunning);
        ret.put("error", ZenoVpnService.lastError);
        call.resolve(ret);
    }

    @PluginMethod
    public void realPing(PluginCall call) {
        String config = call.getString("config", "");
        new Thread(() -> {
            try {
                Libv2ray.initCoreEnv(getContext().getFilesDir().getAbsolutePath(), "");
                long delay = Libv2ray.measureOutboundDelay(config, "https://www.gstatic.com/generate_204");
                JSObject ret = new JSObject();
                ret.put("delay", delay);
                call.resolve(ret);
            } catch (Exception e) {
                JSObject ret = new JSObject();
                ret.put("delay", -1);
                call.resolve(ret);
            }
        }).start();
    }
}
