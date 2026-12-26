package com.jruiz.nexo.backup;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.FileObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import com.jruiz.nexo.data.DatabaseHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Copia automática en dos pasos tras cada cambio en la base de datos:
 * 1) una versión nueva y verificada en el almacenamiento privado, con historial;
 * 2) la misma copia sobre el único documento elegido por el usuario (por ejemplo en Google Drive).
 * Todas las escrituras van en serie, las valida NexoBackupManager y nunca incluyen credenciales.
 */
public final class NexoAutoBackup {
    public enum Result { SAVED, UNCHANGED, RESTORING, DESTINATION_CHANGED, LOCAL_ONLY, WAITING_NETWORK }
    public interface Callback { void finished(Result result,JSONObject details,String error); }

    private static final String TAG="NexoAutoBackup";
    private static final String PREFS="nexo_backup";
    private static final String LOCAL_DIR="auto_backups";
    private static final String LOCAL_PREFIX="Nexo_";
    private static final String LOCAL_SUFFIX=".nexo";
    private static final long MAX_LOCAL_BYTES=200L*1024*1024;

    /** Pausa tras el último cambio, para agrupar lo que se escribe seguido. */
    private static final long QUIET_MS=3_000L;
    private static final long MAX_QUIET_MS=60_000L;
    private static final long MAX_WAIT_MS=15_000L;
    private static final long UPLOAD_DELAY_MS=15_000L;
    private static final long UPLOAD_MAX_WAIT_MS=60_000L;
    private static final long SAFETY_JOB_MS=20_000L;

    /** Por debajo de este tamaño no se sospecha de una pérdida de datos. */
    private static final int SHRINK_MIN_RECORDS=20;

    private static final ExecutorService EXECUTOR=Executors.newSingleThreadExecutor();
    private static final AtomicInteger PENDING=new AtomicInteger();
    private static final AtomicBoolean RESTORING=new AtomicBoolean();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final Object LOCK=new Object();

    private static FileObserver observer; // Android deja de avisar si se libera la referencia.
    private static Runnable queued;
    private static long dirtySince;
    private static long uploadSince;
    private static int identicalRuns;
    private static boolean leftoversCleaned;
    private static volatile boolean visible;
    private static volatile Runnable listener;

