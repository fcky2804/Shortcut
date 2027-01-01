package com.toolbox.shortcut;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Method;

import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuBinderWrapper;

public class MainActivity extends Activity {

    private static final int SHIZUKU_REQUEST_CODE = 1001;
    private TextView processLimitBtn;
    private TextView refreshRateBtn;
    private Switch perfSwitch;

    private final String[] PROCESS_LABELS = {
        "Batas standar",
        "Tidak ada proses latar belakang",
        "Paling banyak 1 proses",
        "Paling banyak 2 proses",
        "Paling banyak 3 proses",
        "Paling banyak 4 proses"
    };
    private final String[] PROCESS_SHORT_LABELS = {
        "Standar",
        "0 proses",
        "1 proses",
        "2 proses",
        "3 proses",
        "4 proses"
    };
    private final int[] PROCESS_VALUES = {-1, 0, 1, 2, 3, 4};

    private final String[] REFRESH_LABELS = {
        "Pilih otomatis",
        "90 Hz",
        "60 Hz"
    };
    private final String[] REFRESH_SHORT_LABELS = {
        "Otomatis",
        "90 Hz",
        "60 Hz"
    };
    private final int[] REFRESH_VALUES = {0, 1, 2};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#121212"));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 80, 48, 60);

        TextView title = new TextView(this);
        title.setText("Shortcut");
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

        // 2. Toggle Mode Performa Tinggi via Shizuku (menggunakan performance_mode_enable)
        perfSwitch = addSimpleToggle(layout, "Mode Performa Tinggi",
                readSystem("performance_mode_enable") == 1,
                (btn, isChecked) -> {
                    if (!ensureShizukuPermission()) {
                        btn.setChecked(!isChecked);
                        return;
                    }
                    String val = isChecked ? "1" : "0";
                    boolean ok = runShizukuCommand("settings put system performance_mode_enable " + val);
                    if (!ok) {
                        Toast.makeText(this, "Gagal menjalankan perintah Shizuku", Toast.LENGTH_SHORT).show();
                        btn.setChecked(!isChecked);
                    }
                });

        // 3. Toggle Navigasi Gestur Realme UI via Shizuku
        addSimpleToggle(layout, "Navigasi Gestur (Off = Tombol)",
                readSecure("navigation_mode") == 2 || readSecure("hide_navigationbar_enable") == 3,
                (btn, isChecked) -> {
                    if (!ensureShizukuPermission()) {
                        btn.setChecked(!isChecked);
                        return;
                    }
                    String cmd;
                    if (isChecked) {
                        cmd = "settings put secure navigation_mode 2 && " +
                              "settings put secure hide_navigationbar_enable 3 && " +
                              "settings put secure navigation_gesture 1";
                    } else {
                        cmd = "settings put secure navigation_mode 0 && " +
                              "settings put secure hide_navigationbar_enable 0 && " +
                              "settings put secure navigation_gesture 0";
                    }
                    boolean ok = runShizukuCommand(cmd);
                    if (!ok) {
                        Toast.makeText(this, "Gagal mengubah navigasi via Shizuku", Toast.LENGTH_SHORT).show();
                        btn.setChecked(!isChecked);
                    }
                });

        // 4. Tombol Popup Batas Proses Latar Belakang + Indikator Aktif
        processLimitBtn = addButton(layout, "Batas Proses Latar Belakang", this::showProcessLimitDialog);
        updateProcessLimitLabel();

        // 5. Tombol Popup Tingkat Penyegaran Layar (Refresh Rate) + Indikator Aktif
        refreshRateBtn = addButton(layout, "Refresh Rate", this::showRefreshRateDialog);
        updateRefreshRateLabel();

