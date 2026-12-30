package com.michaelunkai.batteryforge;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Re-defeats any charge cap at plug-in and at boot, so every charge
 *  can reach 100% even if something re-enabled battery protection. */
public class ChargeGuardReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        boolean plugged = Intent.ACTION_POWER_CONNECTED.equals(intent.getAction())
                || "com.michaelunkai.batteryforge.ENFORCE_FULL_CHARGE".equals(intent.getAction());
        ChargeGuard.scheduleChargingGuard(context);
        try { ChargeGuard.ensureFullCharge(context, plugged); }
        catch (Exception ignored) {}
    }
}
