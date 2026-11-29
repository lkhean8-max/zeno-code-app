package com.fujizeno.zenocode;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.*;
import com.getcapacitor.annotation.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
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
        long[] stats = ZenoVpnService.getTrafficStats();
        JSObject ret = new JSObject();
        ret.put("running", ZenoVpnService.isRunning);
        ret.put("error", ZenoVpnService.lastError);
        ret.put("downlink", stats[0]);
        ret.put("uplink", stats[1]);
        call.resolve(ret);
    }

    @PluginMethod
    public void fetchSub(PluginCall call) {
        String subUrl = call.getString("url", "");
        new Thread(() -> {
            try {
                URL url = new URL(subUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "V2Box/1.0");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);

                BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder content = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) {
                    content.append(line).append("\n");
                }
                in.close();

                JSObject ret = new JSObject();
                ret.put("data", content.toString().trim());
                call.resolve(ret);
            } catch (Exception e) {
                call.reject("Fetch failed: " + e.getMessage());
            }
        }).start();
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