    private NexoAutoBackup(){}
    private static SharedPreferences prefs(Context context){
        return context.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE);
    }
    public static boolean configured(Context context){return !prefs(context).getString("uri","").isEmpty();}
    public static boolean isRunning(){return PENDING.get()>0;}
    public static void setRestoring(boolean restoring){RESTORING.set(restoring);}
    public static String lastError(Context context){return prefs(context).getString("error","");}
    public static int failureCount(Context context){return prefs(context).getInt("failures",0);}
    public static void restored(Context context){
        prefs(context).edit().remove("localFingerprint").remove("localHash").remove("cloudHash").remove("cloudRecords")
            .putLong("lastExportAt",0).putString("error","").putInt("failures",0).apply();
    }

    // ── Detección de cambios ─────────────────────────────────────────

    /** Vigila el archivo SQLite: cubre cualquier escritura, también las de avisos y trabajos en segundo plano. */
    public static void watch(Context context){
        Context app=context.getApplicationContext();
        if(app==null)return;
        synchronized(LOCK){
            if(observer!=null)return;
            File database=app.getDatabasePath(DatabaseHelper.databaseName());
            File folder=database.getParentFile();
            if(folder==null||(!folder.isDirectory()&&!folder.mkdirs()))return;
            String name=database.getName(),wal=name+"-wal";
            observer=new FileObserver(folder.getPath(),FileObserver.MODIFY|FileObserver.MOVED_TO){
                @Override public void onEvent(int event,String path){
                    if(name.equals(path)||wal.equals(path))changed(app);
                }
            };
            observer.startWatching();
        }
    }

    public static void changed(Context context){
        Context app=context.getApplicationContext();
        if(RESTORING.get())return; // Al terminar la restauración se vuelve a llamar.
        synchronized(LOCK){
            long now=SystemClock.elapsedRealtime();
            if(dirtySince==0){
                dirtySince=now;
                // Red de seguridad por si Android cierra Nexo antes de que venza la pausa.
                NexoBackupJob.scheduleLocal(app,SAFETY_JOB_MS);
            }
            // Si lo escrito no cambia el contenido, se espacian las comprobaciones para no gastar batería.
            long quiet=Math.min(MAX_QUIET_MS,QUIET_MS<<Math.min(identicalRuns,5));
            long limit=dirtySince+Math.max(MAX_WAIT_MS,quiet)-now;
            if(queued!=null)MAIN.removeCallbacks(queued);
            queued=()->enqueue(app,false,false,false,null,null);
            MAIN.postDelayed(queued,Math.max(0,Math.min(quiet,limit)));
        }
    }

    public static void visible(Context context,boolean isVisible,Runnable onStatusChanged){
        visible=isVisible;
        listener=isVisible?onStatusChanged:null;
        // Al salir de Nexo no se espera: Android puede congelar el proceso en segundos.
        if(!isVisible)enqueue(context.getApplicationContext(),false,false,false,null,null);
    }

    // ── Entradas ─────────────────────────────────────────────────────

    /**
     * @param knownRecords registros que ya contiene el archivo elegido, para no sustituir
     *                     una copia completa por un Nexo recién instalado.
     */
    public static void selectDestination(Context context,Uri uri,int flags,int knownRecords,Callback callback) throws Exception {
        int access=flags&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if((access&Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==0||(access&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0)
            throw new IOException("El archivo seleccionado necesita permisos de lectura y escritura.");
        context.getContentResolver().takePersistableUriPermission(uri,access);
        prefs(context).edit().putString("uri",uri.toString()).remove("cloudHash").putInt("cloudRecords",knownRecords)
            .putLong("lastExportAt",0).putString("error","").putInt("failures",0).apply();
        backupAsync(context,false,callback);
    }

    /** Copia local y del archivo elegido ahora mismo. {@code force} es la petición expresa del usuario. */
    public static void backupAsync(Context context,boolean force,Callback callback){
        enqueue(context.getApplicationContext(),true,force,true,callback,null);
    }

    static void runJob(Context context,boolean upload,Consumer<Boolean> finished){
        enqueue(context.getApplicationContext(),upload,false,false,null,finished);
    }

    private static void enqueue(Context app,boolean upload,boolean force,boolean checkDestination,
                                Callback callback,Consumer<Boolean> job){
        PENDING.incrementAndGet();
        EXECUTOR.execute(()->{
            Result result=null;
            JSONObject details=null;
            String message=null;
            boolean retry=false;
            try{
                if(RESTORING.get()){
                    result=Result.RESTORING;
                    retry=true;
                }else{
                    File archive=saveLocal(app);
                    String target=prefs(app).getString("uri","");
                    if(target.isEmpty())result=Result.LOCAL_ONLY;
                    else if(!upload){
                        result=Result.LOCAL_ONLY;
                        if(uploadPending(app))scheduleUpload(app,target);
                    }else if(!force&&isRemote(target)&&!online(app)){
                        result=Result.WAITING_NETWORK;
                        if(uploadPending(app))scheduleUpload(app,target);
                    }else{
                        try{
                            details=saveDestination(app,archive,target,force,checkDestination);
                            result=details==null?Result.UNCHANGED:Result.SAVED;
                            synchronized(LOCK){uploadSince=0;}
                            if(!target.equals(prefs(app).getString("uri","")))result=Result.DESTINATION_CHANGED;
                        }catch(Exception failure){
                            message=describe(failure);
                            Log.w(TAG,"Error al actualizar el archivo elegido",failure);
                            if(target.equals(prefs(app).getString("uri",""))){
                                boolean suspicious=failure instanceof ShrunkException;
                                int failures=prefs(app).getInt("failures",0)+1;
                                prefs(app).edit().putString("error",message)
                                    .putInt("failures",suspicious?Math.max(3,failures):failures).apply();
                                // Un trabajo lo repite Android con espera creciente; el resto se programa aquí.
                                if(!suspicious){
                                    if(job==null)scheduleUpload(app,target);
                                    else retry=true;
                                }
                            }
                        }
                    }
                }
            }catch(Exception failure){
                message=describe(failure);
                Log.w(TAG,"Error de copia local",failure);
                prefs(app).edit().putString("localError",message).apply();
                if(job==null)NexoBackupJob.scheduleLocal(app,MAX_QUIET_MS);
                else retry=true;
            }finally{PENDING.decrementAndGet();}
            Result completed=result;
            JSONObject info=details;
            String error=message;
            boolean again=retry;
            MAIN.post(()->{
                if(job!=null)job.accept(again);
                if(callback!=null)callback.finished(completed,info,error);
                Runnable current=listener;
                if(current!=null)current.run();
            });
        });
    }

    private static String describe(Exception failure){
        return failure.getMessage()==null?"No se pudo verificar la copia de Nexo.":failure.getMessage();
    }

    // ── Paso 1: versión local ────────────────────────────────────────

    private static File saveLocal(Context app) throws Exception {
        synchronized(LOCK){
            dirtySince=0;
            if(queued!=null){MAIN.removeCallbacks(queued);queued=null;}
        }
        File folder=new File(app.getFilesDir(),LOCAL_DIR);
        if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("No se pudo crear la carpeta de copias.");
        cleanLeftovers(app);
        SharedPreferences p=prefs(app);
        // La huella se toma antes de copiar: un cambio simultáneo provoca otra copia, nunca se pierde.
        String before=signature(app);
        List<File> versions=localFiles(app);
        File latest=versions.isEmpty()?null:versions.get(0);
        if(latest!=null&&before.equals(p.getString("localFingerprint",""))){
            if(!p.getString("localError","").isEmpty())p.edit().remove("localError").apply();
            return latest;
        }
        File draft=new File(folder,"en-curso.tmp");
        try{
            JSONObject info;
            DatabaseHelper db=new DatabaseHelper(app);
            try{info=NexoBackupManager.createBackupFile(app,db,draft);}
            finally{db.close();}
            NexoBackupManager.inspectFile(draft,true);
            NexoBackupManager.sync(draft);
            String hash=info.getString("contentHash");
            if(latest!=null&&hash.equals(p.getString("localHash",""))){
                identicalRuns++;
            }else{
                identicalRuns=0;
                // Si el reloj del teléfono retrocede, la copia nueva sigue siendo la primera de la lista.
                long createdAt=latest==null?info.getLong("createdAt"):Math.max(info.getLong("createdAt"),createdAt(latest)+1);
                File version=new File(folder,LOCAL_PREFIX+createdAt+LOCAL_SUFFIX);
                if(!draft.renameTo(version))throw new IOException("No se pudo guardar la copia en el teléfono.");
                latest=version;
                prune(app);
            }
            p.edit().putString("localFingerprint",before).putString("localHash",hash).remove("localError").apply();
            return latest;
        }finally{
            if(draft.exists()&&!draft.delete())Log.w(TAG,"No se pudo borrar el borrador de copia");
        }
    }

    /** Copias a medias de un proceso que Android cerró. Se respetan las recientes, que pueden estar en uso. */
    private static void cleanLeftovers(Context app){
        if(leftoversCleaned)return;
        leftoversCleaned=true;
        File[] files=app.getFilesDir().listFiles((dir,name)->
            name.startsWith("nexo_backup_work_")||name.startsWith("nexo-export-"));
        if(files==null)return;
        for(File file:files)
            if(System.currentTimeMillis()-file.lastModified()>60L*60*1000)NexoBackupManager.deleteTree(file);
    }

    private static long createdAt(File version){
        String name=version.getName();
        try{return Long.parseLong(name.substring(LOCAL_PREFIX.length(),name.length()-LOCAL_SUFFIX.length()));}
        catch(RuntimeException ignored){return 0;}
    }
    /** De más nueva a más antigua. */
    private static List<File> localFiles(Context app){
        File[] files=new File(app.getFilesDir(),LOCAL_DIR).listFiles((dir,name)->
            name.startsWith(LOCAL_PREFIX)&&name.endsWith(LOCAL_SUFFIX));
        List<File> versions=files==null?new ArrayList<>():new ArrayList<>(Arrays.asList(files));
        versions.sort((a,b)->Long.compare(createdAt(b),createdAt(a)));
        return versions;
    }
    private static void prune(Context app){
        List<File> files=localFiles(app);
        List<BackupRetention.Version> versions=new ArrayList<>();
        long used=0;
        for(File file:files){
            versions.add(new BackupRetention.Version(createdAt(file),file.length()));
            used+=file.length();
        }
        // Nunca más de una cuarta parte del espacio disponible.
        long budget=Math.min(MAX_LOCAL_BYTES,(app.getFilesDir().getUsableSpace()+used)/4);
        List<BackupRetention.Version> expired=
            BackupRetention.expired(versions,System.currentTimeMillis(),ZoneId.systemDefault(),budget);
        for(int i=0;i<files.size();i++)
            if(expired.contains(versions.get(i))&&!files.get(i).delete())Log.w(TAG,"No se pudo retirar una copia antigua");
    }

    /** Versión local pedida desde la interfaz, o null si ya no existe. */
    public static File version(Context context,String id){
        for(File file:localFiles(context))if(file.getName().equals(id))return file;
        return null;
    }

    public static void putStatus(Context context,JSONObject status) throws Exception {
        List<File> files=localFiles(context);
        JSONArray versions=new JSONArray();
        long bytes=0;
        for(File file:files){
            versions.put(new JSONObject().put("id",file.getName()).put("createdAt",createdAt(file)).put("size",file.length()));
            bytes+=file.length();
        }
        status.put("versions",versions);
        status.put("versionsBytes",bytes);
        status.put("localError",prefs(context).getString("localError",""));
        status.put("configured",configured(context));
        status.put("lastError",lastError(context));
        status.put("uploadPending",uploadPending(context));
        status.put("running",isRunning());
    }

    // ── Paso 2: archivo elegido por el usuario ───────────────────────

    private static boolean uploadPending(Context context){
        SharedPreferences p=prefs(context);
        return !p.getString("uri","").isEmpty()&&
            (p.getLong("lastExportAt",0)==0||!p.getString("localHash","").equals(p.getString("cloudHash","")));
    }

    private static void scheduleUpload(Context app,String target){
        long delay;
        synchronized(LOCK){
            long now=SystemClock.elapsedRealtime();
            if(uploadSince==0)uploadSince=now;
            delay=visible?Math.max(0,Math.min(UPLOAD_DELAY_MS,uploadSince+UPLOAD_MAX_WAIT_MS-now)):0;
        }
        NexoBackupJob.scheduleUpload(app,delay,isRemote(target));
    }

    /** Devuelve null si el archivo elegido ya tenía el mismo contenido. */
    private static JSONObject saveDestination(Context app,File archive,String target,boolean force,boolean check) throws Exception {
        SharedPreferences p=prefs(app);
        Uri uri=Uri.parse(target);
        if(!force&&!uploadPending(app)&&(!check||accessible(app,uri))){
            if(!p.getString("error","").isEmpty())p.edit().putString("error","").putInt("failures",0).apply();
            return null;
        }
        JSONObject manifest=NexoBackupManager.inspectFile(archive,true);
        JSONObject stats=manifest.optJSONObject("stats");
        int records=records(stats),previous=p.getInt("cloudRecords",0);
        if(!force&&previous>=SHRINK_MIN_RECORDS&&records<previous/2)
            throw new ShrunkException("Nexo tiene ahora muchos menos datos que esa copia ("+records+" frente a "+previous+
                "), así que no se ha sustituido. Si es correcto, pulsa «Crear copia ahora»; si no, restaura una copia.");
        NexoBackupManager.exportFile(app,archive,uri);
        long createdAt=manifest.optLong("createdAt",System.currentTimeMillis());
        // Si el usuario cambió de archivo durante la escritura, este resultado ya no le corresponde.
        if(target.equals(p.getString("uri","")))
            p.edit().putString("cloudHash",p.getString("localHash","")).putInt("cloudRecords",records)
                .putLong("lastExportAt",createdAt).putString("error","").putInt("failures",0).apply();
        return new JSONObject().put("ok",true).put("createdAt",createdAt).put("size",archive.length())
            .put("stats",stats==null?new JSONObject():stats);
    }

    public static int records(JSONObject stats){
        return stats==null?0:stats.optInt("items")+stats.optInt("lists")+stats.optInt("journal")+stats.optInt("medications");
    }
    private static final class ShrunkException extends IOException {
        ShrunkException(String message){super(message);}
    }

    private static boolean isRemote(String target){
        String authority=Uri.parse(target).getAuthority();
        return !"com.android.externalstorage.documents".equals(authority)&&
            !"com.android.providers.downloads.documents".equals(authority);
    }
    private static boolean online(Context app){
        ConnectivityManager manager=(ConnectivityManager)app.getSystemService(Context.CONNECTIVITY_SERVICE);
        return manager==null||manager.getActiveNetwork()!=null;
    }
    private static boolean accessible(Context context,Uri uri){
        try(InputStream stream=context.getContentResolver().openInputStream(uri)){
            return stream!=null&&stream.read()!=-1;
        }catch(Exception ignored){return false;}
    }

    // ── Huella barata de los datos ───────────────────────────────────

    private static String signature(Context context) throws Exception {
        StringBuilder value=new StringBuilder();
        appendFile(value,"database",context.getDatabasePath(DatabaseHelper.databaseName()));
        appendFolder(value,new File(context.getFilesDir(),"attachments"),"attachments");
        return hash(value.toString().getBytes(StandardCharsets.UTF_8));
    }
    private static void appendFile(StringBuilder signature,String key,File file){
        for(String suffix:new String[]{"","-wal"}){
            File item=new File(file.getPath()+suffix);
            signature.append(key).append(suffix).append(':').append(item.isFile()?item.length():-1)
                .append(':').append(item.lastModified()).append(';');
        }
    }
    private static void appendFolder(StringBuilder value,File root,String prefix){
        if(!root.exists()){value.append(prefix).append(":missing;");return;}
        File[] files=root.listFiles();
        if(files==null){value.append(prefix).append(":unreadable;");return;}
        Arrays.sort(files,(a,b)->a.getName().compareTo(b.getName()));
        for(File file:files){
            String path=prefix+"/"+file.getName();
            if(file.isDirectory())appendFolder(value,file,path);
            else value.append(path).append(':').append(file.length()).append(':').append(file.lastModified()).append(';');
        }
    }
    private static String hash(byte[] bytes) throws Exception {
        byte[] digest=MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder text=new StringBuilder();
        for(byte b:digest)text.append(String.format(Locale.ROOT,"%02x",b&255));
        return text.toString();
    }
}
