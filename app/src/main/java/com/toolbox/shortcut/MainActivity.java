package com.toolbox.shortcut;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#121212"));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 80, 48, 60);

        // Judul
        TextView title = new TextView(this);
        title.setText("Sakelar Cepat");
        title.setTextSize(22);
        title.setTextColor(Color.WHITE);
        title.setPadding(0, 0, 0, 48);
        layout.addView(title);

        // 1. Tombol Masuk Opsi Developer (Tanpa butuh izin ADB)
        addButton(layout, "Buka Opsi Developer", () -> {
            try {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this, "Opsi Developer belum aktif", Toast.LENGTH_SHORT).show();
            }
        });

        // 2. Toggle Mode Performa Tinggi (Realme UI / ColorOS)
        addToggle(layout, "Mode Performa Tinggi",
                "high_performance_mode_on", Type.SYSTEM, 1, 0);

        // 3. Toggle Navigasi Gestur (ON = Gestur/2, OFF = 3 Tombol/0)
        addToggle(layout, "Navigasi Gestur (Off = Tombol)",
                "navigation_mode", Type.SECURE, 2, 0);

        // Cadangan tombol buka menu Navigasi Sistem jika toggle di atas tidak ngefek di Realme UI
        addButton(layout, "Buka Pengaturan Navigasi", () -> {
            try {
                Intent intent = new Intent("android.settings.SYSTEM_NAVIGATION_SETTINGS");
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        });

        scroll.addView(layout);
        setContentView(scroll);
    }

    enum Type { SYSTEM, GLOBAL, SECURE }

    private void addButton(LinearLayout parent, String label, Runnable action) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTextSize(16);
        btn.setTextColor(Color.parseColor("#EEEEEE"));
        btn.setBackgroundColor(Color.parseColor("#1F1F1F"));
        btn.setPadding(36, 36, 36, 36);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 12, 0, 12);

        btn.setOnClickListener(v -> action.run());
        parent.addView(btn, params);
    }

    private void addToggle(LinearLayout parent, String label, String key, Type type, int valOn, int valOff) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(Color.parseColor("#1F1F1F"));
        row.setPadding(36, 28, 36, 28);

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.setMargins(0, 12, 0, 12);

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(16);
        text.setTextColor(Color.parseColor("#EEEEEE"));
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(text, textParams);

        Switch sw = new Switch(this);
        sw.setChecked(readSetting(key, type) == valOn);

        sw.setOnCheckedChangeListener((btn, isChecked) -> {
            int target = isChecked ? valOn : valOff;
            if (!writeSetting(key, type, target)) {
                Toast.makeText(this, "Izin ADB/Shizuku belum aktif", Toast.LENGTH_SHORT).show();
                btn.setChecked(!isChecked);
            }
        });

        row.addView(sw);
        parent.addView(row, rowParams);
    }

    private int readSetting(String key, Type type) {
        try {
            switch (type) {
                case SYSTEM:
                    return Settings.System.getInt(getContentResolver(), key, 0);
                case GLOBAL:
                    return Settings.Global.getInt(getContentResolver(), key, 0);
                case SECURE:
                    return Settings.Secure.getInt(getContentResolver(), key, 0);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    private boolean writeSetting(String key, Type type, int value) {
        try {
            switch (type) {
                case SYSTEM:
                    return Settings.System.putInt(getContentResolver(), key, value);
                case GLOBAL:
                    return Settings.Global.putInt(getContentResolver(), key, value);
                case SECURE:
                    return Settings.Secure.putInt(getContentResolver(), key, value);
            }
        } catch (SecurityException e) {
            return false;
        }
        return false;
    }
}
