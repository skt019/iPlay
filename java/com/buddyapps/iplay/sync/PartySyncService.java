package com.buddyapps.iplay.sync;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import com.buddyapps.iplay.SettingsStore;
import com.buddyapps.iplay.VideoItem;

public class PartySyncService extends Service {
    public static final String CHANNEL_ID = "iplay_music_sync";
    public static final int NOTIF_ID = 7801;
    public static final String ACTION_TOGGLE = "com.buddyapps.iplay.sync.TOGGLE";
    public static final String ACTION_NEXT = "com.buddyapps.iplay.sync.NEXT";
    public static final String ACTION_STOP = "com.buddyapps.iplay.sync.STOP";

    private PowerManager.WakeLock wakeLock;
    private WifiManager.WifiLock wifiLock;

    public static void updateNotification(Context ctx) {
        try {
            PartySyncController pc = PartySyncController.get(ctx);
            Intent i = new Intent(ctx, PartySyncService.class);
            if (pc.needsKeepAlive()) {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
                else ctx.startService(i);
            } else {
                ctx.stopService(i);
            }
        } catch (Throwable ignored) {}
    }

    private void acquireLocks() {
        boolean keepAwake = true;
        try {
            keepAwake = new SettingsStore(this).isMusicShareBgSpeaker();
        } catch (Throwable ignored) {}
        if (!keepAwake) {
            releaseLocks();
            return;
        }
        try {
            if (wakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null) {
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "iplay:musicsync");
                    wakeLock.setReferenceCounted(false);
                }
            }
            if (wakeLock != null && !wakeLock.isHeld()) {
                wakeLock.acquire(12 * 60 * 60 * 1000L);
            }
        } catch (Throwable ignored) {}
        try {
            if (wifiLock == null) {
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                if (wm != null) {
                    wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "iplay:musicsync_wifi");
                    wifiLock.setReferenceCounted(false);
                }
            }
            if (wifiLock != null && !wifiLock.isHeld()) {
                wifiLock.acquire();
            }
        } catch (Throwable ignored) {}
    }

    private void releaseLocks() {
        if (wakeLock != null) {
            try { if (wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) {}
            wakeLock = null;
        }
        if (wifiLock != null) {
            try { if (wifiLock.isHeld()) wifiLock.release(); } catch (Exception ignored) {}
            wifiLock = null;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        acquireLocks();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        PartySyncController pc = PartySyncController.get(this);
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_TOGGLE.equals(action)) {
            pc.player.playPause();
        } else if (ACTION_NEXT.equals(action)) {
            pc.player.next();
        } else if (ACTION_STOP.equals(action)) {
            pc.stopAllPartyModesWithHandoff();
            try { stopForeground(true); } catch (Exception ignored) {}
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!pc.needsKeepAlive()) {
            try { stopForeground(true); } catch (Exception ignored) {}
            stopSelf();
            return START_NOT_STICKY;
        }

        Notification n = buildNotification(pc);
        acquireLocks();
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK;
                if (pc.player.micActive) {
                    type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                }
                startForeground(NOTIF_ID, n, type);
            } else {
                startForeground(NOTIF_ID, n);
            }
        } catch (Throwable e) {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                } else {
                    startForeground(NOTIF_ID, n);
                }
            } catch (Throwable ignored) {}
        }
        return START_STICKY;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "iPlay Music Sync Party", NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("Keeps iPlay Music Share speakers connected");
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification(PartySyncController pc) {
        Intent open = new Intent(this, PartySyncActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) piFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, piFlags);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_media_play);
        b.setOngoing(true);
        b.setColor(Color.rgb(6, 182, 212));
        if (Build.VERSION.SDK_INT >= 21) {
            b.setVisibility(Notification.VISIBILITY_PUBLIC);
            b.setCategory(Notification.CATEGORY_TRANSPORT);
        }
        b.setContentIntent(pi);

        PendingIntent togPi = PendingIntent.getService(this, 1, new Intent(this, PartySyncService.class).setAction(ACTION_TOGGLE), piFlags);
        PendingIntent nxtPi = PendingIntent.getService(this, 2, new Intent(this, PartySyncService.class).setAction(ACTION_NEXT), piFlags);
        PendingIntent stopPi = PendingIntent.getService(this, 3, new Intent(this, PartySyncService.class).setAction(ACTION_STOP), piFlags);

        VideoItem cur = pc.player.getCurrentSong();
        String curTitle = cur != null ? (cur.title != null && !cur.title.isEmpty() ? cur.title : cur.displayName) : null;

        if (pc.isHosting()) {
            b.setContentTitle("iPlay Music Share • " + pc.getConnectedCount() + "/20 speakers");
            b.setContentText(pc.player.micActive ? "Live Mic ON — speaking to all speakers"
                    : (curTitle != null ? "Playing: " + curTitle : "Ready — pick a song in iPlay"));
            b.addAction(new Notification.Action.Builder(null, pc.player.isPlaying() ? "Pause" : "Play", togPi).build());
            b.addAction(new Notification.Action.Builder(null, "Next", nxtPi).build());
            b.addAction(new Notification.Action.Builder(null, "Stop", stopPi).build());
        } else if (pc.isReceiving()) {
            PartyClient c = pc.getClient();
            b.setContentTitle("iPlay Speaker • Connected");
            b.setContentText((c != null && c.title != null && !c.title.isEmpty()) ? c.title : "Live synced audio from host");
            b.addAction(new Notification.Action.Builder(null, "Disconnect", stopPi).build());
        } else {
            b.setContentTitle("iPlay Music Sync");
            b.setContentText(curTitle != null ? curTitle : "Party mode ready");
        }
        return b.build();
    }

    @Override
    public void onDestroy() {
        releaseLocks();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
