package com.toolbox.shortcut;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuBinderWrapper;

public class MainActivity extends Activity {

    private static final int SHIZUKU_REQUEST_CODE = 1001;
    private static final String PREFS_NAME = "shortcut_prefs";
    private static final String KEY_DNS_PRESETS = "dns_presets";

    private TextView processLimitBtn;
    private TextView refreshRateBtn;
    private TextView dnsBtn;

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

    private static class DnsPreset {
        final String name;
        final String host;
        DnsPreset(String name, String host) {
            this.name = name;
            this.host = host;
        }
    }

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

        addButton(layout, "Buka Opsi Developer", () -> {
            try {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this, "Opsi Developer belum aktif", Toast.LENGTH_SHORT).show();
            }
        });

        addButton(layout, "Mode Performa (Baterai)", this::openPerformanceMode);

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

        processLimitBtn = addButton(layout, "Batas Proses Latar Belakang", this::showProcessLimitDialog);
        updateProcessLimitLabel();

        refreshRateBtn = addButton(layout, "Refresh Rate", this::showRefreshRateDialog);
        updateRefreshRateLabel();

        dnsBtn = addButton(layout, "DNS Pribadi", this::showDnsDialog);
        updateDnsLabel();

        scroll.addView(layout);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateProcessLimitLabel();
        updateRefreshRateLabel();
        updateDnsLabel();
    }

    private void openPerformanceMode() {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName(
                    "com.coloros.oppoguardelf",
                    "com.coloros.powermanager.fuelgaue.PerformanceModeActivity"
            ));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            try {
                Intent fallback = new Intent(Intent.ACTION_POWER_USAGE_SUMMARY);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(fallback);
            } catch (Exception ex) {
                Toast.makeText(this, "Gagal membuka Baterai", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private List<DnsPreset> loadDnsPresets() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (!prefs.contains(KEY_DNS_PRESETS)) {
            List<DnsPreset> defaults = new ArrayList<>();
            defaults.add(new DnsPreset("AdGuard", "dns.adguard-dns.com"));
            defaults.add(new DnsPreset("Control D", "p2.freedns.controld.com"));
            defaults.add(new DnsPreset("Cloudflare", "one.one.one.one"));
            defaults.add(new DnsPreset("Google", "dns.google"));
            defaults.add(new DnsPreset("Quad9", "dns.quad9.net"));
            saveDnsPresets(defaults);
            return defaults;
        }
        String raw = prefs.getString(KEY_DNS_PRESETS, "");
        List<DnsPreset> list = new ArrayList<>();
        if (!raw.isEmpty()) {
            String[] lines = raw.split("\n");
            for (String line : lines) {
                String[] parts = line.split("\\|", 2);
                if (parts.length == 2 && !parts[0].trim().isEmpty() && !parts[1].trim().isEmpty()) {
                    list.add(new DnsPreset(parts[0].trim(), parts[1].trim()));
                }
            }
        }
        return list;
    }

    private void saveDnsPresets(List<DnsPreset> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            DnsPreset p = list.get(i);
            sb.append(p.name).append("|").append(p.host);
            if (i < list.size() - 1) sb.append("\n");
        }
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_DNS_PRESETS, sb.toString()).apply();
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

    private void updateDnsLabel() {
        if (dnsBtn == null) return;
        String mode = readGlobalString("private_dns_mode");
        if ("off".equals(mode)) {
            dnsBtn.setText("DNS Pribadi: Mati");
        } else if ("hostname".equals(mode)) {
            String host = readGlobalString("private_dns_specifier");
            String label = host.isEmpty() ? "Khusus" : host;
            for (DnsPreset p : loadDnsPresets()) {
                if (p.host.equalsIgnoreCase(host)) {
                    label = p.name;
                    break;
                }
            }
            dnsBtn.setText("DNS Pribadi: " + label);
        } else {
            dnsBtn.setText("DNS Pribadi: Otomatis");
        }
    }

    private void showProcessLimitDialog() {
        if (!ensureShizukuPermission()) return;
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
        if (!ensureShizukuPermission()) return;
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

    private void showDnsDialog() {
        if (!ensureShizukuPermission()) return;

        List<DnsPreset> presets = loadDnsPresets();
        String mode = readGlobalString("private_dns_mode");
        String currentHost = readGlobalString("private_dns_specifier");

        String[] items = new String[presets.size() + 3];
        items[0] = "Mati";
        items[1] = "Otomatis";
        int checkedItem = 1;
        if ("off".equals(mode)) {
            checkedItem = 0;
        }
        for (int i = 0; i < presets.size(); i++) {
            DnsPreset p = presets.get(i);
            items[i + 2] = p.name + " (" + p.host + ")";
            if ("hostname".equals(mode) && p.host.equalsIgnoreCase(currentHost)) {
                checkedItem = i + 2;
            }
        }
        items[items.length - 1] = "Ketik manual...";

        AlertDialog.Builder builder = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        builder.setTitle("DNS Pribadi");
        builder.setSingleChoiceItems(items, checkedItem, (dialog, which) -> {
            if (which == 0) {
                applyDnsMode("off", null, "Mati");
                dialog.dismiss();
            } else if (which == 1) {
                applyDnsMode("opportunistic", null, "Otomatis");
                dialog.dismiss();
            } else if (which == items.length - 1) {
                dialog.dismiss();
                showCustomDnsInputDialog();
            } else {
                DnsPreset chosen = presets.get(which - 2);
                applyDnsMode("hostname", chosen.host, chosen.name);
                dialog.dismiss();
            }
        });
        builder.setPositiveButton("+ Tambah", (d, w) -> showAddPresetDialog());
        builder.setNeutralButton("Hapus", (d, w) -> showDeletePresetDialog());
        builder.setNegativeButton("Batal", null);
        builder.show();
    }

    private void applyDnsMode(String mode, String host, String label) {
        String cmd;
        if ("hostname".equals(mode) && host != null) {
            cmd = "settings put global private_dns_specifier " + host +
                  " && settings put global private_dns_mode hostname";
        } else {
            cmd = "settings put global private_dns_mode " + mode;
        }
        if (runShizukuCommand(cmd)) {
            Toast.makeText(this, "DNS: " + label, Toast.LENGTH_SHORT).show();
            updateDnsLabel();
        } else {
            Toast.makeText(this, "Gagal mengubah DNS", Toast.LENGTH_SHORT).show();
        }
    }

    private void showCustomDnsInputDialog() {
        String currentHost = readGlobalString("private_dns_specifier");
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("contoh: dns.adguard-dns.com");
        input.setText(currentHost);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);
        input.setSingleLine(true);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(48, 24, 48, 12);
        container.addView(input);

        AlertDialog.Builder builder = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        builder.setTitle("DNS Pribadi Khusus");
        builder.setView(container);
        builder.setPositiveButton("Simpan", (dialog, which) -> {
            String host = input.getText().toString().trim().replaceAll("[^a-zA-Z0-9.\\-]", "");
            if (host.isEmpty()) {
                Toast.makeText(this, "Hostname tidak boleh kosong", Toast.LENGTH_SHORT).show();
                return;
            }
            applyDnsMode("hostname", host, host);
        });
        builder.setNegativeButton("Batal", null);
        builder.show();
    }

    private void showAddPresetDialog() {
        EditText nameInput = new EditText(this);
        nameInput.setHint("Nama (misal: NextDNS)");
        nameInput.setTextColor(Color.WHITE);
        nameInput.setHintTextColor(Color.GRAY);
        nameInput.setSingleLine(true);

        EditText hostInput = new EditText(this);
        hostInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        hostInput.setHint("Hostname (misal: abc123.dns.nextdns.io)");
        hostInput.setTextColor(Color.WHITE);
        hostInput.setHintTextColor(Color.GRAY);
        hostInput.setSingleLine(true);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(48, 24, 48, 12);
        container.addView(nameInput);
        container.addView(hostInput);

        AlertDialog.Builder builder = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        builder.setTitle("Tambah Preset DNS");
        builder.setView(container);
        builder.setPositiveButton("Simpan", (dialog, which) -> {
            String name = nameInput.getText().toString().trim().replace("|", "").replace("\n", "");
            String host = hostInput.getText().toString().trim().replaceAll("[^a-zA-Z0-9.\\-]", "");
            if (name.isEmpty() || host.isEmpty()) {
                Toast.makeText(this, "Nama dan hostname wajib diisi", Toast.LENGTH_SHORT).show();
                return;
            }
            List<DnsPreset> presets = loadDnsPresets();
            presets.add(new DnsPreset(name, host));
            saveDnsPresets(presets);
            Toast.makeText(this, "Preset ditambahkan: " + name, Toast.LENGTH_SHORT).show();
            showDnsDialog();
        });
        builder.setNegativeButton("Batal", (d, w) -> showDnsDialog());
        builder.show();
    }

    private void showDeletePresetDialog() {
        List<DnsPreset> presets = loadDnsPresets();
        if (presets.isEmpty()) {
            Toast.makeText(this, "Tidak ada preset untuk dihapus", Toast.LENGTH_SHORT).show();
            showDnsDialog();
            return;
        }
        String[] labels = new String[presets.size()];
        for (int i = 0; i < presets.size(); i++) {
            labels[i] = presets.get(i).name + " (" + presets.get(i).host + ")";
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        builder.setTitle("Pilih Preset untuk Dihapus");
        builder.setItems(labels, (dialog, which) -> {
            String removed = presets.get(which).name;
            presets.remove(which);
            saveDnsPresets(presets);
            Toast.makeText(this, "Dihapus: " + removed, Toast.LENGTH_SHORT).show();
            updateDnsLabel();
            showDnsDialog();
        });
        builder.setNegativeButton("Batal", (d, w) -> showDnsDialog());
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

    private int readSecure(String key) {
        try {
            return Settings.Secure.getInt(getContentResolver(), key, 0);
        } catch (Exception ignored) {
            return 0;
        }
    }

    private String readGlobalString(String key) {
        try {
            String val = Settings.Global.getString(getContentResolver(), key);
            return val == null ? "" : val;
        } catch (Exception ignored) {
            return "";
        }
    }
}