        scroll.addView(layout);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateProcessLimitLabel();
        updateRefreshRateLabel();
        if (perfSwitch != null) {
            perfSwitch.setOnCheckedChangeListener(null);
            perfSwitch.setChecked(readSystem("performance_mode_enable") == 1);
            perfSwitch.setOnCheckedChangeListener((btn, isChecked) -> {
                if (!ensureShizukuPermission()) {
                    btn.setChecked(!isChecked);
                    return;
                }
                String val = isChecked ? "1" : "0";
                boolean ok = runShizukuCommand("settings put system performance_mode_enable " + val);
                if (!ok) {
                    Toast.makeText(this, "Gagal menjalankan perintah Shizuku", Toast.LENGTH_SHORT).show();
                    btn.setChecked(!isChecked);
                }
            });
        }
    }

    private void updateProcessLimitLabel() {
        if (processLimitBtn == null) return;
        int current = getProcessLimitViaShizuku();
        int idx = indexOfValue(PROCESS_VALUES, current);
        if (idx >= 0) {
            processLimitBtn.setText("Batas Proses: " + PROCESS_SHORT_LABELS[idx]);
        } else {
            processLimitBtn.setText("Batas Proses Latar Belakang");
        }
    }

    private void updateRefreshRateLabel() {
        if (refreshRateBtn == null) return;
        int current = readSecure("coloros_screen_refresh_rate");
        int idx = indexOfValue(REFRESH_VALUES, current);
        if (idx >= 0) {
            refreshRateBtn.setText("Refresh Rate: " + REFRESH_SHORT_LABELS[idx]);
        } else {
            refreshRateBtn.setText("Refresh Rate");
        }
    }

    private void showProcessLimitDialog() {
        if (!ensureShizukuPermission()) {
            return;
        }
        int current = getProcessLimitViaShizuku();
        int checkedItem = indexOfValue(PROCESS_VALUES, current);

        AlertDialog.Builder builder = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        builder.setTitle("Batas Proses Latar Belakang");
        builder.setSingleChoiceItems(PROCESS_LABELS, checkedItem, (dialog, which) -> {
            int limit = PROCESS_VALUES[which];
            if (setProcessLimitViaShizuku(limit)) {
                Toast.makeText(this, "Berhasil: " + PROCESS_LABELS[which], Toast.LENGTH_SHORT).show();
                updateProcessLimitLabel();
                dialog.dismiss();
            } else {
                Toast.makeText(this, "Gagal mengatur batas proses", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Batal", null);
        builder.show();
    }

    private void showRefreshRateDialog() {
        if (!ensureShizukuPermission()) {
            return;
        }
        int current = readSecure("coloros_screen_refresh_rate");
        int checkedItem = indexOfValue(REFRESH_VALUES, current);

        AlertDialog.Builder builder = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        builder.setTitle("Tingkat Penyegaran Layar");
        builder.setSingleChoiceItems(REFRESH_LABELS, checkedItem, (dialog, which) -> {
            int mode = REFRESH_VALUES[which];
            String peak = (mode == 2) ? "60" : "90";
            String cmd = "settings put secure coloros_screen_refresh_rate " + mode +
                         " && settings put system peak_refresh_rate " + peak;
            if (runShizukuCommand(cmd)) {
                Toast.makeText(this, "Berhasil: " + REFRESH_LABELS[which], Toast.LENGTH_SHORT).show();
                updateRefreshRateLabel();
                dialog.dismiss();
            } else {
                Toast.makeText(this, "Gagal mengubah refresh rate", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Batal", null);
        builder.show();
    }

    private int indexOfValue(int[] array, int val) {
        for (int i = 0; i < array.length; i++) {
            if (array[i] == val) return i;
        }
        return -1;
    }

    private Object getActivityManagerViaShizuku() throws Exception {
        Class<?> smClass = Class.forName("android.os.ServiceManager");
        Method getService = smClass.getMethod("getService", String.class);
        IBinder binder = (IBinder) getService.invoke(null, "activity");
        IBinder wrapped = new ShizukuBinderWrapper(binder);

        Class<?> stubClass = Class.forName("android.app.IActivityManager$Stub");
        Method asInterface = stubClass.getMethod("asInterface", IBinder.class);
        return asInterface.invoke(null, wrapped);
    }

    private int getProcessLimitViaShizuku() {
        try {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return -99;
            }
            Object iActivityManager = getActivityManagerViaShizuku();
            Method getProcessLimit = iActivityManager.getClass().getMethod("getProcessLimit");
            return (int) getProcessLimit.invoke(iActivityManager);
        } catch (Exception e) {
            return -99;
        }
    }

    private boolean setProcessLimitViaShizuku(int limit) {
        try {
            Object iActivityManager = getActivityManagerViaShizuku();
            Method setProcessLimit = iActivityManager.getClass().getMethod("setProcessLimit", int.class);
            setProcessLimit.invoke(iActivityManager, limit);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean ensureShizukuPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                Toast.makeText(this, "Shizuku belum berjalan", Toast.LENGTH_SHORT).show();
                return false;
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(SHIZUKU_REQUEST_CODE);
                return false;
            }
            return true;
        } catch (Throwable t) {
            Toast.makeText(this, "Shizuku tidak tersedia", Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    private boolean runShizukuCommand(String command) {
        try {
            Method newProcess = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            newProcess.setAccessible(true);
            Process process = (Process) newProcess.invoke(
                    null, new String[]{"sh", "-c", command}, null, null);
            return process != null && process.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    interface ToggleListener {
        void onToggle(Switch btn, boolean isChecked);
    }

    private TextView addButton(LinearLayout parent, String label, Runnable action) {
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
        return btn;
    }

    private Switch addSimpleToggle(LinearLayout parent, String label, boolean initialState, ToggleListener listener) {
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
        return sw;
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
