package com.jruiz.nexo.backup;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.util.Log;

/**
 * Garantía de Android para las copias automáticas: termina la copia local si el proceso se cerró
 * antes de tiempo y actualiza el archivo elegido (Google Drive) cuando hay conexión.
 */
public final class NexoBackupJob extends JobService {
    static final int LOCAL_JOB_ID=7360;
    static final int UPLOAD_JOB_ID=7361;

    static void scheduleLocal(Context context,long delayMs){
        schedule(context,new JobInfo.Builder(LOCAL_JOB_ID,new ComponentName(context,NexoBackupJob.class))
            .setMinimumLatency(delayMs).setOverrideDeadline(delayMs+60_000L)
            .setBackoffCriteria(60_000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL).setPersisted(true).build());
    }

    static void scheduleUpload(Context context,long delayMs,boolean needsNetwork){
        schedule(context,new JobInfo.Builder(UPLOAD_JOB_ID,new ComponentName(context,NexoBackupJob.class))
            .setMinimumLatency(delayMs)
            .setRequiredNetworkType(needsNetwork?JobInfo.NETWORK_TYPE_ANY:JobInfo.NETWORK_TYPE_NONE)
            .setBackoffCriteria(30_000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL).setPersisted(true).build());
    }

    private static void schedule(Context context,JobInfo job){
        try{
            JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if(jobs!=null)jobs.schedule(job);
        }catch(Exception failure){Log.w("NexoBackupJob","No se pudo programar la copia",failure);}
    }

    @Override public boolean onStartJob(JobParameters params){
        NexoAutoBackup.runJob(this,params.getJobId()==UPLOAD_JOB_ID,retry->jobFinished(params,retry));
        return true;
    }

    /** Android la reprograma; si la escritura ya había empezado, termina en su hilo y no se repite. */
    @Override public boolean onStopJob(JobParameters params){return true;}
}
