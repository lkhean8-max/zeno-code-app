package com.fujizeno.zenocode;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import libv2ray.CoreCallbackHandler;
import libv2ray.CoreController;
import libv2ray.Libv2ray;

public class ZenoVpnService extends VpnService {
    private static final String TAG = "ZenoVpnService";
    private static final String CHANNEL_ID = "zeno_vpn_channel";
    private ParcelFileDescriptor tunInterface;
    private static CoreController coreController;
    public static String lastError = "";
    public static boolean isRunning = false;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            stopVpn();
            return START_NOT_STICKY;
        }
        startForegroundNotif();
        String configJson = intent != null ? intent.getStringExtra("config") : "";
        new Thread(() -> startVpn(configJson)).start();
        return START_STICKY;
    }

    private void startForegroundNotif() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "ZENO VPN Tunnel", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);
        Notification notif = nb.setContentTitle("ZENO VPN")
            .setContentText("Xray Tunnel Connected")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build();
        startForeground(1, notif);
    }

    private void startVpn(String configJson) {
        try {
            lastError = "";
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
            if (tunInterface == null) {
                lastError = "Failed to establish TUN interface";
                stopVpn();
                return;
            }

            coreController = Libv2ray.newCoreController(new CoreCallbackHandler() {
                @Override public long shutdown() { stopVpn(); return 0; }
                @Override public long onEmitStatus(long l, String s) { return 0; }
                @Override public long startup() { return 0; }
            });

            int fd = tunInterface.getFd();
            coreController.startLoop(configJson, fd);
            isRunning = true;
            Log.i(TAG, "Xray Core started FD=" + fd);
        } catch (Exception e) {
            lastError = e.getMessage() != null ? e.getMessage() : e.toString();
            Log.e(TAG, "Start VPN Error: " + lastError);
            stopVpn();
        }
    }

    public static long[] getTrafficStats() {
        if (coreController == null || !isRunning) return new long[]{0, 0};
        try {
            long down = coreController.queryStats("proxy", "downlink");
            long up = coreController.queryStats("proxy", "uplink");
            return new long[]{down, up};
        } catch (Exception e) {
            return new long[]{0, 0};
        }
    }

    private void stopVpn() {
        isRunning = false;
        try { if (coreController != null) coreController.stopLoop(); } catch (Exception ignored) {}
        try { if (tunInterface != null) tunInterface.close(); } catch (Exception ignored) {}
        tunInterface = null;
        coreController = null;
        stopForeground(true);
        stopSelf();
    }
}
