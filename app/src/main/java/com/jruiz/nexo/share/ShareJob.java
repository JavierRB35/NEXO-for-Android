package com.jruiz.nexo.share;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.util.Log;

/** Con Nexo cerrado, Android revisa las citas compartidas cuando lo permite (15 minutos o más). */
public final class ShareJob extends JobService {
    static final int PERIODIC_JOB_ID=7370;
    static final int CHANGE_JOB_ID=7371;

    /** Sin un vínculo no hay nada que revisar y no se gasta batería. */
    static void setPeriodic(Context context,boolean enabled){
        JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if(jobs==null)return;
        if(!enabled){jobs.cancel(PERIODIC_JOB_ID);jobs.cancel(CHANGE_JOB_ID);return;}
        if(jobs.getPendingJob(PERIODIC_JOB_ID)!=null)return;
        schedule(jobs,new JobInfo.Builder(PERIODIC_JOB_ID,new ComponentName(context,ShareJob.class))
            .setPeriodic(15*60_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
    }

    /** Garantiza el envío de un cambio aunque Nexo se cierre o no haya conexión en ese momento. */
    static void scheduleChange(Context context){
        JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if(jobs==null)return;
        schedule(jobs,new JobInfo.Builder(CHANGE_JOB_ID,new ComponentName(context,ShareJob.class))
            .setMinimumLatency(25_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setBackoffCriteria(30_000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL).setPersisted(true).build());
    }

    private static void schedule(JobScheduler jobs,JobInfo job){
        try{jobs.schedule(job);}
        catch(Exception failure){Log.w("NexoShare","No se pudo programar la revisión",failure);}
    }

    @Override public boolean onStartJob(JobParameters params){
        ShareSync.runJob(this,retry->jobFinished(params,retry));
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){return true;}
}
