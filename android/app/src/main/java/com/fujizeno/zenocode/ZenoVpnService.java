package com.fujizeno.zenocode;

import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import libv2ray.Libv2ray;
import libv2ray.V2RayPoint;
import libv2ray.V2RayVPNServiceSupportsSet;

public class ZenoVpnService extends VpnService {
    private ParcelFileDescriptor tunInterface;
    private V2RayPoint v2rayPoint;
    public static boolean isRunning = false;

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
            Builder builder = new Builder();
            builder.setSession("ZENO VPN");
            builder.setMtu(1500);
            builder.addAddress("10.0.0.2", 24);
            builder.addDnsServer("1.1.1.1");
            builder.addDnsServer("8.8.8.8");
            builder.addRoute("0.0.0.0", 0);
            builder.addDisallowedApplication(getPackageName());
            tunInterface = builder.establish();

            v2rayPoint = Libv2ray.newV2RayPoint(new V2RayVPNServiceSupportsSet() {
                @Override public long shutdown() { return 0; }
                @Override public long prepare() { return 0; }
                @Override public boolean protect(long fd) { return ZenoVpnService.this.protect((int) fd); }
                @Override public long onEmitStatus(long l, String s) { return 0; }
                @Override public long setup(String s) { return 0; }
            }, false);

            v2rayPoint.setConfigureFileContent(configJson);
            v2rayPoint.setDomainName("zeno.local");
            v2rayPoint.runLoop(false);
            isRunning = true;
        } catch (Exception e) {
            e.printStackTrace();
            stopVpn();
        }
    }

    private void stopVpn() {
        isRunning = false;
        try { if (v2rayPoint != null) v2rayPoint.stopLoop(); } catch (Exception ignored) {}
        try { if (tunInterface != null) tunInterface.close(); } catch (Exception ignored) {}
        stopSelf();
    }
}
