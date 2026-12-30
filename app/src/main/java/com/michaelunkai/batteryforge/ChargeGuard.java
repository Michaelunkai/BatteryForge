package com.michaelunkai.batteryforge;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;

/** Guarantees full charge to 100%: defeats every Samsung charge cap.
 *  protect_battery=0 (protection OFF) is the decisive value; the rest
 *  neutralise adaptive/sleep/auto re-enabling paths. */
public final class ChargeGuard {
    private ChargeGuard() {}

    private static void put(ContentResolver cr, String key, int value) {
        try { Settings.Global.putInt(cr, key, value); } catch (Exception ignored) {}
    }

    /** Persisted periodic job, eligible only while charging: plug-in
     *  enforcement that survives reboot/process death. Idempotent. */
    public static void scheduleChargingGuard(Context ctx) {
        try {
            JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            JobInfo job = new JobInfo.Builder(1001,
                    new ComponentName(ctx, ChargeGuardJobService.class))
                    .setRequiresCharging(true)
                    .setPersisted(true)
                    .setPeriodic(15 * 60 * 1000L, 5 * 60 * 1000L)
                    .build();
            js.schedule(job);
            // One-off charging job: fires at the next plug-in, immediately.
            JobInfo nextPlug = new JobInfo.Builder(1002,
                    new ComponentName(ctx, ChargeGuardJobService.class))
                    .setRequiresCharging(true)
                    .setPersisted(true)
                    .setMinimumLatency(0)
                    .build();
            js.schedule(nextPlug);
        } catch (Exception ignored) {}
    }

    public static String ensureFullCharge(Context ctx, boolean pluggedIn) {
        ContentResolver cr = ctx.getContentResolver();
        put(cr, "protect_battery", 0);                       // Maximum/Basic/Adaptive OFF
        put(cr, "auto_on_protect_battery", 0);               // never auto re-enable
        put(cr, "battery_protection_threshold", 100);        // cap level = 100%
        put(cr, "adaptive_protection_current_switch_value", 0); // sleep-time protection OFF
        put(cr, "key_sleep_charging", 0);                    // sleep charging OFF
        put(cr, "init_protection_to_adaptive", 0);           // do not init adaptive mode
        put(cr, "dc_suggestion_adaptive_protection", 0);     // no adaptive suggestion re-arm
        put(cr, "battery_protection_default_value", 0);
        put(cr, "ltc_highsoc_threshold", 100);               // long-term-charge ceiling = 100%
        if (pluggedIn) put(cr, "low_power", 0);              // Battery Saver OFF while charging
        int protect = Settings.Global.getInt(cr, "protect_battery", -1);
        int auto = Settings.Global.getInt(cr, "auto_on_protect_battery", -1);
        int threshold = Settings.Global.getInt(cr, "battery_protection_threshold", -1);
        int adaptive = Settings.Global.getInt(cr,
                "adaptive_protection_current_switch_value", -1);
        if (protect != 0)
            throw new IllegalStateException("protect_battery=" + protect);
        return "verified protect_battery=0 auto_on_protect_battery=" + auto
                + " threshold=" + threshold + "% adaptive=" + adaptive
                + " (full charge to 100%, no 80% cap)";
    }
}
