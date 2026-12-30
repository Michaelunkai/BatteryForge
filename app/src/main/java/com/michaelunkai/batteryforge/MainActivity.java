package com.michaelunkai.batteryforge;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** BatteryForge: live battery monitor, ranked optimizations, per-app usage, history. */
public class MainActivity extends Activity {
    private static final int BG = Color.rgb(11, 18, 32);
    private static final int CARD = Color.rgb(19, 30, 49);
    private static final int TEXT = Color.rgb(232, 238, 247);
    private static final int MUTED = Color.rgb(148, 163, 184);
    private static final int ACCENT = Color.rgb(45, 212, 191);
    private static final int WARN = Color.rgb(251, 191, 36);

    private TextView levelView, detailView, rateView, optView, appsView, historyView;
    private ChartView chart;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<long[]> samples = new ArrayList<>(); // [epochMs, level]
    private BroadcastReceiver receiver;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadSamples();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(32));
        scroll.addView(root);

        root.addView(text("BatteryForge", 30, TEXT, true));
        root.addView(text("Live monitor · ranked optimizations · per-app drain · history", 14, MUTED, false));

        levelView = text("—%", 64, ACCENT, true);
        levelView.setGravity(Gravity.CENTER);
        root.addView(card(levelView));
        detailView = text("", 15, TEXT, false);
        root.addView(card(detailView));
        rateView = text("", 15, MUTED, false);
        root.addView(card(rateView));

        root.addView(text("History", 20, TEXT, true));
        chart = new ChartView(this);
        chart.setMinimumHeight(dp(160));
        root.addView(card(chart));
        historyView = text("", 13, MUTED, false);
        root.addView(card(historyView));

        root.addView(text("Ranked optimizations", 20, TEXT, true));
        optView = text("", 15, TEXT, false);
        root.addView(card(optView));
        root.addView(button("Open battery settings", v ->
                startActivity(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))));
        root.addView(button("Open display settings", v ->
                startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS))));

        root.addView(text("Per-app drain (last 24 h)", 20, TEXT, true));
        appsView = text("", 15, TEXT, false);
        root.addView(card(appsView));
        root.addView(button("Grant usage access for per-app stats", v ->
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));

        setContentView(scroll);
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { refresh(i); }
        };
    }

    @Override protected void onResume() {
        super.onResume();
        Intent sticky = registerReceiver(receiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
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
            Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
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

        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        long currentUa = bm != null ? bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) : Long.MIN_VALUE;
        long chargeUah = bm != null ? bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) : Long.MIN_VALUE;
        long energyNwh = bm != null ? bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER) : Long.MIN_VALUE;
        long capacityPct = bm != null ? bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : Long.MIN_VALUE;
        long remainingMs = (bm != null && Build.VERSION.SDK_INT >= 28)
                ? bm.computeChargeTimeRemaining() : -1;

        levelView.setText(pct >= 0 ? pct + "%" : "—%");
        levelView.setTextColor(pct >= 0 && pct <= 20 && plugged == 0 ? WARN : ACCENT);

        StringBuilder d = new StringBuilder();
        d.append("Status: ").append(statusName(status)).append('\n');
        d.append("Plugged: ").append(pluggedName(plugged)).append('\n');
        d.append("Health: ").append(healthName(health)).append('\n');
        d.append(String.format(Locale.US, "Temperature: %.1f °C%n", temp10 / 10f));
        d.append(String.format(Locale.US, "Voltage: %.3f V%n", voltageMv / 1000f));
        if (tech != null) d.append("Technology: ").append(tech).append('\n');
        if (currentUa != Long.MIN_VALUE)
            d.append(String.format(Locale.US, "Current now: %.0f mA%n", currentUa / 1000f));
        if (chargeUah != Long.MIN_VALUE && chargeUah > 0)
            d.append(String.format(Locale.US, "Charge counter: %.0f mAh%n", chargeUah / 1000f));
        if (energyNwh != Long.MIN_VALUE && energyNwh > 0)
            d.append(String.format(Locale.US, "Energy counter: %.2f Wh%n", energyNwh / 1e9));
        if (capacityPct != Long.MIN_VALUE)
            d.append("Capacity property: ").append(capacityPct).append("%\n");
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
        // Use the most recent hour (or all data if shorter) for a stable rate.
        long windowStart = last[0] - 3600_000L;
        for (long[] s : samples) if (s[0] >= windowStart) { first = s; break; }
        double hours = (last[0] - first[0]) / 3600000.0;
        if (hours < 0.02) return "Rate: collecting samples…";
        double perHour = (last[1] - first[1]) / hours;
        StringBuilder sb = new StringBuilder(String.format(Locale.US,
                "Rate (recent): %+.1f%%/h over %.1f h", perHour, hours));
        if (!charging && perHour < -0.1)
            sb.append(String.format(Locale.US, "%nEstimated time to empty: %.1f h", last[1] / -perHour));
        if (charging && perHour > 0.1)
            sb.append(String.format(Locale.US, "%nEstimated time to full: %.1f h", (100 - last[1]) / perHour));
        return sb.toString();
    }

    private String optimizations(int pct, int plugged, int temp10) {
        List<String[]> items = new ArrayList<>(); // [score, text]
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && !pm.isPowerSaveMode() && plugged == 0 && pct >= 0 && pct <= 30)
            items.add(new String[]{"95", "Turn on Battery Saver now — battery is low and unplugged."});
        if (temp10 >= 400)
            items.add(new String[]{"90", "Cool the phone down — battery is at " + (temp10 / 10f) + " °C; heat accelerates wear."});
        try {
            int brightness = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
            int mode = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE);
            if (mode == Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL && brightness > 180)
                items.add(new String[]{"80", "Lower screen brightness or enable adaptive brightness — display is the top drain."});
            int timeout = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT);
            if (timeout > 120_000)
                items.add(new String[]{"70", "Shorten screen timeout (now " + (timeout / 1000) + " s) to 30–60 s."});
        } catch (Exception ignored) {}
        if (pm != null && !pm.isPowerSaveMode())
            items.add(new String[]{"60", "Schedule Battery Saver to turn on automatically at 20–30%."});
        items.add(new String[]{"50", "Restrict background activity for rarely used apps (Settings → Apps → Battery)."});
        items.add(new String[]{"40", "Use Wi-Fi instead of mobile data where possible; weak signal drains fast."});
        items.add(new String[]{"30", "Charge between roughly 20% and 80% for daily use to slow battery aging."});
        items.add(new String[]{"20", "Keep the phone cool while charging; avoid gaming/heavy loads plugged in."});
        Collections.sort(items, (a, b) -> Integer.compare(Integer.parseInt(b[0]), Integer.parseInt(a[0])));
        StringBuilder sb = new StringBuilder();
        for (int idx = 0; idx < items.size(); idx++)
            sb.append(idx + 1).append(". [").append(items.get(idx)[0]).append("] ")
              .append(items.get(idx)[1]).append(idx < items.size() - 1 ? "\n\n" : "");
        return sb.toString();
    }

    private void refreshApps() {
        if (!hasUsageAccess()) {
            appsView.setText("Usage access not granted yet. Tap the button below and allow BatteryForge — "
                    + "then the top foreground apps of the last 24 h (the best per-app drain proxy Android "
                    + "exposes without root) will appear here.");
            return;
        }
        UsageStatsManager usm = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        long end = System.currentTimeMillis(), start = end - 24L * 3600 * 1000;
        List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end);
        if (stats == null || stats.isEmpty()) { appsView.setText("No usage data for the last 24 h."); return; }
        Collections.sort(stats, Comparator.comparingLong(UsageStats::getTotalTimeInForeground).reversed());
        PackageManager pm = getPackageManager();
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (UsageStats s : stats) {
            if (s.getTotalTimeInForeground() < 60_000 || shown >= 12) continue;
            String label = s.getPackageName();
            try {
                ApplicationInfo ai = pm.getApplicationInfo(s.getPackageName(), 0);
                label = pm.getApplicationLabel(ai).toString();
            } catch (Exception ignored) {}
            sb.append(shown + 1).append(". ").append(label).append(" — ")
              .append(formatDuration(s.getTotalTimeInForeground())).append(" foreground\n");
            shown++;
        }
        appsView.setText(shown == 0 ? "No app used over a minute in the last 24 h." : sb.toString().trim());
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
        for (long[] s : samples) { min = Math.min(min, (int) s[1]); max = Math.max(max, (int) s[1]); }
        return samples.size() + " samples · " + fmt.format(new Date(first[0])) + " → "
                + fmt.format(new Date(last[0])) + " · range " + min + "%–" + max + "% (kept 7 days)";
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
        getSharedPreferences("history", MODE_PRIVATE).edit().putString("samples", sb.toString()).apply();
    }

    private class ChartView extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grid = new Paint();
        ChartView(Context c) {
            super(c);
            line.setColor(ACCENT); line.setStrokeWidth(dp(3)); line.setStyle(Paint.Style.STROKE);
            grid.setColor(Color.rgb(51, 65, 85)); grid.setStrokeWidth(1);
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
            canvas.drawPath(path, line);
        }
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(6), 0, dp(6));
        return t;
    }

    private LinearLayout card(View child) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(CARD);
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(10));
        box.setLayoutParams(lp);
        box.addView(child);
        return box;
    }

    private Button button(String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(8));
        b.setLayoutParams(lp);
        return b;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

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
