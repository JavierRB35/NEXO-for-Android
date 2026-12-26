package com.jruiz.nexo.share;

import android.Manifest;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.jruiz.nexo.MainActivity;
import com.jruiz.nexo.R;
import com.jruiz.nexo.data.DatabaseHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/**
 * Decide cuándo se sincronizan las citas compartidas: al abrir Nexo, tras cada cambio, cada poco
 * tiempo mientras está abierto y, con Nexo cerrado, cuando Android lo permite.
 */
public final class ShareSync {
    /** Recibe el estado y, en «notices», lo que ha cambiado la otra persona. */
    public interface Listener { void changed(JSONObject status); }
    interface Task { String run(ShareEngine engine) throws Exception; }

    private static final String TAG="NexoShare";
    private static final String CHANNEL="nexo_shared_agenda";
    private static final long QUIET_MS=2_500L;
    private static final long OPEN_POLL_MS=30_000L;
    private static final long CODE_POLL_MS=4_000L;

    private static final ExecutorService EXECUTOR=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    /** Restaurar una copia sustituye el archivo de la base de datos: nadie puede tenerlo abierto. */
    private static final ReentrantLock DATABASE=new ReentrantLock();

    private static volatile boolean restoring;
    private static volatile Listener listener;
    private static Runnable queued,poll;

    private ShareSync(){}

    static SharedPreferences account(Context context){
        return context.getApplicationContext().getSharedPreferences("nexo_share",Context.MODE_PRIVATE);
    }
    private static boolean linked(Context context){return account(context).getBoolean("linked",false);}
    private static boolean waitingForPartner(Context context){
        return !linked(context)&&account(context).getLong("codeUntil",0)>System.currentTimeMillis();
    }

    // ── Cuándo ───────────────────────────────────────────────────────

    /** Nexo está en pantalla: revisa ahora y sigue revisando. Con {@code null} deja de hacerlo. */
    public static void visible(Context context,Listener current){
        Context app=context.getApplicationContext();
        listener=current;
        if(poll!=null)MAIN.removeCallbacks(poll);
        poll=null;
        if(current==null){
            // Lo último que se haya cambiado sale antes de que Android congele Nexo.
            if(linked(app))sync(app,ShareEngine::sendChanges);
            return;
        }
        tick(app);
    }

    private static void tick(Context app){
        if(listener==null)return;
        if(linked(app)||waitingForPartner(app))sync(app,ShareEngine::sync);
        if(poll!=null)MAIN.removeCallbacks(poll);
        poll=()->tick(app);
        MAIN.postDelayed(poll,waitingForPartner(app)?CODE_POLL_MS:OPEN_POLL_MS);
    }

    /** La base de datos ha cambiado: envía lo compartido cuando se deje de escribir. */
    public static void changed(Context context){
        Context app=context.getApplicationContext();
        if(app==null||!linked(app))return;
        if(Build.VERSION.SDK_INT>=28&&!app.getPackageName().equals(Application.getProcessName()))return;
        sendAfter(app,QUIET_MS);
    }
    private static void sendAfter(Context app,long delay){
        synchronized(MAIN){
            if(queued!=null)MAIN.removeCallbacks(queued);
            queued=()->sync(app,ShareEngine::sendChanges);
            MAIN.postDelayed(queued,delay);
        }
    }

    private interface Sync { void run(ShareEngine engine) throws Exception; }
    private static void sync(Context app,Sync kind){run(app,engine->{kind.run(engine);return "";},false,null,null);}

    static void runJob(Context context,Consumer<Boolean> finished){
        run(context.getApplicationContext(),engine->{engine.sync();return "";},false,null,finished);
    }

    // ── Restaurar una copia ──────────────────────────────────────────

    /** Espera a que termine la sincronización en curso y no deja empezar otra. Llamar fuera del hilo principal. */
    public static void beginRestore(){restoring=true;DATABASE.lock();}
    public static void endRestore(Context context){
        DATABASE.unlock();
        restoring=false;
        Context app=context.getApplicationContext();
        if(linked(app))sync(app,ShareEngine::sync);
    }

