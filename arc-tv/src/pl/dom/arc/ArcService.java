package pl.dom.arc;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ArcService extends Service {
    private static final String CHANNEL = "arc";
    private static final long INITIAL_MS = 20_000;
    private static final long INTERVAL_MS = 6_000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TvAudio audio;
    private SharedPreferences prefs;
    private WakeCheck current;
    private long started;
    private String wake;
    private boolean interactive;
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent event) {
            if (Intent.ACTION_SCREEN_OFF.equals(event.getAction())) {
                interactive = false;
                cancel();
            } else if (Intent.ACTION_SCREEN_ON.equals(event.getAction())) {
                begin();
            }
        }
    };

    static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("arc", MODE_PRIVATE);
    }

    static boolean enabled(Context context) {
        return settings(context).getBoolean("enabled", false);
    }

    static void start(Context context) {
        try {
            context.startForegroundService(new Intent(context, ArcService.class));
        } catch (IllegalStateException | SecurityException denied) {
            settings(context).edit().putBoolean("enabled", false)
                    .putLong("time", System.currentTimeMillis())
                    .putString("result", "Android nie pozwolił uruchomić usługi.").apply();
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        prefs = settings(this);
        audio = new TvAudio(this);
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Soundbar ARC", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        startForeground(1, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.soundbar)
                .setContentTitle("Soundbar ARC")
                .setContentText("Sprawdzanie po wybudzeniu telewizora")
                .setContentIntent(open).setOngoing(true).setShowWhen(false).build());
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screen, filter);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!enabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (getSystemService(PowerManager.class).isInteractive()) begin();
        return START_STICKY;
    }

    private void begin() {
        if (interactive || !enabled(this)) return;
        interactive = true;
        wake = "";
        started = SystemClock.elapsedRealtime();
        current = new WakeCheck();
        WakeCheck check = current;
        schedule(check, INITIAL_MS);
        main.postDelayed(() -> valid(check), WakeCheck.LIMIT_MS);
    }

    private boolean valid(WakeCheck check) {
        if (current != check) return false;
        if (!enabled(this) || !getSystemService(PowerManager.class).isInteractive()) {
            cancel();
            return false;
        }
        if (check.expired(SystemClock.elapsedRealtime() - started)) {
            finishCheck(check.observe(Route.UNKNOWN));
            return false;
        }
        return true;
    }

    private void schedule(WakeCheck check, long delay) {
        main.postDelayed(() -> {
            if (!valid(check)) return;
            worker.execute(() -> {
                String id = audio.wakeId();
                Route route = audio.read();
                main.post(() -> consume(check, id, route));
            });
        }, delay);
    }

    private void consume(WakeCheck check, String id, Route route) {
        if (!valid(check)) return;
        if (id.isEmpty() || (!wake.isEmpty() && !id.equals(wake))) {
            status("Brak pewnego odczytu wybudzenia. Bez zmian.");
            cancel();
            return;
        }
        if (wake.isEmpty()) {
            wake = id;
            if (id.equals(prefs.getString("lastWake", ""))) {
                cancel();
                return;
            }
        }
        WakeCheck.Action action = check.observe(route);
        if (check.handled() && !remember(id, action)) {
            status("Nie udało się zapisać stanu. Bez zmian.");
            cancel();
            return;
        }
        if (action == WakeCheck.Action.WAIT) {
            schedule(check, INTERVAL_MS);
        } else if (action == WakeCheck.Action.REFRESH) {
            if (!valid(check)) return;
            if (audio.refresh()) {
                status("Wysłano prośbę do TV. Brak potwierdzenia ARC.");
                schedule(check, INTERVAL_MS);
            } else {
                status("TV nie przyjął prośby o odświeżenie.");
                cancel();
            }
        } else finishCheck(action);
    }

    private boolean remember(String id, WakeCheck.Action action) {
        if (id.equals(prefs.getString("lastWake", ""))) return true;
        SharedPreferences.Editor mark = prefs.edit().putString("lastWake", id);
        // Make the one allowed attempt durable before asking the TV.
        if (action == WakeCheck.Action.REFRESH) return mark.commit();
        mark.apply();
        return true;
    }

    private void finishCheck(WakeCheck.Action action) {
        switch (action) {
            case KEEP:
                status("TV korzysta z HDMI ARC. Bez zmian.");
                break;
            case RECOVERED:
                status("Po ponowieniu TV potwierdził HDMI ARC.");
                break;
            case UNCONFIRMED:
                status("TV nie potwierdził ARC. Sprawdź wejście D.IN.");
                break;
            case SKIP:
                status("Brak zgodnych odczytów. Bez zmian.");
                break;
        }
        cancel();
    }

    private void status(String message) {
        prefs.edit().putLong("time", System.currentTimeMillis()).putString("result", message).apply();
    }

    private void cancel() {
        main.removeCallbacksAndMessages(null);
        current = null;
    }

    @Override public void onDestroy() {
        unregisterReceiver(screen);
        cancel();
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override protected void dump(FileDescriptor fd, PrintWriter out, String[] args) {
        out.println("enabled=" + enabled(this) + " checking=" + (current != null));
        out.println("lastWake=" + prefs.getString("lastWake", "-"));
        out.println("lastCheck=" + prefs.getLong("time", 0));
        out.println("result=" + prefs.getString("result", "-"));
    }
}
