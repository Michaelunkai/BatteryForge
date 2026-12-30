package com.michaelunkai.batteryforge;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Runs whenever the phone is charging (JobScheduler charging constraint):
 *  re-defeats any charge cap so charging can always reach 100%. */
public class ChargeGuardJobService extends JobService {
    @Override public boolean onStartJob(JobParameters params) {
        try { ChargeGuard.ensureFullCharge(this, true); }
        catch (Exception ignored) {}
        return false;
    }
    @Override public boolean onStopJob(JobParameters params) { return false; }
}