    // ── Peticiones de la pantalla ────────────────────────────────────

    public static void start(Context context,String name,Consumer<String> done){
        run(context.getApplicationContext(),engine->engine.start(name,System.currentTimeMillis()),true,error->{
            tickSoon(context);
            done.accept(error);
        },null);
    }
    public static void join(Context context,String code,String name,Consumer<String> done){
        run(context.getApplicationContext(),engine->engine.join(code,name),true,error->{tickSoon(context);done.accept(error);},null);
    }
    public static void rename(Context context,String name,Consumer<String> done){
        run(context.getApplicationContext(),engine->engine.rename(name),true,done,null);
    }
    public static void leave(Context context,Consumer<String> done){
        run(context.getApplicationContext(),engine->{engine.leave();return "";},true,done,null);
    }
    public static void recover(Context context,boolean accept,Consumer<String> done){
        run(context.getApplicationContext(),engine->{
            if(accept)return engine.recover();
            engine.declineRecovery();
            return "";
        },true,done,null);
    }
    public static void cancelCode(Context context){
        account(context).edit().remove("code").remove("codeUntil").apply();
    }
    private static void tickSoon(Context context){if(listener!=null)tick(context.getApplicationContext());}

    public static JSONObject status(Context context,DatabaseHelper db){
        SharedPreferences p=account(context);
        JSONObject out=new JSONObject();
        try{
            boolean linked=linked(context);
            ShareStore store=new ShareStore(db);
            ShareStore.Identity identity=store.identity();
            out.put("name",p.getString("name","")).put("linked",linked)
                .put("partner",identity==null?"":identity.partner)
                .put("recoverable",!linked&&identity!=null)
                .put("sharing",store.count(true)).put("received",store.count(false))
                .put("lastSync",p.getLong("lastSync",0)).put("offline",p.getBoolean("offline",false))
                .put("rejected",p.getInt("rejected",0));
            if(waitingForPartner(context)){
                String code=p.getString("code","");
                out.put("code",code).put("codeUntil",p.getLong("codeUntil",0))
                    .put("qr",ShareQr.path(code)).put("qrSize",ShareQr.size(code));
            }
        }catch(JSONException impossible){Log.w(TAG,"Estado no disponible",impossible);}
        return out;
    }
    public static JSONObject info(DatabaseHelper db,long itemId,long occurrenceAt){
        try{return new ShareStore(db).info(itemId,occurrenceAt);}catch(JSONException impossible){return new JSONObject();}
    }
    /** Devuelve "" o el motivo por el que no se puede compartir. */
    public static String share(Context context,DatabaseHelper db,long itemId,long occurrenceAt){
        try{
            if(!linked(context))return "Primero vincula Nexo con la otra persona en Ajustes.";
            String error=new ShareStore(db).share(itemId,occurrenceAt);
            if(error.isEmpty())sync(context.getApplicationContext(),ShareEngine::sync);
            return error;
        }catch(Exception failure){
            Log.w(TAG,"No se pudo compartir",failure);
            return "No se pudo compartir la cita.";
        }
    }
    public static boolean unshare(Context context,DatabaseHelper db,long itemId,long occurrenceAt){
        boolean done=new ShareStore(db).unshare(itemId,occurrenceAt);
        if(done)sync(context.getApplicationContext(),ShareEngine::sync);
        return done;
    }

    // ── Ejecución ────────────────────────────────────────────────────

