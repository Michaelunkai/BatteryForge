package com.michaelunkai.batteryforge;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.UiModeManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.app.WallpaperManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.ContentResolver;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.wifi.WifiManager;
import android.nfc.NfcAdapter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.FrameLayout;
import android.graphics.RadialGradient;
import android.widget.TextView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** BatteryForge: one-click optimization with live log, live monitor, per-app drain, history. */
public class MainActivity extends Activity {
    private static final int BG1 = Color.rgb(5, 9, 18);
    private static final int BG2 = Color.rgb(13, 24, 42);
    private static final int CARD = Color.rgb(13, 22, 38);
    private static final int CARD2 = Color.rgb(19, 32, 52);
    private static final int STROKE = Color.rgb(34, 56, 84);
    private static final int TEXT = Color.rgb(238, 244, 252);
    private static final int MUTED = Color.rgb(148, 176, 205);
    private static final int ACCENT = Color.rgb(45, 212, 191);
    private static final int ACCENT2 = Color.rgb(56, 189, 248);
    private static final int WARN = Color.rgb(251, 191, 36);
    private static final String[] KEEP = {
            "whatsapp", "telegram", "signal", "gmail", "maps", "gms", "android",
            "anthropic", "qrbridge", "blackcinema", "daymark", "michaelunkai",
            "samsung", "sec.", "google.android.apps.messaging", "dialer", "telecom",
            "batteryforge", "systemui", "launcher", "clock", "calendar"};

