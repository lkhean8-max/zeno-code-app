package com.fujizeno.zenocode;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import libv2ray.Libv2ray;

public class ZenoVpnService extends VpnService {
    private static final String TAG = "ZenoVpnService";
    private static final String CHANNEL_ID = "zeno_vpn_channel";
    private ParcelFileDescriptor tunInterface;
    private static Object coreObj;
    public static String lastError = "";
    public static boolean isRunning = false;

    static {
        try { System.loadLibrary("hev-socks5-tunnel"); } catch (Throwable ignored) {}
    }

    private static native void TProxyStartService(String configPath, int fd);
    private static native void TProxyStopService();
    private static native long[] TProxyGetStats();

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
            .setContentText("Xray + TUN2SOCKS Active")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build();
        startForeground(1, notif);
    }

    private void startVpn(String configJson) {
        try {
            lastError = "";
            Libv2ray.initCoreEnv(getFilesDir().getAbsolutePath(), "");

            // 1. បង្កើត CoreController តាម Reflection (ការពារ Compile Error គ្រប់ជំនាន់ AAR)
            Class<?> cbClass = Class.forName("libv2ray.CoreCallbackHandler");
            Object cbProxy = Proxy.newProxyInstance(
                cbClass.getClassLoader(),
                new Class<?>[]{cbClass},
                (proxy, method, args) -> 0L
            );
            Method newCtrl = Libv2ray.class.getMethod("newCoreController", cbClass);
            coreObj = newCtrl.invoke(null, cbProxy);

            // 2. បើក Android TUN Interface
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
                lastError = "TUN Interface denied by system";
                stopVpn();
                return;
            }

            // 3. ចាប់ផ្តើម Xray Core (SOCKS5 127.0.0.1:10808)
            boolean started = false;
            for (Method m : coreObj.getClass().getMethods()) {
                if (m.getName().equals("startLoop")) {
                    Class<?>[] pts = m.getParameterTypes();
                    if (pts.length == 1 && pts[0] == String.class) {
                        m.invoke(coreObj, configJson);
                        started = true;
                        break;
                    } else if (pts.length == 2 && pts[0] == String.class) {
                        m.invoke(coreObj, configJson, tunInterface.getFd());
                        started = true;
                        break;
                    }
                }
            }
            if (!started) throw new Exception("startLoop method not found in libv2ray");

            // 4. ភ្ជាប់ TUN FD ទៅកាន់ Xray SOCKS5 127.0.0.1:10808 តាម tun2socks
            File tproxyConf = new File(getFilesDir(), "tproxy.yml");
            String yml = "tunnel:\n  mtu: 1500\nsocks5:\n  port: 10808\n  address: 127.0.0.1\n  udp: 'udp'\n";
            try (FileOutputStream fos = new FileOutputStream(tproxyConf)) {
                fos.write(yml.getBytes());
            }
            try {
                TProxyStartService(tproxyConf.getAbsolutePath(), tunInterface.getFd());
            } catch (Throwable t) {
                Log.w(TAG, "TProxy native fallback: " + t.getMessage());
            }

            isRunning = true;
            Log.i(TAG, "ZENO VPN Started Successfully!");
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            lastError = cause.getMessage() != null ? cause.getMessage() : cause.toString();
            Log.e(TAG, "Start VPN Error: " + lastError);
            stopVpn();
        }
    }

    public static long[] getTrafficStats() {
        if (!isRunning) return new long[]{0, 0};
        try {
            long[] s = TProxyGetStats();
            if (s != null && s.length >= 4) {
                // TProxyGetStats: [tx_packets, tx_bytes, rx_packets, rx_bytes]
                return new long[]{s[3], s[1]};
            }
        } catch (Throwable ignored) {}
        try {
            if (coreObj != null) {
                Method q = coreObj.getClass().getMethod("queryStats", String.class, String.class);
                long down = (Long) q.invoke(coreObj, "proxy", "downlink");
                long up = (Long) q.invoke(coreObj, "proxy", "uplink");
                return new long[]{down, up};
            }
        } catch (Throwable ignored) {}
        return new long[]{0, 0};
    }

    private void stopVpn() {
        isRunning = false;
        try { TProxyStopService(); } catch (Throwable ignored) {}
        try {
            if (coreObj != null) {
                Method stopM = coreObj.getClass().getMethod("stopLoop");
                stopM.invoke(coreObj);
            }
        } catch (Throwable ignored) {}
        try { if (tunInterface != null) tunInterface.close(); } catch (Exception ignored) {}
        tunInterface = null;
        coreObj = null;
        stopForeground(true);
        stopSelf();
    }
}