    private static void run(Context app,Task task,boolean requested,Consumer<String> done,Consumer<Boolean> job){
        EXECUTOR.execute(()->{
            String error="";
            boolean retry=false,ran=false;
            JSONArray notices=new JSONArray();
            DATABASE.lock();
            DatabaseHelper db=null;
            try{
                db=new DatabaseHelper(app);
                ShareEngine engine=new ShareEngine(app,account(app),db,ShareSync::call);
                try{
                    error=task.run(engine);
                    ran=true;
                    account(app).edit().putBoolean("offline",false).putInt("rejected",engine.rejected)
                        .putLong("lastSync",System.currentTimeMillis()).apply();
                }finally{
                    // Lo ya aplicado se anuncia aunque después se haya cortado la conexión.
                    announce(app,db,engine.notices,notices);
                    if(engine.waitingUndo&&linked(app)){
                        ShareJob.scheduleChange(app);
                        sendAfter(app,ShareEngine.UNDO_MS+1_000L);
                    }
                }
            }catch(IOException offline){
                error="offline";
                retry=true;
                account(app).edit().putBoolean("offline",true).apply();
                if(job==null&&linked(app)&&!restoring)ShareJob.scheduleChange(app);
            }catch(Exception failure){
                error="failed";
                Log.w(TAG,"Error al sincronizar las citas compartidas",failure);
            }finally{
                if(db!=null)db.close();
                DATABASE.unlock();
            }
            ShareJob.setPeriodic(app,linked(app));
            String result=error;
            boolean again=retry,completed=ran;
            MAIN.post(()->{
                if(job!=null)job.accept(again);
                if(done!=null)done.accept(result);
                Listener current=listener;
                if(current!=null&&(completed||requested||notices.length()>0)){
                    JSONObject update=new JSONObject();
                    try{update.put("notices",notices);}catch(JSONException impossible){return;}
                    current.changed(update);
                }
            });
        });
    }

    private static JSONObject call(String function,JSONObject arguments) throws IOException {
        if(restoring)throw new IOException("Restaurando una copia");
        return ShareApi.call(function,arguments);
    }

    // ── Avisos ───────────────────────────────────────────────────────

    private static void announce(Context app,DatabaseHelper db,List<ShareEngine.Notice> found,JSONArray out) throws JSONException {
        boolean onScreen=listener!=null;
        int shown=0;
        for(ShareEngine.Notice n:found){
            String title=headline(n),detail=detail(db,n);
            out.put(new JSONObject().put("kind",n.kind).put("text",detail.isEmpty()?title:title+": "+detail));
            // Con Nexo abierto basta el mensaje en pantalla. Al vincularse llegan muchas de golpe.
            if(!onScreen&&shown++<5)post(app,n,title,detail);
        }
    }
    private static String headline(ShareEngine.Notice n){
        switch(n.kind){
            case ShareEngine.Notice.ADDED:return n.who+" ha compartido una cita";
            case ShareEngine.Notice.CHANGED:return n.who+" ha cambiado una cita";
            case ShareEngine.Notice.REMOVED:return n.who+" ha quitado una cita";
            case ShareEngine.Notice.LINKED:return "Nexo vinculado con "+n.who;
            default:return "Ya no compartes agenda"+(n.who.isEmpty()?"":" con "+n.who)+". Tus citas siguen aquí";
        }
    }
    private static String detail(DatabaseHelper db,ShareEngine.Notice n){
        if(n.title.isEmpty())return "";
        JSONObject item=n.itemId>0?db.getItem(n.itemId):new JSONObject();
        long due=item.optLong("dueAt");
        if(due<=0)return n.title;
        String pattern=item.optBoolean("hasTime")&&!item.optBoolean("allDay")?"EEE d MMM, HH:mm":"EEE d MMM";
        return n.title+" · "+new SimpleDateFormat(pattern,new Locale("es","ES")).format(new Date(due));
    }

    private static void post(Context app,ShareEngine.Notice n,String title,String detail){
        if(Build.VERSION.SDK_INT>=33&&app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        NotificationManager manager=(NotificationManager)app.getSystemService(Context.NOTIFICATION_SERVICE);
        if(manager==null)return;
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Citas compartidas",NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Citas que te comparten y cambios en ellas");
        manager.createNotificationChannel(channel);
        Intent open=new Intent(app,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content=PendingIntent.getActivity(app,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        int id=0x53480000|((n.kind+n.itemId+n.title).hashCode()&0xffff);
        manager.notify(id,new Notification.Builder(app,CHANNEL).setSmallIcon(R.drawable.ic_notification_nexo)
            .setContentTitle(title).setContentText(detail).setStyle(new Notification.BigTextStyle().bigText(detail))
            .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(content).build());
    }
}
