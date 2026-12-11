package com.jruiz.nexo.input;

import android.Manifest;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.Telephony;

public final class SmsWatchScheduler {
    static final int CONTENT_JOB_ID = 7350;
    static final int PERIODIC_JOB_ID = 7353;
    // Respaldo periódico: el watcher por TriggerContentUri y el escaneo al volver
    // a Nexo ya detectan los cambios al momento. Una hora basta como red de
    // seguridad y evita despertar el teléfono cada 15 minutos (batería).
    private static final long PERIOD_MS = 60L * 60L * 1000L;

    private SmsWatchScheduler() {}

    public static boolean canRun(Context context) {
        return InputHubPrefs.autoScanEnabled(context) && InputHubPrefs.smsEnabled(context) &&
                context.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    public static void schedule(Context context) {
        if (!canRun(context)) return;
        scheduleContentWatcher(context);
        schedulePeriodicFallback(context);
    }

    static void scheduleContentWatcher(Context context) {
        if (!canRun(context)) return;
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) return;
        JobInfo contentJob = new JobInfo.Builder(
                CONTENT_JOB_ID,
                new ComponentName(context, SmsWatchJob.class)
        )
                .addTriggerContentUri(new JobInfo.TriggerContentUri(
                        Telephony.Sms.CONTENT_URI,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                ))
                .setTriggerContentUpdateDelay(1200L)
                .setTriggerContentMaxDelay(5000L)
                .build();
        scheduler.schedule(contentJob);
    }

    private static void schedulePeriodicFallback(Context context) {
        if (!canRun(context)) return;
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) return;
        JobInfo periodicJob = new JobInfo.Builder(
                PERIODIC_JOB_ID,
                new ComponentName(context, SmsWatchJob.class)
        )
                .setPersisted(true)
                .setPeriodic(PERIOD_MS)
                .build();
        scheduler.schedule(periodicJob);
    }

    public static void cancel(Context context) {
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler != null) {
            scheduler.cancel(CONTENT_JOB_ID);
            scheduler.cancel(PERIODIC_JOB_ID);
        }
    }
}
