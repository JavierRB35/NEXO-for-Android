package com.jruiz.nexo.backup;

import static org.junit.Assert.*;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.jruiz.nexo.MainActivity;
import com.jruiz.nexo.data.DatabaseHelper;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.InputStream;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Copias automáticas con SQLite, FileObserver y JobScheduler reales. Datos inventados. */
@RunWith(AndroidJUnit4.class)
public class AutoBackupDeviceTest {
    private Context app;
    private DatabaseHelper db;
    private SharedPreferences prefs;

    @Before public void setUp() throws Exception {
        app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        prefs=app.getSharedPreferences("nexo_backup",Context.MODE_PRIVATE);
        network(true);
        prefs.edit().clear().commit();
        db=new DatabaseHelper(app);
        db.getWritableDatabase().execSQL("DELETE FROM items");
        settle();
        app.getSystemService(JobScheduler.class).cancel(NexoBackupJob.UPLOAD_JOB_ID);
        app.getContentResolver().call(FakeCloudProvider.DOCUMENT,"reset",null,null);
        if(NexoAutoBackup.localCopy(app)!=null)assertTrue(NexoAutoBackup.localCopy(app).delete());
        prefs.edit().clear().commit();
    }
    @After public void tearDown() throws Exception {
        network(true);
        db.close();
    }

    @Test public void cadaCambioSustituyeLaMismaCopia() throws Exception {
        note("Primera");
        await("La primera nota no se copió sola",40,()->localRecords()==1);
        note("Segunda");
        await("La segunda nota no se copió sola",40,()->localRecords()==2);
        settle();
        String[] files=NexoAutoBackup.localCopy(app).getParentFile().list();
        assertArrayEquals("Solo puede haber un archivo",new String[]{"Nexo.nexo"},files);
    }

    @Test public void escribirLoMismoNoRepiteLaCopia() throws Exception {
        note("Igual");
        await("Falta la copia",40,()->localRecords()==1);
        settle();
        long saved=NexoAutoBackup.localCopy(app).lastModified();
        db.getWritableDatabase().execSQL("UPDATE items SET title=title");
        settle();
        assertEquals(saved,NexoAutoBackup.localCopy(app).lastModified());
    }

    @Test public void elArchivoElegidoSeActualizaSolo() throws Exception {
        destination(0);
        note("Para la nube");
        await("El archivo elegido no se actualizó",120,()->cloudRecords()==1);
        note("Otra");
        await("El segundo cambio no llegó",120,()->cloudRecords()==2);
        await("Queda marcado como pendiente",10,()->!status().getBoolean("uploadPending"));
        assertEquals("",NexoAutoBackup.lastError(app));
    }

    @Test public void sinConexionEsperaYDespuesSube() throws Exception {
        destination(0);
        network(false);
        note("En el avión");
        await("Sin conexión también hay copia local",40,()->localRecords()==1);
        assertEquals(NexoAutoBackup.Result.WAITING_NETWORK,backup(false));
        assertEquals(-1,cloudRecords());
        assertTrue(status().getBoolean("uploadPending"));
        assertEquals("No tener conexión no es un fallo",0,NexoAutoBackup.failureCount(app));
        JobInfo job=app.getSystemService(JobScheduler.class).getPendingJob(NexoBackupJob.UPLOAD_JOB_ID);
        assertNotNull(job);
        assertTrue("Debe sobrevivir a un reinicio",job.isPersisted());
        network(true);
        await("No subió al volver la conexión",180,()->cloudRecords()==1);
    }

    @Test public void unFalloDelDestinoSeAvisaYSeReintenta() throws Exception {
        destination(0);
        app.getContentResolver().call(FakeCloudProvider.DOCUMENT,"break",null,null);
        note("Con fallo");
        await("El fallo no quedó registrado",120,()->!NexoAutoBackup.lastError(app).isEmpty());
        assertEquals("La copia local no depende del destino",1,localRecords());
        app.getContentResolver().call(FakeCloudProvider.DOCUMENT,"repair",null,null);
        await("No se reintentó",180,()->cloudRecords()==1);
        await("El aviso debe desaparecer",10,()->NexoAutoBackup.lastError(app).isEmpty());
    }

    @Test public void unNexoVacioNoSustituyeUnaCopiaCompleta() throws Exception {
        destination(0);
        for(int i=0;i<30;i++)note("Nota "+i);
        assertEquals(NexoAutoBackup.Result.SAVED,backup(true));
        assertEquals(30,cloudRecords());
        db.getWritableDatabase().execSQL("DELETE FROM items");
        backup(false);
        assertEquals("La copia buena del destino sigue intacta",30,cloudRecords());
        assertEquals("La del teléfono también",30,localRecords());
        assertFalse(status().getString("localError").isEmpty());
        assertEquals("El usuario puede confirmarlo",NexoAutoBackup.Result.SAVED,backup(true));
        assertEquals(0,cloudRecords());
        assertEquals("",status().getString("localError"));
    }