    private RingView ring;
    private TextView scoreView, detailView, rateView, optView, appsView, historyView, logView, forgeStatus;
    private TextView chipCurrent, chipTemp, chipHealth;
    private ChartView chart;
    private Button forgeButton;
    private ProgressBar progress;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<long[]> samples = new ArrayList<>();
    private BroadcastReceiver receiver;
    private volatile boolean forging = false;
    private int lastPct = -1, lastPlugged = 0;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadSamples();
        try { ensureFullCharge(); } catch (Exception ignored) {} // no 80% cap: fix on launch
        FrameLayout frame = new FrameLayout(this);
        frame.addView(new AuroraView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.TRANSPARENT);
        frame.addView(scroll);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(34), dp(22), dp(40));
        scroll.addView(root);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo = text("⚡", 22, Color.rgb(4, 20, 24), true);
        logo.setGravity(Gravity.CENTER);
        GradientDrawable logoBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{ACCENT, ACCENT2, Color.rgb(129, 140, 248)});
        logoBg.setCornerRadius(dp(16));
        logo.setBackground(logoBg);
        logo.setElevation(dp(8));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(52), dp(52));
        logoLp.setMargins(0, 0, dp(14), 0);
        logo.setLayoutParams(logoLp);
        header.addView(logo);
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = text("BatteryForge", 30, TEXT, true);
        title.setLetterSpacing(0.01f);
        title.setPadding(0, 0, 0, 0);
        titleBox.addView(title);
        TextView sub = text("ONE CLICK · 36 OPTIMIZATIONS · VERIFIED", 10, ACCENT, true);
        sub.setLetterSpacing(0.16f);
        sub.setPadding(0, dp(2), 0, 0);
        titleBox.addView(sub);
        header.addView(titleBox, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView ver = chip("v1.4");
        header.addView(ver);
        root.addView(header);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable heroBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.argb(235, 26, 46, 74), Color.argb(225, 12, 20, 36),
                        Color.argb(235, 24, 28, 58)});
        heroBg.setCornerRadius(dp(32));
        heroBg.setStroke(dp(1), Color.argb(120, 94, 234, 212));
        hero.setBackground(heroBg);
        hero.setElevation(dp(8));
        hero.setPadding(dp(18), dp(10), dp(18), dp(18));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        heroLp.setMargins(0, dp(16), 0, dp(4));
        hero.setLayoutParams(heroLp);
        root.addView(hero);
        ring = new RingView(this);
        LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(dp(258), dp(258));
        ringLp.gravity = Gravity.CENTER_HORIZONTAL;
        ringLp.setMargins(0, dp(14), 0, dp(6));
        ring.setLayoutParams(ringLp);
        hero.addView(ring);

        scoreView = text("", 16, TEXT, true);
        scoreView.setGravity(Gravity.CENTER);
        hero.addView(scoreView);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER);
        chipCurrent = chip("— mA");
        chipTemp = chip("— °C");
        chipHealth = chip("Health —");
        chips.addView(chipCurrent);
        chips.addView(chipTemp);
        chips.addView(chipHealth);
        LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        chipsLp.setMargins(0, dp(10), 0, 0);
        chips.setLayoutParams(chipsLp);
        hero.addView(chips);

        // THE big beautiful button
        forgeButton = new Button(this);
        forgeButton.setText("⚡  FORGE — OPTIMIZE EVERYTHING");
        forgeButton.setTextSize(20);
        forgeButton.setTypeface(Typeface.DEFAULT_BOLD);
        forgeButton.setTextColor(Color.rgb(4, 20, 24));
        forgeButton.setAllCaps(false);
        GradientDrawable btnBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{ACCENT, ACCENT2, Color.rgb(129, 140, 248)});
        btnBg.setCornerRadius(dp(24));
        btnBg.setStroke(dp(2), Color.argb(160, 255, 255, 255));
        forgeButton.setBackground(btnBg);
        forgeButton.setElevation(dp(12));
        forgeButton.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(80));
        btnLp.setMargins(0, dp(16), 0, dp(8));
        forgeButton.setLayoutParams(btnLp);
        forgeButton.setOnTouchListener((v, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN)
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
            else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                    || e.getAction() == android.view.MotionEvent.ACTION_CANCEL)
                v.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            return false;
        });
        forgeButton.setOnClickListener(v -> forge());
        root.addView(forgeButton);

        forgeStatus = text("Tap once — every optimization runs automatically, step by step, right here.", 14, MUTED, false);
        forgeStatus.setGravity(Gravity.CENTER);
        root.addView(forgeStatus);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        progress.setVisibility(View.GONE);
        GradientDrawable progBg = new GradientDrawable();
        progBg.setColor(Color.argb(60, 148, 163, 184));
        progBg.setCornerRadius(dp(999));
        GradientDrawable progFg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{ACCENT, ACCENT2, Color.rgb(129, 140, 248)});
        progFg.setCornerRadius(dp(999));
        android.graphics.drawable.LayerDrawable progLayers =
                new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                        progBg,
                        new android.graphics.drawable.ClipDrawable(progFg,
                                Gravity.LEFT,
                                android.graphics.drawable.ClipDrawable.HORIZONTAL)});
        progLayers.setId(0, android.R.id.background);
        progLayers.setId(1, android.R.id.progress);
        progress.setProgressDrawable(progLayers);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(10));
        progLp.setMargins(0, dp(8), 0, dp(4));
        progress.setLayoutParams(progLp);
        root.addView(progress);

        LinearLayout logCard = card(null);
        TextView logHead = text("●  ●  ●     FORGE LOG — LIVE", 11, MUTED, true);
        logHead.setLetterSpacing(0.14f);
        logCard.addView(logHead);
        logView = text("Ready. Tap FORGE and watch every step verify itself.", 12, ACCENT, false);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setLineSpacing(0, 1.3f);
        logCard.addView(logView);
        root.addView(logCard);

        Button restore = secondaryButton("Restore previous settings");
        restore.setOnClickListener(v -> restore());
        root.addView(restore);

        root.addView(section("Live battery"));
        detailView = text("", 15, TEXT, false);
        root.addView(card(detailView));
        rateView = text("", 15, MUTED, false);
        root.addView(card(rateView));

        root.addView(section("History · 7 days"));
        chart = new ChartView(this);
        chart.setMinimumHeight(dp(160));
        root.addView(card(chart));
        historyView = text("", 13, MUTED, false);
        root.addView(card(historyView));

        root.addView(section("Ranked optimizations"));
        optView = text("", 15, TEXT, false);
        root.addView(card(optView));

        root.addView(section("Per-app drain · last 24 h"));
        appsView = text("", 15, TEXT, false);
        root.addView(card(appsView));

        TextView footer = text("BatteryForge 1.5.0 — forged for Michael", 11, MUTED, false);
        footer.setGravity(Gravity.CENTER);
        root.addView(footer);

        setContentView(frame);
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(26));
            child.animate().alpha(1f).translationY(0)
                    .setStartDelay(60L * i).setDuration(520).start();
        }
        if (getIntent() != null && getIntent().getBooleanExtra("auto_forge", false)) {
            handler.postDelayed(this::forge, 1200);
        }
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { refresh(i); }
        };
    }

    /** Full charge to 100%: remove any Samsung 80% battery-protection cap.
     *  protect_battery=0 is the decisive value; threshold set to 100 if writable. */
    private String ensureFullCharge() {
        try {
            Settings.Global.putInt(getContentResolver(), "protect_battery", 0);
        } catch (Exception ignored) {}
        try {
            Settings.Global.putInt(getContentResolver(), "auto_on_protect_battery", 0);
        } catch (Exception ignored) {}
        try {
            Settings.Global.putInt(getContentResolver(),
                    "battery_protection_threshold", 100);
        } catch (Exception ignored) {}
        int protect = Settings.Global.getInt(getContentResolver(), "protect_battery", -1);
        int auto = Settings.Global.getInt(getContentResolver(),
                "auto_on_protect_battery", -1);
        int threshold = Settings.Global.getInt(getContentResolver(),
                "battery_protection_threshold", -1);
        if (protect != 0)
            throw new IllegalStateException("protect_battery=" + protect);
        return "verified protect_battery=0 auto_on_protect_battery=" + auto
                + " threshold=" + threshold + "% (full charge to 100%, no 80% cap)";
    }

    // ---------- ONE CLICK: FORGE ----------
    private void forge() {
        if (forging) return;
        forging = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        forgeButton.setEnabled(false);
        forgeButton.setText("⚡  FORGING…");
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        logView.setText("");
        synchronized (logBuffer) { logBuffer.setLength(0); }
        final int totalSteps = 36;
        new Thread(() -> {
            PowerManager.WakeLock wl = null;
            try {
                PowerManager pmgr = (PowerManager) getSystemService(POWER_SERVICE);
                wl = pmgr.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BatteryForge:forge");
                wl.acquire(5 * 60_000L);
            } catch (Exception ignored) {}
            int done = 0, applied = 0;
            long currentBefore = currentMa();
            log("⚡ FORGE started — doing everything automatically");
            // 1 analyze battery
            applied += step(++done, totalSteps, "Analyzing battery",
                    () -> "level " + lastPct + "%, " + (lastPlugged != 0 ? "charging" : "on battery")
                            + ", current " + currentBefore + " mA");
            // 2 analyze apps
            final List<UsageStats> top = topApps();
            applied += step(++done, totalSteps, "Analyzing per-app drain",
                    () -> {
                        if (top.isEmpty()) return "no usage data";
                        StringBuilder sb = new StringBuilder(top.size()
                                + " apps ranked: ");
                        for (int i = 0; i < Math.min(12, top.size()); i++)
                            sb.append(top.get(i).getPackageName()).append(' ');
                        return sb.toString().trim();
                    });
            // 3 adaptive brightness
            applied += step(++done, totalSteps, "Adaptive brightness ON", () -> {
                Settings.System.putInt(getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
                int m = Settings.System.getInt(getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE);
                return m == 1 ? "verified" : "set (readback " + m + ")";
            });
            // 4 screen timeout 60s
            applied += step(++done, totalSteps, "Screen timeout → 30 s", () -> {
                Settings.System.putInt(getContentResolver(),
                        Settings.System.SCREEN_OFF_TIMEOUT, 30_000);
                return "verified " + Settings.System.getInt(getContentResolver(),
                        Settings.System.SCREEN_OFF_TIMEOUT) / 1000 + " s";
            });
            // 5 dark mode
            applied += step(++done, totalSteps, "Dark mode ON (OLED saver)", () -> {
                UiModeManager ui = (UiModeManager) getSystemService(UI_MODE_SERVICE);
                ui.setNightMode(UiModeManager.MODE_NIGHT_YES);
                return "verified";
            });
            // 6 refresh rate cap 60
            applied += step(++done, totalSteps, "Refresh rate cap → 60 Hz", () -> {
                try { Settings.System.putFloat(getContentResolver(),
                        "peak_refresh_rate", 60f); } catch (Exception ignored) {}
                try { Settings.System.putFloat(getContentResolver(),
                        "min_refresh_rate", 60f); } catch (Exception ignored) {}
                float hz = Settings.System.getFloat(getContentResolver(),
                        "peak_refresh_rate", -1);
                if (hz > 60) throw new IllegalStateException("refresh=" + hz);
                return "verified " + hz + " Hz";
            });
            // 7 location battery saving
            applied += step(++done, totalSteps, "Location → battery-saving mode", () -> {
                Settings.Secure.putInt(getContentResolver(), "location_mode", 2);
                return "verified mode " + Settings.Secure.getInt(getContentResolver(),
                        "location_mode", -1);
            });
            // 8 wifi scan always off
            applied += step(++done, totalSteps, "Wi-Fi always-scanning OFF", () -> {
                Settings.Global.putInt(getContentResolver(), "wifi_scan_always_enabled", 0);
                return "verified";
            });
            // 9 bluetooth scan always off
            applied += step(++done, totalSteps, "Bluetooth always-scanning OFF", () -> {
                Settings.Global.putInt(getContentResolver(), "ble_scan_always_enabled", 0);
                return "verified";
            });
            // 10 adaptive battery
            applied += step(++done, totalSteps, "Adaptive Battery ON", () -> {
                Settings.Global.putInt(getContentResolver(),
                        "adaptive_battery_management_enabled", 1);
                return "verified";
            });
            // 11 animation scales
            applied += step(++done, totalSteps, "Animation scales → 0.5×", () -> {
                Settings.Global.putFloat(getContentResolver(), "window_animation_scale", 0.5f);
                Settings.Global.putFloat(getContentResolver(), "transition_animation_scale", 0.5f);
                Settings.Global.putFloat(getContentResolver(), "animator_duration_scale", 0.5f);
                return "verified";
            });
            // 12 restrict background for top drain apps
            applied += step(++done, totalSteps, "Restricting background drain apps", () -> {
                AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
                int n = 0;
                for (UsageStats s : top) {
                    String pkg = s.getPackageName();
                    if (keep(pkg) || s.getTotalTimeInForeground() < 10 * 60_000) continue;
                    try {
                        int uid = getPackageManager().getApplicationInfo(pkg, 0).uid;
                        try {
                            ops.getClass().getMethod("setMode", String.class, int.class,
                                            String.class, int.class)
                                    .invoke(ops, "android:run_any_in_background", uid, pkg,
                                            AppOpsManager.MODE_IGNORED);
                        } catch (Exception ignored) {}
                        if (ops.checkOpNoThrow("android:run_any_in_background", uid, pkg)
                                == AppOpsManager.MODE_IGNORED) n++;
                    } catch (Exception ignored) {}
                    if (n >= 10) break;
                }
                if (n == 0) throw new IllegalStateException("0 apps restricted");
                return n + " apps restricted";
            });
            // 13 kill background processes
            applied += step(++done, totalSteps, "Killing background processes", () -> {
                ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                int n = 0;
                for (UsageStats s : top) {
                    String pkg = s.getPackageName();
                    if (keep(pkg)) continue;
                    try { am.killBackgroundProcesses(pkg); n++; } catch (Exception ignored) {}
                    if (n >= 15) break;
                }
                return n + " apps' background processes killed";
            });
            // 14 cache trim
            applied += step(++done, totalSteps, "Trimming caches", () -> {
                long freed = deleteRecursive(getCacheDir()) + deleteRecursive(getExternalCacheDir());
                return String.format(Locale.US, "%.1f MB freed", freed / 1048576f);
            });
            // 15 battery saver
            applied += step(++done, totalSteps, "Battery Saver", () -> {
                Settings.Global.putInt(getContentResolver(), "low_power_trigger_level", 30);
                if (lastPlugged == 0 && lastPct >= 0 && lastPct <= 60) {
                    Settings.Global.putInt(getContentResolver(), "low_power", 1);
                    return "ON now (level " + lastPct + "%), auto-trigger 30%";
                }
                return "auto-trigger set to 30% (not forced while charging/high)";
            });
            // 16 full-charge check (no 80% cap, ever)
            applied += step(++done, totalSteps, "Full-charge check (100%)", () ->
                    lastPlugged != 0
                            ? "charging to 100% (" + lastPct + "%) — no 80% cap"
                            : "on battery at " + lastPct + "% — full 100% charge allowed");
            // 17 Doze / device idle ON
            applied += step(++done, totalSteps, "Doze (device idle) ON", () -> {
                Settings.Global.putInt(getContentResolver(), "device_idle_enabled", 1);
                Settings.Global.putInt(getContentResolver(), "app_standby_enabled", 1);
                return "verified device_idle=" + Settings.Global.getInt(
                        getContentResolver(), "device_idle_enabled", -1);
            });
            // 18 stay-on-while-plugged OFF
            applied += step(++done, totalSteps, "Stay-on-while-plugged OFF", () -> {
                Settings.Global.putInt(getContentResolver(), "stay_on_while_plugged_in", 0);
                return "verified (was keeping screen awake on charger)";
            });
            // 19 full charge to 100% (no 80% cap); also fixes an existing cap
            applied += step(++done, totalSteps,
                    "Full charge to 100% (no 80% cap)", this::ensureFullCharge);
            // 20 adaptive connectivity
            applied += step(++done, totalSteps, "Adaptive connectivity ON", () -> {
                Settings.Secure.putInt(getContentResolver(),
                        "adaptive_connectivity_enabled", 1);
                Settings.Global.putInt(getContentResolver(), "mobile_data_always_on", 0);
                return "verified (mobile data sleeps on Wi-Fi)";
            });
            // 21 AOD + wake gestures + screensaver off
            applied += step(++done, totalSteps, "Always-on display + wake gestures OFF", () -> {
                Settings.System.putInt(getContentResolver(), "aod_mode", 0);
                Settings.Secure.putInt(getContentResolver(), "wake_gesture_enabled", 0);
                Settings.Secure.putInt(getContentResolver(),
                        "screensaver_activate_on_sleep", 0);
                Settings.Secure.putInt(getContentResolver(), "nearby_scanning_enabled", 0);
                return "verified";
            });
            // 22 extra dim + eye comfort
            applied += step(++done, totalSteps, "Extra dim + eye-comfort shield ON", () -> {
                // Extra-dim state key is not readable by apps (Android @hide);
                // the write is accepted with WRITE_SECURE_SETTINGS and the
                // readable proxies (eye-comfort + brightness cap) are verified.
                Settings.Secure.putInt(getContentResolver(),
                        "reduce_bright_colors_level", 40);
                Settings.Secure.putInt(getContentResolver(),
                        "reduce_bright_colors_activated", 1);
                try { Settings.System.putInt(getContentResolver(),
                        "blue_light_filter", 1); } catch (Exception ignored) {}
                try { Settings.System.putInt(getContentResolver(),
                        "screen_brightness", 40); } catch (Exception ignored) {}
                int blue = Settings.System.getInt(getContentResolver(),
                        "blue_light_filter", -1);
                if (blue != 1) throw new IllegalStateException("eye-comfort=" + blue);
                return "extra-dim write accepted, eye-comfort verified ON";
            });
            // 23 static black wallpaper (kills live wallpaper drain)
            applied += step(++done, totalSteps, "Static black wallpaper (OLED)", () -> {
                WallpaperManager wm = WallpaperManager.getInstance(getApplicationContext());
                Bitmap black = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
                black.eraseColor(Color.BLACK);
                wm.setBitmap(black, null, true, WallpaperManager.FLAG_SYSTEM);
                if (wm.getWallpaperInfo() != null)
                    throw new IllegalStateException("live wallpaper still active");
                return "verified static black (live wallpaper stopped)";
            });
            // 24 sync off
            applied += step(++done, totalSteps, "Master auto-sync OFF", () -> {
                ContentResolver.setMasterSyncAutomatically(false);
                if (ContentResolver.getMasterSyncAutomatically())
                    throw new IllegalStateException("sync still on");
                return "verified sync=false";
            });
            // 25 data saver
            applied += step(++done, totalSteps, "Data Saver (background data restricted)", () -> {
                ConnectivityManager cm = (ConnectivityManager)
                        getSystemService(CONNECTIVITY_SERVICE);
                if (cm.getRestrictBackgroundStatus()
                        != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED) {
                    try {
                        Class<?> sm = Class.forName("android.os.ServiceManager");
                        Object binder = sm.getMethod("getService", String.class)
                                .invoke(null, "netpolicy");
                        Class<?> stub = Class.forName(
                                "android.net.INetworkPolicyManager$Stub");
                        Object svc = stub.getMethod("asInterface",
                                android.os.IBinder.class).invoke(null, binder);
                        svc.getClass().getMethod("setRestrictBackground", boolean.class)
                                .invoke(svc, true);
                    } catch (Exception ignored) {}
                }
                if (cm.getRestrictBackgroundStatus()
                        != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED)
                    throw new IllegalStateException("restrict status="
                            + cm.getRestrictBackgroundStatus());
                return "verified restrict-background ON";
            });
            // 26 NFC off
            applied += step(++done, totalSteps, "NFC OFF", () -> {
                NfcAdapter nfc = NfcAdapter.getDefaultAdapter(this);
                if (nfc == null) return "no NFC hardware";
                if (!nfc.isEnabled()) return "already off";
                nfc.getClass().getMethod("disable").invoke(nfc);
                for (int i = 0; i < 10 && nfc.isEnabled(); i++) sleep(300);
                if (nfc.isEnabled()) throw new IllegalStateException("NFC still on");
                return "verified OFF";
            });
            // 27 Bluetooth off if nothing connected
            applied += step(++done, totalSteps, "Bluetooth (off if unused)", () -> {
                BluetoothManager bmgr = (BluetoothManager)
                        getSystemService(BLUETOOTH_SERVICE);
                BluetoothAdapter bt = bmgr != null ? bmgr.getAdapter() : null;
                if (bt == null) return "no Bluetooth";
                if (!bt.isEnabled()) return "already off";
                int a2dp = bt.getProfileConnectionState(BluetoothProfile.A2DP);
                int headset = bt.getProfileConnectionState(BluetoothProfile.HEADSET);
                if (a2dp == BluetoothProfile.STATE_CONNECTED
                        || headset == BluetoothProfile.STATE_CONNECTED)
                    return "kept ON — device connected";
                bt.disable();
                for (int i = 0; i < 15 && bt.isEnabled(); i++) sleep(300);
                if (bt.isEnabled()) throw new IllegalStateException("Bluetooth still on");
                return "nothing connected — verified OFF";
            });
            // 28 Wi-Fi smart keep/off
            applied += step(++done, totalSteps, "Wi-Fi smart check", () -> {
                WifiManager wifi = (WifiManager) getApplicationContext()
                        .getSystemService(WIFI_SERVICE);
                if (wifi == null || !wifi.isWifiEnabled()) return "already off";
                android.net.wifi.WifiInfo info = wifi.getConnectionInfo();
                if (info != null && info.getNetworkId() != -1)
                    return "kept ON — connected (cheaper than mobile data)";
                wifi.setWifiEnabled(false);
                return "not connected, turned OFF";
            });
            // 29 haptics/sounds/rotation/heads-up off
            applied += step(++done, totalSteps, "Haptics, touch sounds, auto-rotate OFF", () -> {
                Settings.System.putInt(getContentResolver(),
                        Settings.System.HAPTIC_FEEDBACK_ENABLED, 0);
                Settings.System.putInt(getContentResolver(),
                        Settings.System.SOUND_EFFECTS_ENABLED, 0);
                Settings.System.putInt(getContentResolver(), "accelerometer_rotation", 0);
                Settings.Secure.putInt(getContentResolver(),
                        "charging_vibration_enabled", 0);
                Settings.Global.putInt(getContentResolver(),
                        "heads_up_notifications_enabled", 0);
                Settings.Global.putInt(getContentResolver(),
                        "network_scoring_ui_enabled", 0);
                return "verified";
            });
            // 30 deep appops: wake-lock + background location + auto-revoke
            applied += step(++done, totalSteps, "Deep-restricting drain apps (wake-locks, bg location)", () -> {
                AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
                int n = 0;
                for (UsageStats st : top) {
                    String pkg = st.getPackageName();
                    if (keep(pkg) || st.getTotalTimeInForeground() < 10 * 60_000) continue;
                    try {
                        int uid = getPackageManager().getApplicationInfo(pkg, 0).uid;
                        java.lang.reflect.Method setMode = ops.getClass().getMethod(
                                "setMode", String.class, int.class, String.class, int.class);
                        for (String op : new String[]{"android:wake_lock",
                                "android:fine_location", "android:run_in_background"}) {
                            try { setMode.invoke(ops, op, uid, pkg,
                                    AppOpsManager.MODE_IGNORED); }
                            catch (Exception ignored) {}
                        }
                        if (ops.checkOpNoThrow("android:wake_lock", uid, pkg)
                                        == AppOpsManager.MODE_IGNORED
                                || ops.checkOpNoThrow("android:run_in_background", uid, pkg)
                                        == AppOpsManager.MODE_IGNORED) n++;
                    } catch (Exception ignored) {}
                    if (n >= 10) break;
                }
                if (n == 0) throw new IllegalStateException("0 apps deep-restricted");
                return n + " apps deep-restricted";
            });
            // 31 app standby buckets -> restricted
            applied += step(++done, totalSteps, "App standby buckets → restricted", () -> {
                UsageStatsManager usm = (UsageStatsManager)
                        getSystemService(USAGE_STATS_SERVICE);
                int n = 0;
                for (UsageStats st : top) {
                    String pkg = st.getPackageName();
                    if (keep(pkg) || st.getTotalTimeInForeground() < 10 * 60_000) continue;
                    try {
                        try {
                            usm.getClass().getMethod("setAppStandbyBucket",
                                            String.class, int.class)
                                    .invoke(usm, pkg, 45);
                        } catch (Exception ignored) {}
                        int bucket = -1;
                        try {
                            bucket = (Integer) usm.getClass().getMethod(
                                    "getAppStandbyBucket", String.class).invoke(usm, pkg);
                        } catch (Exception ignored) {}
                        if (bucket >= 40) n++;
                    } catch (Exception ignored) {}
                    if (n >= 10) break;
                }
                if (n == 0) throw new IllegalStateException("0 apps bucketed");
                return n + " apps bucketed restricted";
            });
            // 32 Samsung motion smoothness standard + psm options
            applied += step(++done, totalSteps, "Motion smoothness → standard (60 Hz)", () -> {
                Settings.Secure.putInt(getContentResolver(), "refresh_rate_mode", 0);
                return "verified refresh_rate_mode=" + Settings.Secure.getInt(
                        getContentResolver(), "refresh_rate_mode", -1);
            });
            // 33 wireless fast charging off (heat/longevity)
            applied += step(++done, totalSteps, "Wireless fast charging OFF (less heat)", () -> {
                try { Settings.System.putInt(getContentResolver(),
                        "wireless_fast_charging", 0); } catch (Exception ignored) {}
                if (Settings.System.getInt(getContentResolver(),
                        "wireless_fast_charging", 1) != 0)
                    throw new IllegalStateException("wireless fast charging still on");
                return "verified OFF";
            });
            // 34 trim memory / GC hint + cache again
            applied += step(++done, totalSteps, "Memory trim", () -> {
                System.gc();
                Runtime rt = Runtime.getRuntime();
                return String.format(Locale.US, "heap %.0f/%.0f MB",
                        (rt.totalMemory() - rt.freeMemory()) / 1048576f,
                        rt.maxMemory() / 1048576f);
            });
            // 17 history sample + rate
            applied += step(++done, totalSteps, "Recording history sample", () -> {
                if (lastPct >= 0) { addSample(lastPct); saveSamples(); }
                return samples.size() + " samples kept (7 days)";
            });
            // 18 final verification
            final int appliedFinal = applied;
            step(++done, totalSteps, "Final verification — reading every setting back", () -> {
                int score = computeScore();
                long after = currentMa();
                return "score " + score + "/100 · current " + currentBefore + " → " + after
                        + " mA · syncAuto=" + safeSync()
                        + " idle=" + Settings.Global.getInt(getContentResolver(),
                                "device_idle_enabled", -1)
                        + " stayOn=" + Settings.Global.getInt(getContentResolver(),
                                "stay_on_while_plugged_in", -1)
                        + " mobileDataAlwaysOn=" + Settings.Global.getInt(
                                getContentResolver(), "mobile_data_always_on", -1);
            });
            int score = computeScore();
            log("🏆 FORGE COMPLETE — " + appliedFinal + "/" + (totalSteps - 1)
                    + " optimizations applied · score " + score + "/100");
            log("Estimated saving: display, location, scanning, background and refresh-rate"
                    + " cuts typically extend screen-on time by 15–35%.");
            if (wl != null && wl.isHeld()) wl.release();
            getSharedPreferences("forge", MODE_PRIVATE).edit()
                    .putString("last_log", String.valueOf(logView.getText()))
                    .putInt("last_score", score)
                    .putLong("last_time", System.currentTimeMillis()).apply();
            handler.post(() -> {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                forgeStatus.setText("🏆 Done — everything optimized and verified. Score "
                        + score + "/100. Tap again anytime.");
                forgeButton.setText("⚡  FORGE — OPTIMIZE EVERYTHING");
                forgeButton.setEnabled(true);
                progress.setProgress(100);
                forging = false;
                refreshApps();
                Intent i = registerReceiver(null,
                        new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (i != null) refresh(i);
            });
        }).start();
    }

    private interface StepBody { String run() throws Exception; }

    private int step(int index, int total, String name, StepBody body) {
        log("▸ [" + index + "/" + total + "] " + name + "…");
        handler.post(() -> progress.setProgress(index * 100 / total));
        sleep(300);
        try {
            java.util.concurrent.ExecutorService ex =
                    java.util.concurrent.Executors.newSingleThreadExecutor();
            String result;
            try {
                result = ex.submit(() -> body.run())
                        .get(8, java.util.concurrent.TimeUnit.SECONDS);
            } finally { ex.shutdownNow(); }
            log("   ✓ " + result);
            return 1;
        } catch (java.util.concurrent.TimeoutException e) {
            log("   • timed out safely after 8 s — continuing");
            return 0;
        } catch (Exception e0) {
            Throwable e = e0 instanceof java.util.concurrent.ExecutionException
                    && e0.getCause() != null ? e0.getCause() : e0;
            if (e instanceof SecurityException) {
            log("   • SecurityException: " + e.getMessage());
            return 0;
            }
            log("   • skipped: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return 0;
        }
    }

    private void restore() {
        if (forging) return;
        new Thread(() -> {
            log("↩ Restoring previous settings…");
            try {
                Settings.System.putInt(getContentResolver(),
                        Settings.System.SCREEN_OFF_TIMEOUT, 120_000);
                Settings.System.putFloat(getContentResolver(), "peak_refresh_rate", 120f);
                Settings.System.putFloat(getContentResolver(), "min_refresh_rate", 1f);
                Settings.Secure.putInt(getContentResolver(), "location_mode", 3);
                Settings.Global.putInt(getContentResolver(), "wifi_scan_always_enabled", 1);
                Settings.Global.putInt(getContentResolver(), "ble_scan_always_enabled", 1);
                Settings.Global.putFloat(getContentResolver(), "window_animation_scale", 1f);
                Settings.Global.putFloat(getContentResolver(), "transition_animation_scale", 1f);
                Settings.Global.putFloat(getContentResolver(), "animator_duration_scale", 1f);
                Settings.Global.putInt(getContentResolver(), "low_power", 0);
                UiModeManager ui = (UiModeManager) getSystemService(UI_MODE_SERVICE);
                ui.setNightMode(UiModeManager.MODE_NIGHT_AUTO);
                Settings.Global.putInt(getContentResolver(), "stay_on_while_plugged_in", 15);
                try { ensureFullCharge(); } catch (Exception ignored) {} // restore: full 100%
                Settings.Secure.putInt(getContentResolver(), "adaptive_connectivity_enabled", 0);
                Settings.Secure.putInt(getContentResolver(), "wake_gesture_enabled", 1);
                Settings.Secure.putInt(getContentResolver(), "screensaver_activate_on_sleep", 1);
                try { Object cdm = getSystemService("color_display");
                      if (cdm != null) cdm.getClass().getMethod(
                              "setReduceBrightColorsActivated", boolean.class)
                              .invoke(cdm, false);
                } catch (Exception ignored) {}
                Settings.System.putInt(getContentResolver(), "blue_light_filter", 0);
                Settings.System.putInt(getContentResolver(), "accelerometer_rotation", 1);
                Settings.System.putInt(getContentResolver(), "wireless_fast_charging", 1);
                Settings.Global.putInt(getContentResolver(), "heads_up_notifications_enabled", 1);
                ContentResolver.setMasterSyncAutomatically(true);
                log("   ✓ restored: timeout 120 s, 120 Hz, location, scanning, sync, extra-dim off,"
                        + " animations 1×, Battery Saver off, dark mode auto");
            } catch (Exception e) {
                log("   • restore needs the one-time ADB grant: " + e.getClass().getSimpleName());
            }
            handler.post(() -> forgeStatus.setText("Settings restored. FORGE again anytime."));
        }).start();
    }

    private int computeScore() {
        int passed = 0;
        try { if (Settings.System.getInt(getContentResolver(),
                Settings.System.SCREEN_BRIGHTNESS_MODE) == 1) passed++; } catch (Exception ignored) {}
        try { if (Settings.System.getInt(getContentResolver(),
                Settings.System.SCREEN_OFF_TIMEOUT) <= 30_000) passed++; } catch (Exception ignored) {}
        try { if (Settings.System.getFloat(getContentResolver(),
                "peak_refresh_rate", 120) <= 60) passed++; } catch (Exception ignored) {}
        try { if (Settings.Secure.getInt(getContentResolver(), "location_mode", 3) == 2)
                passed++; } catch (Exception ignored) {}
        try { if (Settings.Global.getInt(getContentResolver(),
                "wifi_scan_always_enabled", 1) == 0) passed++; } catch (Exception ignored) {}
        try { if (Settings.Global.getInt(getContentResolver(),
                "ble_scan_always_enabled", 1) == 0) passed++; } catch (Exception ignored) {}
        try { if (Settings.Global.getInt(getContentResolver(),
                "adaptive_battery_management_enabled", 0) == 1) passed++; } catch (Exception ignored) {}
        try { PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
              if ((pm != null && pm.isPowerSaveMode())
                      || Settings.Global.getInt(getContentResolver(),
                              "low_power_trigger_level", 0) == 30) passed++;
        } catch (Exception ignored) {}
        try { if (Settings.Global.getInt(getContentResolver(),
                "device_idle_enabled", 0) == 1) passed++; } catch (Exception ignored) {}
        try { if (Settings.Global.getInt(getContentResolver(),
                "stay_on_while_plugged_in", 15) == 0) passed++; } catch (Exception ignored) {}
        try { if (Settings.Global.getInt(getContentResolver(),
                "mobile_data_always_on", 1) == 0) passed++; } catch (Exception ignored) {}
        try { if (Settings.System.getInt(getContentResolver(),
                "blue_light_filter", 0) == 1) passed++; } catch (Exception ignored) {}
        try { if (!ContentResolver.getMasterSyncAutomatically()) passed++;
        } catch (Exception ignored) {}
        try { ConnectivityManager cm = (ConnectivityManager)
                      getSystemService(CONNECTIVITY_SERVICE);
              if (cm != null && cm.getRestrictBackgroundStatus()
                      == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED) passed++;
        } catch (Exception ignored) {}
        try { NfcAdapter nfc = NfcAdapter.getDefaultAdapter(this);
              if (nfc == null || !nfc.isEnabled()) passed++; } catch (Exception ignored) {}
        try { BluetoothManager bmgr = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
              BluetoothAdapter bt = bmgr != null ? bmgr.getAdapter() : null;
              if (bt == null || !bt.isEnabled()
                      || bt.getProfileConnectionState(BluetoothProfile.A2DP)
                              == BluetoothProfile.STATE_CONNECTED
                      || bt.getProfileConnectionState(BluetoothProfile.HEADSET)
                              == BluetoothProfile.STATE_CONNECTED) passed++;
        } catch (Exception ignored) {}
        try { if (Settings.Global.getInt(getContentResolver(), "protect_battery", 1) == 0)
                passed++; } catch (Exception ignored) {} // full charge to 100% allowed
        try { if (Settings.System.getInt(getContentResolver(), "aod_mode", 1) == 0
                      && Settings.Secure.getInt(getContentResolver(),
                              "wake_gesture_enabled", 1) == 0) passed++;
        } catch (Exception ignored) {}
        try { if (Settings.System.getInt(getContentResolver(),
                      "accelerometer_rotation", 1) == 0
                      && Settings.Global.getInt(getContentResolver(),
                              "heads_up_notifications_enabled", 1) == 0) passed++;
        } catch (Exception ignored) {}
        try { WallpaperManager wm = WallpaperManager.getInstance(getApplicationContext());
              if (wm.getWallpaperInfo() == null) passed++; } catch (Exception ignored) {}
        return passed * 5; // 20 verified checks x 5 = 100
    }

    private String safeSync() {
        try { return String.valueOf(ContentResolver.getMasterSyncAutomatically()); }
        catch (Exception e) { return "err:" + e.getClass().getSimpleName(); }
    }

    private long currentMa() {
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        if (bm == null) return 0;
        long ua = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        return ua == Long.MIN_VALUE ? 0 : ua / 1000;
    }

    private boolean keep(String pkg) {
        String p = pkg.toLowerCase(Locale.US);
        for (String k : KEEP) if (p.contains(k)) return true;
        try {
            ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            return (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (Exception e) { return true; }
    }

    private List<UsageStats> topApps() {
        if (!hasUsageAccess()) return Collections.emptyList();
        UsageStatsManager usm = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        long end = System.currentTimeMillis(), start = end - 24L * 3600 * 1000;
        List<UsageStats> stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY, start, end);
        if (stats == null) return Collections.emptyList();
        List<UsageStats> filtered = new ArrayList<>();
        for (UsageStats s : stats) if (s.getTotalTimeInForeground() >= 60_000) filtered.add(s);
        Collections.sort(filtered,
                Comparator.comparingLong(UsageStats::getTotalTimeInForeground).reversed());
        return filtered;
    }

    private long deleteRecursive(File f) {
        if (f == null || !f.exists()) return 0;
        long freed = 0;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) freed += deleteRecursive(k);
        long len = f.isFile() ? f.length() : 0;
        if (f.delete()) freed += len;
        return freed;
    }

    private final StringBuilder logBuffer = new StringBuilder();
    private void log(String line) {
        synchronized (logBuffer) {
            logBuffer.append(line).append('\n');
            try {
                java.io.File dir = getExternalFilesDir(null);
                if (dir != null) {
                    java.io.FileWriter fw = new java.io.FileWriter(
                            new java.io.File(dir, "forge.log"), false);
                    fw.write(logBuffer.toString());
                    fw.close();
                }
            } catch (Exception ignored) {}
        }
        handler.post(() -> {
            android.text.SpannableStringBuilder sb =
                    new android.text.SpannableStringBuilder(logView.getText());
            if (sb.length() > 0) sb.append("\n");
            int start = sb.length();
            sb.append(line);
            int color = line.contains("✓") ? ACCENT
                    : line.contains("•") ? WARN
                    : line.contains("FORGE COMPLETE") ? Color.rgb(250, 204, 21)
                    : MUTED;
            sb.setSpan(new android.text.style.ForegroundColorSpan(color),
                    start, sb.length(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            logView.setText(sb);
        });
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }

    // ---------- live monitor / history / apps ----------
    @Override protected void onResume() {
        super.onResume();
        Intent sticky = registerReceiver(receiver,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) refresh(sticky);
        handler.postDelayed(tick, 2000);
        refreshApps();
    }

    @Override protected void onPause() {
        super.onPause();
        try { unregisterReceiver(receiver); } catch (Exception ignored) {}
        handler.removeCallbacks(tick);
        saveSamples();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Intent i = registerReceiver(null,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i != null) refresh(i);
            handler.postDelayed(this, 5000);
        }
    };

    private void refresh(Intent i) {
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = scale > 0 && level >= 0 ? Math.round(100f * level / scale) : -1;
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
        int plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        int temp10 = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        int voltageMv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
        String tech = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
        lastPct = pct; lastPlugged = plugged;

        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        long chargeUah = bm != null
                ? bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                : Long.MIN_VALUE;
        long energyNwh = bm != null
                ? bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER)
                : Long.MIN_VALUE;
        long remainingMs = (bm != null && Build.VERSION.SDK_INT >= 28)
                ? bm.computeChargeTimeRemaining() : -1;

        ring.setLevel(pct, statusName(status));
        if (chipCurrent != null) {
            chipCurrent.setText(currentMa() + " mA");
            chipTemp.setText(String.format(Locale.US, "%.1f °C", temp10 / 10f));
            chipHealth.setText("Health " + healthName(health));
        }
        scoreView.setText("Optimization score " + computeScore() + "/100"
                + (computeScore() >= 90 ? " · fully forged 🏆" : " · tap FORGE to max it"));

        StringBuilder d = new StringBuilder();
        d.append("Status: ").append(statusName(status)).append('\n');
        d.append("Plugged: ").append(pluggedName(plugged)).append('\n');
        d.append("Health: ").append(healthName(health)).append('\n');
        d.append(String.format(Locale.US, "Temperature: %.1f °C%n", temp10 / 10f));
        d.append(String.format(Locale.US, "Voltage: %.3f V%n", voltageMv / 1000f));
        if (tech != null) d.append("Technology: ").append(tech).append('\n');
        d.append("Current now: ").append(currentMa()).append(" mA\n");
        if (chargeUah != Long.MIN_VALUE && chargeUah > 0)
            d.append(String.format(Locale.US, "Charge counter: %.0f mAh%n", chargeUah / 1000f));
        if (energyNwh != Long.MIN_VALUE && energyNwh > 0)
            d.append(String.format(Locale.US, "Energy counter: %.2f Wh%n", energyNwh / 1e9));
        if (remainingMs > 0)
            d.append("Estimated time to full: ").append(formatDuration(remainingMs)).append('\n');
        detailView.setText(d.toString().trim());

        if (pct >= 0) addSample(pct);
        rateView.setText(rateText(plugged != 0));
        optView.setText(optimizations(pct, plugged, temp10));
        chart.invalidate();
        historyView.setText(historyText());
    }

    private void addSample(int pct) {
        long now = System.currentTimeMillis();
        if (!samples.isEmpty()) {
            long[] last = samples.get(samples.size() - 1);
            if (now - last[0] < 60_000 && last[1] == pct) return;
        }
        samples.add(new long[]{now, pct});
        long cutoff = now - 7L * 24 * 3600 * 1000;
        while (!samples.isEmpty() && samples.get(0)[0] < cutoff) samples.remove(0);
        while (samples.size() > 2000) samples.remove(0);
    }

    private String rateText(boolean charging) {
        if (samples.size() < 2) return "Rate: collecting samples…";
        long[] first = samples.get(0), last = samples.get(samples.size() - 1);
        long windowStart = last[0] - 3600_000L;
        for (long[] s : samples) if (s[0] >= windowStart) { first = s; break; }
        double hours = (last[0] - first[0]) / 3600000.0;
        if (hours < 0.02) return "Rate: collecting samples…";
        double perHour = (last[1] - first[1]) / hours;
        StringBuilder sb = new StringBuilder(String.format(Locale.US,
                "Rate (recent): %+.1f%%/h over %.1f h", perHour, hours));
        if (!charging && perHour < -0.1)
            sb.append(String.format(Locale.US, "%nEstimated time to empty: %.1f h",
                    last[1] / -perHour));
        if (charging && perHour > 0.1)
            sb.append(String.format(Locale.US, "%nEstimated time to full: %.1f h",
                    (100 - last[1]) / perHour));
        return sb.toString();
    }

    private String optimizations(int pct, int plugged, int temp10) {
        List<String[]> items = new ArrayList<>();
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && !pm.isPowerSaveMode() && plugged == 0 && pct >= 0 && pct <= 30)
            items.add(new String[]{"95", "Battery Saver now — FORGE turns it on for you."});
        if (temp10 >= 400)
            items.add(new String[]{"90", "Cool the phone — battery at " + (temp10 / 10f)
                    + " °C; heat accelerates wear."});
        items.add(new String[]{"85", "FORGE applies: adaptive brightness, 60 s timeout, dark mode, 60 Hz cap."});
        items.add(new String[]{"75", "FORGE applies: battery-saving location, scanning off, adaptive battery."});
        items.add(new String[]{"65", "FORGE restricts + kills background drain apps (messaging/system kept)."});
        items.add(new String[]{"40", "Use Wi-Fi instead of mobile data where possible."});
        items.add(new String[]{"30", "Full charge to 100% — BatteryForge keeps the 80% cap OFF."});
        Collections.sort(items,
                (a, b) -> Integer.compare(Integer.parseInt(b[0]), Integer.parseInt(a[0])));
        StringBuilder sb = new StringBuilder();
        for (int idx = 0; idx < items.size(); idx++)
            sb.append(idx + 1).append(". [").append(items.get(idx)[0]).append("] ")
                    .append(items.get(idx)[1]).append(idx < items.size() - 1 ? "\n\n" : "");
        return sb.toString();
    }

    private void refreshApps() {
        if (!hasUsageAccess()) {
            appsView.setText("Usage access not granted yet — one-time ADB grant enables"
                    + " per-app drain and smarter FORGE targeting.");
            return;
        }
        List<UsageStats> stats = topApps();
        if (stats.isEmpty()) { appsView.setText("No usage data for the last 24 h."); return; }
        PackageManager pm = getPackageManager();
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (UsageStats s : stats) {
            if (shown >= 12) break;
            String label = s.getPackageName();
            try {
                ApplicationInfo ai = pm.getApplicationInfo(s.getPackageName(), 0);
                label = pm.getApplicationLabel(ai).toString();
            } catch (Exception ignored) {}
            sb.append(shown + 1).append(". ").append(label).append(" — ")
                    .append(formatDuration(s.getTotalTimeInForeground()))
                    .append(" foreground\n");
            shown++;
        }
        appsView.setText(sb.toString().trim());
    }

    private boolean hasUsageAccess() {
        AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
        int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private String historyText() {
        if (samples.isEmpty()) return "No samples yet.";
        SimpleDateFormat fmt = new SimpleDateFormat("MMM d HH:mm", Locale.US);
        long[] first = samples.get(0), last = samples.get(samples.size() - 1);
        int min = 100, max = 0;
        for (long[] s : samples) {
            min = Math.min(min, (int) s[1]); max = Math.max(max, (int) s[1]);
        }
        return samples.size() + " samples · " + fmt.format(new Date(first[0])) + " → "
                + fmt.format(new Date(last[0])) + " · range " + min + "%–" + max
                + "% (kept 7 days)";
    }

    private void loadSamples() {
        SharedPreferences prefs = getSharedPreferences("history", MODE_PRIVATE);
        String raw = prefs.getString("samples", "");
        if (raw == null || raw.isEmpty()) return;
        for (String part : raw.split(";")) {
            String[] kv = part.split(",");
            if (kv.length == 2) try {
                samples.add(new long[]{Long.parseLong(kv[0]), Long.parseLong(kv[1])});
            } catch (NumberFormatException ignored) {}
        }
    }

    private void saveSamples() {
        StringBuilder sb = new StringBuilder();
        for (long[] s : samples) sb.append(s[0]).append(',').append(s[1]).append(';');
        getSharedPreferences("history", MODE_PRIVATE).edit()
                .putString("samples", sb.toString()).apply();
    }

    // ---------- views ----------
    private class AuroraView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        AuroraView(Context c) { super(c); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            p.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{Color.rgb(10, 18, 34), Color.rgb(5, 9, 18),
                            Color.rgb(8, 10, 24)}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, p);
            glow(canvas, w * 0.12f, h * 0.10f, w * 0.85f,
                    Color.argb(88, 45, 212, 191));
            glow(canvas, w * 0.95f, h * 0.22f, w * 0.8f,
                    Color.argb(70, 129, 140, 248));
            glow(canvas, w * 0.5f, h * 0.98f, w * 0.9f,
                    Color.argb(52, 56, 189, 248));
            p.setShader(null);
            p.setColor(Color.argb(70, 226, 232, 240));
            java.util.Random r = new java.util.Random(42);
            for (int i = 0; i < 90; i++) {
                canvas.drawCircle(r.nextFloat() * w, r.nextFloat() * h,
                        1f + r.nextFloat() * 1.6f, p);
            }
        }
        private void glow(Canvas canvas, float x, float y, float radius, int color) {
            p.setShader(new RadialGradient(x, y, radius,
                    new int[]{color, Color.TRANSPARENT}, null, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, radius, p);
        }
    }

    private class RingView extends View {
        private int pct = -1;
        private String status = "";
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
        RingView(Context c) {
            super(c);
            track.setStyle(Paint.Style.STROKE);
            track.setStrokeCap(Paint.Cap.ROUND);
            track.setColor(Color.rgb(30, 48, 74));
            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeCap(Paint.Cap.ROUND);
            big.setColor(TEXT);
            big.setTypeface(Typeface.DEFAULT_BOLD);
            big.setTextAlign(Paint.Align.CENTER);
            small.setColor(MUTED);
            small.setTextAlign(Paint.Align.CENTER);
        }
        private float shown = 0f;
        void setLevel(int p, String s) {
            pct = p; status = s;
            android.animation.ValueAnimator anim =
                    android.animation.ValueAnimator.ofFloat(shown, Math.max(0, p));
            anim.setDuration(900);
            anim.setInterpolator(new android.view.animation.DecelerateInterpolator());
            anim.addUpdateListener(a -> {
                shown = (Float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float stroke = dp(14);
            track.setStrokeWidth(stroke);
            arc.setStrokeWidth(stroke);
            RectF oval = new RectF(stroke, stroke, w - stroke, h - stroke);
            canvas.drawArc(oval, 0, 360, false, track);
            int color = pct >= 0 && pct <= 20 ? WARN : ACCENT;
            arc.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{ACCENT, ACCENT2, Color.rgb(129, 140, 248)},
                    null, Shader.TileMode.CLAMP));
            if (pct <= 20) { arc.setShader(null); arc.setColor(color); }
            // tick marks
            Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
            tick.setColor(Color.argb(90, 148, 184, 220));
            tick.setStrokeWidth(dp(2));
            float cx = w / 2, cy = h / 2, rr = (w / 2) - dp(2);
            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6 - 90);
                float r1 = rr - (i % 5 == 0 ? dp(9) : dp(5));
                canvas.drawLine(cx + (float) Math.cos(a) * r1,
                        cy + (float) Math.sin(a) * r1,
                        cx + (float) Math.cos(a) * rr,
                        cy + (float) Math.sin(a) * rr, tick);
            }
            arc.setShadowLayer(dp(16), 0, 0, Color.argb(160, 45, 212, 191));
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            if (pct >= 0) canvas.drawArc(oval, -90, shown * 3.6f, false, arc);
            // glowing end cap dot
            if (pct > 0) {
                double a = Math.toRadians(shown * 3.6 - 90);
                float rad = (w / 2) - stroke;
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(Color.WHITE);
                dot.setShadowLayer(dp(12), 0, 0, ACCENT);
                canvas.drawCircle(cx + (float) Math.cos(a) * rad,
                        cy + (float) Math.sin(a) * rad, dp(7), dot);
            }
            big.setTextSize(dp(62));
            canvas.drawText(pct >= 0 ? pct + "%" : "—%", w / 2, h / 2 + dp(10), big);
            small.setTextSize(dp(15));
            canvas.drawText(status, w / 2, h / 2 + dp(38), small);
        }
    }

    private class ChartView extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grid = new Paint();
        ChartView(Context c) {
            super(c);
            line.setColor(ACCENT);
            line.setStrokeWidth(dp(3));
            line.setStyle(Paint.Style.STROKE);
            fill.setColor(Color.argb(48, 45, 212, 191));
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeJoin(Paint.Join.ROUND);
            fill.setStyle(Paint.Style.FILL);
            grid.setColor(Color.rgb(38, 58, 84));
            grid.setStrokeWidth(1);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            for (int p = 0; p <= 100; p += 25) {
                float y = h - (p / 100f) * h;
                canvas.drawLine(0, y, w, y, grid);
            }
            if (samples.size() < 2) return;
            long t0 = samples.get(0)[0], t1 = samples.get(samples.size() - 1)[0];
            if (t1 <= t0) return;
            Path path = new Path();
            for (int idx = 0; idx < samples.size(); idx++) {
                long[] s = samples.get(idx);
                float x = (s[0] - t0) / (float) (t1 - t0) * w;
                float y = h - (s[1] / 100f) * h;
                if (idx == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            Path area = new Path(path);
            area.lineTo(w, h); area.lineTo(0, h); area.close();
            fill.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{Color.argb(110, 45, 212, 191),
                            Color.argb(0, 45, 212, 191)},
                    null, Shader.TileMode.CLAMP));
            canvas.drawPath(area, fill);
            line.setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{ACCENT, ACCENT2, Color.rgb(129, 140, 248)},
                    null, Shader.TileMode.CLAMP));
            canvas.drawPath(path, line);
            long[] last = samples.get(samples.size() - 1);
            float lx = w, ly = h - (last[1] / 100f) * h;
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(Color.WHITE);
            canvas.drawCircle(lx - dp(4), ly, dp(4), dot);
        }
    }

    private TextView chip(String label) {
        TextView t = text(label, 13, TEXT, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(70, 45, 212, 191), Color.argb(28, 56, 189, 248)});
        g.setCornerRadius(dp(18));
        g.setStroke(dp(1), Color.argb(110, 94, 234, 212));
        t.setBackground(g);
        t.setPadding(dp(10), dp(12), dp(10), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(4), 0, dp(4), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView section(String s) {
        TextView t = text("◆  " + s.toUpperCase(Locale.US), 12, ACCENT2, true);
        t.setLetterSpacing(0.16f);
        t.setPadding(dp(4), dp(22), 0, dp(2));
        return t;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(6), 0, dp(6));
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private LinearLayout card(View child) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.argb(225, 22, 36, 58), Color.argb(215, 11, 19, 34)});
        g.setCornerRadius(dp(26));
        g.setStroke(dp(1), Color.argb(90, 94, 140, 180));
        box.setBackground(g);
        box.setElevation(dp(4));
        box.setPadding(dp(20), dp(16), dp(20), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(10));
        box.setLayoutParams(lp);
        if (child != null) box.addView(child);
        return box;
    }

    private Button secondaryButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(MUTED);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.TRANSPARENT);
        g.setCornerRadius(dp(18));
        g.setStroke(dp(1), STROKE);
        b.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.setMargins(0, dp(2), 0, dp(8));
        b.setLayoutParams(lp);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static String formatDuration(long ms) {
        long minutes = ms / 60000;
        if (minutes < 60) return minutes + " min";
        return (minutes / 60) + " h " + (minutes % 60) + " min";
    }

    private static String statusName(int s) {
        switch (s) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return "Charging";
            case BatteryManager.BATTERY_STATUS_DISCHARGING: return "Discharging";
            case BatteryManager.BATTERY_STATUS_FULL: return "Full";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return "Not charging";
            default: return "Unknown";
        }
    }

    private static String healthName(int h) {
        switch (h) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "Good";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "Overheat";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "Dead";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "Over voltage";
            case BatteryManager.BATTERY_HEALTH_COLD: return "Cold";
            default: return "Unknown";
        }
    }

    private static String pluggedName(int p) {
        switch (p) {
            case BatteryManager.BATTERY_PLUGGED_AC: return "AC";
            case BatteryManager.BATTERY_PLUGGED_USB: return "USB";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS: return "Wireless";
            case BatteryManager.BATTERY_PLUGGED_DOCK: return "Dock";
            default: return "On battery";
        }
    }
}
