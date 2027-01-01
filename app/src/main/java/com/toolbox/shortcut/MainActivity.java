package com.toolbox.shortcut;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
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

        TextView title = new TextView(this);
        title.setText("Sakelar Cepat");
        title.setTextSize(22);
        title.setTextColor(Color.WHITE);
        title.setPadding(0, 0, 0, 48);
        layout.addView(title);

        // 1. Tombol Masuk Opsi Developer
        addButton(layout, "Buka Opsi Developer", () -> {
            try {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this, "Opsi Developer belum aktif", Toast.LENGTH_SHORT).show();
            }
        });

        // 2. Toggle Mode Performa Tinggi (Realme UI - Settings.System)
        addSimpleToggle(layout, "Mode Performa Tinggi",
                readSystem("high_performance_mode_on") == 1,
                (btn, isChecked) -> {
                    if (!Settings.System.canWrite(this)) {
                        Toast.makeText(this, "Aktifkan izin 'Ubah pengaturan sistem' dulu", Toast.LENGTH_LONG).show();
                        Intent intent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS);
                        intent.setData(Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                        btn.setChecked(!isChecked);
                        return;
                    }
                    try {
                        Settings.System.putInt(getContentResolver(), "high_performance_mode_on", isChecked ? 1 : 0);
                    } catch (Exception e) {
                        Toast.makeText(this, "Gagal: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        btn.setChecked(!isChecked);
                    }
                });

        // 3. Toggle Navigasi Gestur Realme UI (Ubah 3 key sekaligus)
        addSimpleToggle(layout, "Navigasi Gestur (Off = Tombol)",
                readSecure("navigation_mode") == 2 || readSecure("hide_navigationbar_enable") == 3,
                (btn, isChecked) -> {
                    try {
                        if (isChecked) {
                            // Mode Gestur
                            Settings.Secure.putInt(getContentResolver(), "navigation_mode", 2);
                            Settings.Secure.putInt(getContentResolver(), "hide_navigationbar_enable", 3);
                            Settings.Secure.putInt(getContentResolver(), "navigation_gesture", 1);
                        } else {
                            // Mode 3 Tombol
                            Settings.Secure.putInt(getContentResolver(), "navigation_mode", 0);
                            Settings.Secure.putInt(getContentResolver(), "hide_navigationbar_enable", 0);
                            Settings.Secure.putInt(getContentResolver(), "navigation_gesture", 0);
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Izin ADB/Shizuku belum aktif", Toast.LENGTH_SHORT).show();
                        btn.setChecked(!isChecked);
                    }
                });

        // 4. Tombol Cadangan Buka Pengaturan Navigasi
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

    interface ToggleListener {
        void onToggle(Switch btn, boolean isChecked);
    }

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

    private void addSimpleToggle(LinearLayout parent, String label, boolean initialState, ToggleListener listener) {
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
        sw.setChecked(initialState);
        sw.setOnCheckedChangeListener((btn, isChecked) -> listener.onToggle((Switch) btn, isChecked));

        row.addView(sw);
        parent.addView(row, rowParams);
    }

    private int readSystem(String key) {
        try {
            return Settings.System.getInt(getContentResolver(), key, 0);
        } catch (Exception ignored) {
            return 0;
        }
    }

    private int readSecure(String key) {
        try {
            return Settings.Secure.getInt(getContentResolver(), key, 0);
        } catch (Exception ignored) {
            return 0;
        }
    }
}
