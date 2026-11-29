package com.fujizeno.zenocode;

import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import libv2ray.CoreCallbackHandler;
import libv2ray.CoreController;
import libv2ray.Libv2ray;

public class ZenoVpnService extends VpnService {
    private ParcelFileDescriptor tunInterface;
    private CoreController coreController;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            stopVpn();
            return START_NOT_STICKY;
        }
        String configJson = intent != null ? intent.getStringExtra("config") : "";
        startVpn(configJson);
        return START_STICKY;
    }

    private void startVpn(String configJson) {
        try {
            Libv2ray.initCoreEnv(getFilesDir().getAbsolutePath(), "");
            Builder builder = new Builder();
            builder.setSession("ZENO VPN");
            builder.setMtu(1500);
            builder.addAddress("10.0.0.2", 24);
            builder.addDnsServer("1.1.1.1");
            builder.addDnsServer("8.8.8.8");
            builder.addRoute("0.0.0.0", 0);
            builder.addDisallowedApplication(getPackageName());
            tunInterface = builder.establish();

            coreController = Libv2ray.newCoreController(new CoreCallbackHandler() {
                @Override public long shutdown() { stopVpn(); return 0; }
                @Override public long onEmitStatus(long l, String s) { return 0; }
                @Override public long startup() { return 0; }
            });

            int fd = tunInterface != null ? tunInterface.getFd() : 0;
            coreController.startLoop(configJson, fd);
        } catch (Exception e) {
            e.printStackTrace();
            stopVpn();
        }
    }

    private void stopVpn() {
        try { if (coreController != null) coreController.stopLoop(); } catch (Exception ignored) {}
        try { if (tunInterface != null) tunInterface.close(); } catch (Exception ignored) {}
        stopSelf();
    }
}
