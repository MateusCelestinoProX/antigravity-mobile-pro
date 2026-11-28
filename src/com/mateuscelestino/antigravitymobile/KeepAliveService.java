package com.mateuscelestino.antigravitymobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkRequest;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

/* loaded from: classes.dex */
public class KeepAliveService extends Service {
    private static final String CHANNEL_ID = "antigravity_link_channel";
    private static final int NOTIFICATION_ID = 20261025;
    private static final String TAG = "AntigravityKeepAlive";
    private static NetworkStateListener networkListener;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private PowerManager.WakeLock wakeLock;
    private WifiManager.WifiLock wifiLock;

    /* loaded from: classes.dex */
    public interface NetworkStateListener {
        void onNetworkAvailable();

        void onNetworkLost();
    }

    public static void setNetworkListener(NetworkStateListener networkStateListener) {
        networkListener = networkStateListener;
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        acquireLocks();
        registerNetworkMonitoring();
        Log.i(TAG, "KeepAliveService criado com sucesso.");
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int i, int i2) {
        try {
            startForeground(NOTIFICATION_ID, buildNotification());
            return 2;
        } catch (Exception e) {
            Log.e(TAG, "Erro ao iniciar startForeground: " + e.getMessage());
            return 2;
        }
    }

    private void acquireLocks() {
        try {
            PowerManager powerManager = (PowerManager) getSystemService("power");
            if (powerManager != null) {
                PowerManager.WakeLock newWakeLock = powerManager.newWakeLock(1, "AntigravityMobile::PersistentWakeLock");
                this.wakeLock = newWakeLock;
                newWakeLock.setReferenceCounted(false);
                this.wakeLock.acquire();
            }
            WifiManager wifiManager = (WifiManager) getApplicationContext().getSystemService("wifi");
            if (wifiManager != null) {
                WifiManager.WifiLock createWifiLock = wifiManager.createWifiLock(3, "AntigravityMobile::PersistentWifiLock");
                this.wifiLock = createWifiLock;
                createWifiLock.setReferenceCounted(false);
                this.wifiLock.acquire();
            }
            Log.i(TAG, "WakeLock e WifiLock de alta performance adquiridos.");
        } catch (Exception e) {
            Log.e(TAG, "Falha ao adquirir locks de hardware: " + e.getMessage());
        }
    }

    private void registerNetworkMonitoring() {
        try {
            ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService("connectivity");
            this.connectivityManager = connectivityManager;
            if (connectivityManager != null) {
                NetworkRequest build = new NetworkRequest.Builder().addCapability(12).build();
                ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() { // from class: com.mateuscelestino.antigravitymobile.KeepAliveService.1
                    @Override // android.net.ConnectivityManager.NetworkCallback
                    public void onAvailable(Network network) {
                        Log.i(KeepAliveService.TAG, "Rede ativa detectada pelo Sentinel.");
                        if (KeepAliveService.networkListener != null) {
                            KeepAliveService.networkListener.onNetworkAvailable();
                        }
                    }

                    @Override // android.net.ConnectivityManager.NetworkCallback
                    public void onLost(Network network) {
                        Log.w(KeepAliveService.TAG, "Conexão de rede perdida.");
                        if (KeepAliveService.networkListener != null) {
                            KeepAliveService.networkListener.onNetworkLost();
                        }
                    }
                };
                this.networkCallback = networkCallback;
                this.connectivityManager.registerNetworkCallback(build, networkCallback);
            }
        } catch (Exception e) {
            Log.e(TAG, "Erro ao registrar NetworkCallback: " + e.getMessage());
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel notificationChannel = new NotificationChannel(CHANNEL_ID, "Antigravity Connection Sentinel", 1);
            notificationChannel.setDescription("Mantém a sincronização de baixa latência ativa com o desktop");
            notificationChannel.setShowBadge(false);
            notificationChannel.enableVibration(false);
            notificationChannel.enableLights(false);
            notificationChannel.setSound(null, null);
            NotificationManager notificationManager = (NotificationManager) getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(notificationChannel);
            }
        }
    }

    private Notification buildNotification() {
        Notification.Builder builder;
        Intent intent = new Intent(this, (Class<?>) MainActivity.class);
        intent.setFlags(603979776);
        PendingIntent activity = PendingIntent.getActivity(this, 0, intent, Build.VERSION.SDK_INT >= 23 ? 67108864 : 0);
        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        builder.setContentTitle("Google Antigravity Link Ativo").setContentText("Conexão Nuvem Google, Mac OS & Android").setSmallIcon(R.drawable.ic_stat_antigravity).setContentIntent(activity).setOngoing(true);
        return builder.build();
    }

    @Override // android.app.Service
    public void onDestroy() {
        ConnectivityManager.NetworkCallback networkCallback;
        super.onDestroy();
        try {
            PowerManager.WakeLock wakeLock = this.wakeLock;
            if (wakeLock != null && wakeLock.isHeld()) {
                this.wakeLock.release();
            }
            WifiManager.WifiLock wifiLock = this.wifiLock;
            if (wifiLock != null && wifiLock.isHeld()) {
                this.wifiLock.release();
            }
            ConnectivityManager connectivityManager = this.connectivityManager;
            if (connectivityManager != null && (networkCallback = this.networkCallback) != null) {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            }
        } catch (Exception e) {
        }
        Log.i(TAG, "KeepAliveService destruído.");
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }
}
