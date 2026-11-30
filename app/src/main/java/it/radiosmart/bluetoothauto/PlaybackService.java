package it.radiosmart.bluetoothauto;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.IBinder;

/** Servizio in primo piano: la musica continua anche fuori dall'app. */
public class PlaybackService extends Service {

    public static final String ACTION_START = "it.radiosmart.bluetoothauto.START";
    public static final String ACTION_TOGGLE = "it.radiosmart.bluetoothauto.TOGGLE";
    public static final String ACTION_NEXT = "it.radiosmart.bluetoothauto.NEXT";
    public static final String ACTION_PREV = "it.radiosmart.bluetoothauto.PREV";
    public static final String ACTION_STOP = "it.radiosmart.bluetoothauto.STOP";

    private static final String CHANNEL = "playback";
    private static final int NOTIF_ID = 41;

    private Player player;
    private boolean foreground;

    private final Player.Listener listener = new Player.Listener() {
        @Override
        public void onPlayerChanged() {
            updateNotification();
        }
    };

    public static void start(Context c) {
        try {
            Intent i = new Intent(c, PlaybackService.class);
            i.setAction(ACTION_START);
            c.startForegroundService(i);
        } catch (RuntimeException ignored) {
        }
    }

    public static void toggle(Context c) {
        try {
            Intent i = new Intent(c, PlaybackService.class);
            i.setAction(ACTION_TOGGLE);
            c.startForegroundService(i);
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        player = Player.get(this);
        createChannel();
        player.addListener(listener);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_TOGGLE.equals(action)) {
            player.toggle();
        } else if (ACTION_NEXT.equals(action)) {
            player.next(true);
        } else if (ACTION_PREV.equals(action)) {
            player.prev();
        } else if (ACTION_STOP.equals(action)) {
            player.pause();
            stopForeground(true);
            foreground = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(NOTIF_ID, build());
        foreground = true;
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        player.removeListener(listener);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createChannel() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) {
                return;
            }
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Riproduzione",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        } catch (Exception ignored) {
        }
    }

    private PendingIntent action(String act) {
        Intent i = new Intent(this, PlaybackService.class);
        i.setAction(act);
        return PendingIntent.getService(this, act.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification build() {
        Music.Track t = player.current();
        boolean playing = player.isPlaying();

        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent content = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = new Notification.Builder(this, CHANNEL);
        b.setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(t != null ? t.title : "Bluetooth Auto")
                .setContentText(t != null && t.artist.length() > 0 ? t.artist : "Nessun brano")
                .setContentIntent(content)
                .setDeleteIntent(action(ACTION_STOP))
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShowWhen(false)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_prev), "Precedente",
                        action(ACTION_PREV)).build())
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, playing ? R.drawable.ic_pause : R.drawable.ic_play),
                        playing ? "Pausa" : "Riproduci", action(ACTION_TOGGLE)).build())
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_next), "Successivo",
                        action(ACTION_NEXT)).build());
        try {
            b.setStyle(new Notification.MediaStyle()
                    .setMediaSession(player.sessionToken())
                    .setShowActionsInCompactView(0, 1, 2));
        } catch (Exception ignored) {
        }
        return b.build();
    }

    private void updateNotification() {
        if (!foreground) {
            return;
        }
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIF_ID, build());
            }
        } catch (Exception ignored) {
        }
    }
}
