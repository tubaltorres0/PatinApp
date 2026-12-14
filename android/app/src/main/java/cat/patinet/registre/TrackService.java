package cat.patinet.registre;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.util.Locale;

/**
 * Servei en primer pla que rep el GPS encara que la pantalla estigui apagada.
 * Mostra una notificació fixa mentre grava.
 */
public class TrackService extends Service implements LocationListener {
    static volatile boolean running = false;

    private static final String CHANNEL = "gravacio";
    private static final int NOTIF_ID = 1;

    private LocationManager lm;
    private PowerManager.WakeLock wakeLock;
    private int count = 0;
    private long lastNotif = 0;
    private Notification.Builder builder;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            startAsForeground();
        } catch (Exception e) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!running) begin();
        return START_STICKY;
    }

    private void startAsForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Gravació de rutes", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);

        Intent open = new Intent(this, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        builder = new Notification.Builder(this, CHANNEL)
                .setContentTitle("PatinApp - gravant la ruta")
                .setContentText("El GPS continua actiu amb la pantalla apagada")
                .setSmallIcon(R.drawable.ic_stat)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi);

        startForeground(NOTIF_ID, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
    }

    private void begin() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return;
        }
        count = TrackStore.size(this);
        lm = getSystemService(LocationManager.class);
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper());
        } catch (SecurityException | IllegalArgumentException e) {
            stopSelf();
            return;
        }
        PowerManager pm = getSystemService(PowerManager.class);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "patinet:gravacio");
        wakeLock.setReferenceCounted(false);
        wakeLock.acquire(12 * 60 * 60 * 1000L); // màxim 12 hores
        running = true;
    }

    @Override
    public void onLocationChanged(Location l) {
        String alt = l.hasAltitude() ? String.format(Locale.US, "%.1f", l.getAltitude()) : "null";
        String spd = l.hasSpeed() ? String.format(Locale.US, "%.1f", l.getSpeed() * 3.6f) : "null";
        float acc = l.hasAccuracy() ? l.getAccuracy() : 99f;
        String json = String.format(Locale.US, "[%.6f,%.6f,%s,%d,%s,%.1f]",
                l.getLatitude(), l.getLongitude(), alt, l.getTime(), spd, acc);
        TrackStore.add(this, json);
        count++;
        long now = System.currentTimeMillis();
        if (builder != null && now - lastNotif > 15000) {
            lastNotif = now;
            builder.setContentText("GPS actiu - " + count + " punts gravats");
            getSystemService(NotificationManager.class).notify(NOTIF_ID, builder.build());
        }
    }

    // Necessaris a Android 10 (en versions posteriors tenen implementació per defecte)
    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(String provider) {}

    @Override
    public void onProviderDisabled(String provider) {}

    @Override
    public void onDestroy() {
        running = false;
        if (lm != null) {
            try {
                lm.removeUpdates(this);
            } catch (Exception ignored) {
            }
        }
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