    @Test public void elegirUnaCopiaLlenaDesdeUnNexoVacioNoLaBorra() throws Exception {
        destination(0);
        for(int i=0;i<30;i++)note("Nota "+i);
        backup(true);
        db.getWritableDatabase().execSQL("DELETE FROM items");
        backup(true); // Copia del teléfono casi vacía, como tras instalar de nuevo.
        prefs.edit().remove("cloudHash").putLong("lastExportAt",0).commit();
        destination(500);
        backup(false);
        assertFalse(NexoAutoBackup.lastError(app).isEmpty());
        assertTrue(status().getBoolean("uploadPending"));
    }

    @Test public void restaurarLaCopiaDevuelveLoBorrado() throws Exception {
        for(int i=0;i<30;i++)note("Importante "+i);
        backup(false);
        db.getWritableDatabase().execSQL("DELETE FROM items");
        NexoAutoBackup.setRestoring(true);
        try{
            NexoBackupManager.restoreFromUri(app,db,Uri.fromFile(NexoAutoBackup.localCopy(app)));
            NexoAutoBackup.restored(app);
        }finally{NexoAutoBackup.setRestoring(false);}
        assertEquals(30,db.getBackupStats().getInt("items"));
        note("Después de restaurar");
        await("Tras restaurar se siguen haciendo copias",40,()->localRecords()==31);
    }

    @Test public void abrirYCerrarNexoFunciona() throws Exception {
        note("Al abrir");
        Intent open=new Intent(app,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        android.app.Activity activity=InstrumentationRegistry.getInstrumentation().startActivitySync(open);
        await("Al abrir debe haber copia",40,()->NexoAutoBackup.localCopy(app)!=null);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(activity::finish);
        settle();
        assertEquals("",status().getString("localError"));
    }

    // ── Ayudas ───────────────────────────────────────────────────────

    private void note(String title){
        long now=System.currentTimeMillis();
        db.getWritableDatabase().execSQL("INSERT INTO items(type,title,created_at,updated_at) VALUES('note',?,?,?)",
            new Object[]{title,now,now});
    }
    private void destination(int records){
        prefs.edit().putString("uri",FakeCloudProvider.DOCUMENT.toString()).putInt("cloudRecords",records).commit();
    }
    private JSONObject status() throws Exception {
        JSONObject status=new JSONObject();
        NexoAutoBackup.putStatus(app,status);
        return status;
    }
    private int localRecords() throws Exception {
        File copy=NexoAutoBackup.localCopy(app);
        return copy==null?-1:NexoAutoBackup.records(NexoBackupManager.inspectFile(copy,true).getJSONObject("stats"))-otherRecords();
    }
    private int cloudRecords() throws Exception {
        try(InputStream in=app.getContentResolver().openInputStream(FakeCloudProvider.DOCUMENT)){
            if(in==null)return -1;
        }catch(java.io.FileNotFoundException missing){return -1;}
        try{return NexoAutoBackup.records(NexoBackupManager.inspect(app,FakeCloudProvider.DOCUMENT).getJSONObject("stats"))-otherRecords();}
        catch(java.io.IOException halfWritten){return -1;}
    }
    /** Frases y listas que la app trae de serie. */
    private int otherRecords(){
        JSONObject stats=db.getBackupStats();
        return NexoAutoBackup.records(stats)-stats.optInt("items");
    }
    private NexoAutoBackup.Result backup(boolean force) throws Exception {
        CountDownLatch done=new CountDownLatch(1);
        NexoAutoBackup.Result[] value=new NexoAutoBackup.Result[1];
        NexoAutoBackup.backupAsync(app,force,(result,details,error)->{value[0]=result;done.countDown();});
        assertTrue("La copia no terminó",done.await(60,TimeUnit.SECONDS));
        return value[0];
    }
    /** Espera a que no quede ningún cambio por copiar. */
    private void settle() throws Exception {
        SystemClock.sleep(5_000);
        backup(false);
        SystemClock.sleep(1_000);
        await("Las copias no terminan",60,()->!NexoAutoBackup.isRunning());
    }
    private void network(boolean on) throws Exception {
        for(String radio:new String[]{"wifi","data"}){
            ParcelFileDescriptor out=InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .executeShellCommand("svc "+radio+(on?" enable":" disable"));
            try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(out)){while(in.read()!=-1){/* vaciar */}}
        }
        ConnectivityManager manager=app.getSystemService(ConnectivityManager.class);
        await("La red no cambió",60,()->(manager.getActiveNetwork()!=null)==on);
    }
    private static void await(String message,int seconds,Callable<Boolean> condition) throws Exception {
        long limit=SystemClock.elapsedRealtime()+seconds*1000L;
        while(!condition.call()){
            assertTrue(message,SystemClock.elapsedRealtime()<limit);
            SystemClock.sleep(300);
        }
    }
}
