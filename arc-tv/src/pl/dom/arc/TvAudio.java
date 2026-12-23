package pl.dom.arc;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Reads two diagnostics locally and asks Android to re-read the owner's existing preference. */
final class TvAudio {
    private static final String SYSTEM_AUDIO = "hdmi_system_audio_control_enabled";
    private final Context context;

    TvAudio(Context context) {
        this.context = context;
    }

    boolean ready() {
        return Build.VERSION.SDK_INT == 31 && "TPM191E".equals(Build.MODEL)
                && "PH9M_EA_5599".equals(Build.DEVICE) && "4215".equals(Build.VERSION.INCREMENTAL)
                && context.checkSelfPermission(Manifest.permission.DUMP) == PackageManager.PERMISSION_GRANTED
                && context.getSystemService(PowerManager.class).isInteractive()
                && Settings.Global.getInt(context.getContentResolver(), SYSTEM_AUDIO, -1) == 1;
    }

    String wakeId() {
        try {
            int boot = Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
            return WakeCheck.id(boot, dump("power"));
        } catch (IOException | RuntimeException e) {
            return "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
        }
    }

    Route read() {
        try {
            if (!ready()) return Route.UNKNOWN;
            return Route.read(dump("hdmi_control"), dump("audio"));
        } catch (IOException | RuntimeException e) {
            return Route.UNKNOWN;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Route.UNKNOWN;
        }
    }

    private String dump(String service) throws IOException, InterruptedException {
        Process p = new ProcessBuilder("/system/bin/dumpsys", "-t", "2", service)
                .redirectErrorStream(true).start();
        try (InputStreamReader reader = new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8)) {
            String output = Route.readDump(reader);
            return !output.isEmpty() && p.waitFor() == 0 ? output : "";
        } finally {
            p.destroy();
        }
    }

    boolean refresh() {
        try {
            if (!ready()) return false;
            context.getContentResolver().notifyChange(Settings.Global.getUriFor(SYSTEM_AUDIO), null, 0);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
