package pl.dom.arc;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class MainActivity extends Activity {
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, key) -> render();
    private Button toggle;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.main);
        toggle = findViewById(R.id.toggle);
        toggle.setOnClickListener(v -> {
            boolean enable = !ArcService.enabled(this);
            ArcService.settings(this).edit().putBoolean("enabled", enable).apply();
            if (enable) ArcService.start(this);
            else stopService(new Intent(this, ArcService.class));
            findViewById(R.id.close).requestFocus();
        });
        findViewById(R.id.close).setOnClickListener(v -> finish());
        if (ArcService.enabled(this)) findViewById(R.id.close).requestFocus();
        else toggle.requestFocus();
    }

    @Override protected void onStart() {
        super.onStart();
        if (ArcService.enabled(this)) ArcService.start(this);
        ArcService.settings(this).registerOnSharedPreferenceChangeListener(listener);
        render();
    }

    @Override protected void onStop() {
        ArcService.settings(this).unregisterOnSharedPreferenceChangeListener(listener);
        super.onStop();
    }

    private void render() {
        SharedPreferences prefs = ArcService.settings(this);
        boolean enabled = ArcService.enabled(this);
        boolean permission = checkSelfPermission(Manifest.permission.DUMP) == PackageManager.PERMISSION_GRANTED;
        TextView state = findViewById(R.id.state);
        TextView result = findViewById(R.id.result);
        state.setText(enabled ? "Sprawdzanie włączone" : "Sprawdzanie wyłączone");
        toggle.setText(enabled ? "Wyłącz sprawdzanie" : "Włącz sprawdzanie");
        toggle.setEnabled(enabled || permission);
        if (!permission) {
            state.setText("Brak dostępu do diagnostyki");
            result.setText("Do sprawdzenia HDMI wymagane jest uprawnienie DUMP nadawane przez ADB.");
            return;
        }
        long time = prefs.getLong("time", 0);
        if (time == 0) {
            result.setText(enabled ? "Oczekiwanie na pierwszy odczyt." : "Aplikacja działa lokalnie i nie zmienia głośności.");
        } else {
            String when = new SimpleDateFormat("dd.MM  HH:mm:ss", Locale.ROOT).format(new Date(time));
            result.setText("Ostatnia kontrola  " + when + "    ·    " + prefs.getString("result", ""));
        }
    }
}
