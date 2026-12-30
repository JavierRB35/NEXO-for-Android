package com.jruiz.nexo.documents;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.jruiz.nexo.MainActivity;
import com.jruiz.nexo.backup.NexoAutoBackup;
import com.jruiz.nexo.backup.NexoBackupManager;
import com.jruiz.nexo.core.NexoService;
import com.jruiz.nexo.data.DatabaseHelper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

/** Fotos y archivos de notas y eventos con SQLite, ficheros y WebView reales. Datos inventados. */
@RunWith(AndroidJUnit4.class)
public class AttachmentDeviceTest {
    private Context app;
    private DatabaseHelper db;

    @Before public void setUp(){
        app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        db=new DatabaseHelper(app);
        clean();
    }
    @After public void tearDown(){clean();db.close();}

    @Test public void laFotoSeReduceYQuedaDerecha() throws Exception {
        File photo=jpeg(3000,2000,ExifInterface.ORIENTATION_ROTATE_90);
        long note=item("note");
        AttachmentImporter.camera(app,db,note,photo);
        JSONObject saved=ItemAttachments.list(app,db,note).getJSONObject(0);
        assertTrue(saved.getBoolean("photo"));
        assertTrue(saved.getString("name").matches("Foto .*\\.jpg"));
        assertUpright(BitmapFactory.decodeFile(saved.getString("path")));
        assertEquals(1,db.getItem(note).getInt("attachmentCount"));
        // Android 8 usa otro lector: el resultado debe ser el mismo.
        assertUpright(AttachmentImporter.decodeLegacy(jpeg(3000,2000,ExifInterface.ORIENTATION_ROTATE_90)));
    }

    @Test public void unArchivoSeGuardaIntactoYUnoEnormeSeRechaza() throws Exception {
        long event=item("event");
        byte[] bytes=new byte[300_000];new java.util.Random(7).nextBytes(bytes);
        File pdf=new File(app.getCacheDir(),"Presupuesto caldera.pdf");
        try(OutputStream out=new FileOutputStream(pdf)){out.write(bytes);}
        AttachmentImporter.uri(app,db,event,Uri.fromFile(pdf),false);
        JSONObject saved=ItemAttachments.list(app,db,event).getJSONObject(0);
        assertEquals("Presupuesto caldera.pdf",saved.getString("name"));
        assertFalse(saved.getBoolean("photo"));
        assertArrayEquals(bytes,java.nio.file.Files.readAllBytes(new File(saved.getString("path")).toPath()));

        File huge=new File(app.getCacheDir(),"enorme.zip");
        try(RandomAccessFile file=new RandomAccessFile(huge,"rw")){file.setLength(AttachmentImporter.MAX_FILE+1);}
        try{
            AttachmentImporter.uri(app,db,event,Uri.fromFile(huge),false);
            fail("Debía rechazarse");
        }catch(AttachmentImporter.TooBigException expected){assertTrue(expected.getMessage().contains("25 MB"));}
        assertEquals("No quedan restos",1,files());
        assertTrue(huge.delete());
    }

    @Test public void unaImagenIlegibleSeConservaTalCual() throws Exception {
        File odd=new File(app.getCacheDir(),"rara.heic");
        try(OutputStream out=new FileOutputStream(odd)){out.write("no es una imagen".getBytes());}
        long note=item("note");
        AttachmentImporter.uri(app,db,note,Uri.fromFile(odd),true);
        JSONObject saved=ItemAttachments.list(app,db,note).getJSONObject(0);
        assertFalse(saved.getBoolean("photo"));
        assertEquals(16,saved.getLong("size"));
    }

    @Test public void losAdjuntosVuelvenAlRestaurarLaCopia() throws Exception {
        long note=item("note");
        AttachmentImporter.camera(app,db,note,jpeg(800,600,ExifInterface.ORIENTATION_NORMAL));
        byte[] before=java.nio.file.Files.readAllBytes(stored(note).toPath());
        File backup=new File(app.getCacheDir(),"prueba.nexo");
        NexoBackupManager.createBackupFile(app,db,backup);
        clean();
        assertEquals(0,files());
        NexoAutoBackup.setRestoring(true);
        try{
            NexoBackupManager.restoreFromUri(app,db,Uri.fromFile(backup));
            NexoAutoBackup.restored(app);
        }finally{NexoAutoBackup.setRestoring(false);}
        assertArrayEquals(before,java.nio.file.Files.readAllBytes(stored(note).toPath()));
        assertTrue(backup.delete());
    }

    @Test public void unaBaseAnteriorSinLaTablaSigueAbriendo() throws Exception {
        long note=item("note");
        db.getWritableDatabase().execSQL("DROP TABLE item_attachments");
        db.close();
        db=new DatabaseHelper(app);
        assertEquals(0,ItemAttachments.list(app,db,note).length());
        assertEquals(35,db.getReadableDatabase().getVersion());
        AttachmentImporter.camera(app,db,note,jpeg(400,300,ExifInterface.ORIENTATION_NORMAL));
        assertEquals(1,ItemAttachments.list(app,db,note).length());
    }

    @Test public void soloElBorradoDefinitivoEliminaLaFoto() throws Exception {
        NexoService service=new NexoService(app,db);
        long event=item("event");
        AttachmentImporter.camera(app,db,event,jpeg(400,300,ExifInterface.ORIENTATION_NORMAL));
        File photo=stored(event);
        String token=service.deleteItem(event).getString("undoToken");
        assertTrue("Durante «Deshacer» la foto sigue",photo.isFile());
        assertTrue(service.finalizeDelete(token).getBoolean("ok"));
        assertFalse(photo.exists());
        assertEquals(0,ItemAttachments.list(app,db,event).length());
    }

    @Test public void lasDosPartesDeUnaSerieConservanLaFoto() throws Exception {
        long series=item("event"),later=item("event");
        AttachmentImporter.camera(app,db,series,jpeg(400,300,ExifInterface.ORIENTATION_NORMAL));
        ItemAttachments.onSeriesSplit(db.getWritableDatabase(),series,later);
        File photo=stored(later);
        assertTrue(ItemAttachments.remove(app,db,ItemAttachments.list(app,db,series).getJSONObject(0).getLong("id")));
        assertTrue("La otra parte aún la usa",photo.isFile());
        assertTrue(ItemAttachments.remove(app,db,ItemAttachments.list(app,db,later).getJSONObject(0).getLong("id")));
        assertFalse(photo.exists());
    }

    @Test public void laFotoDeUnaNotaSinGuardarPasaALaNota() throws Exception {
        AttachmentImporter.camera(app,db,ItemAttachments.NOTE_DRAFT,jpeg(400,300,ExifInterface.ORIENTATION_NORMAL));
        long note=item("note");
        assertTrue(ItemAttachments.claimDraft(db,note));
        assertTrue(stored(note).isFile());
        AttachmentImporter.camera(app,db,ItemAttachments.NOTE_DRAFT,jpeg(400,300,ExifInterface.ORIENTATION_NORMAL));
        ItemAttachments.discardDraft(app,db);
        assertEquals("Descartar no toca la nota guardada",1,files());
    }

    /** Recorrido completo: botón → cámara → foto en la nota. La cámara de la prueba deja una foto inventada. */
    @Test public void hacerUnaFotoDesdeLaNota() throws Exception {
        assertFalse("Nexo no pide permiso de cámara",Arrays.asList(app.getPackageManager()
            .getPackageInfo(app.getPackageName(),PackageManager.GET_PERMISSIONS).requestedPermissions).contains("android.permission.CAMERA"));
        long note=item("note");
        File photo=jpeg(3000,2000,ExifInterface.ORIENTATION_ROTATE_90);
        AtomicReference<Throwable> problem=new AtomicReference<>();
        Instrumentation.ActivityMonitor camera=new Instrumentation.ActivityMonitor(){
            @Override public Instrumentation.ActivityResult onStartActivity(Intent intent){
                if(!MediaStore.ACTION_IMAGE_CAPTURE.equals(intent.getAction()))return null;
                try(OutputStream out=app.getContentResolver().openOutputStream(intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT))){
                    java.nio.file.Files.copy(photo.toPath(),out);
                }catch(Throwable e){problem.set(e);}
                return new Instrumentation.ActivityResult(Activity.RESULT_OK,null);
            }
        };
        Instrumentation device=InstrumentationRegistry.getInstrumentation();
        device.addMonitor(camera);
        Activity activity=device.startActivitySync(new Intent(app,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            await("Nexo no terminó de abrirse",60,()->"true".equals(js(activity,"!!(window.NexoAttachments&&window.NexoUI)")));
            js(activity,"openNoteReader("+note+");document.querySelector('[data-attachment-add]').click();"+
                "document.querySelector('#attachmentSheet [data-choice=\"camera\"]').click();1");
            await("La foto no llegó a la nota",30,()->ItemAttachments.list(app,db,note).length()==1);
            assertNull(String.valueOf(problem.get()),problem.get());
            assertUpright(BitmapFactory.decodeFile(stored(note).getPath()));
            await("La miniatura no se ve",30,()->"true".equals(js(activity,
                "(i=>!!i&&i.complete&&i.naturalWidth===1365)(document.querySelector('[data-attachment-photo] img'))")));
            File[] left=AttachmentImporter.workFolder(app).listFiles();
            assertEquals("No quedan ficheros de trabajo",0,left==null?0:left.length);
        }finally{
            device.removeMonitor(camera);
            device.runOnMainSync(activity::finish);
        }
    }

    // ── Ayudas ───────────────────────────────────────────────────────

    private void clean(){
        db.getWritableDatabase().execSQL("DELETE FROM items");
        db.getWritableDatabase().execSQL("DELETE FROM item_attachments");
        for(File folder:new File[]{ItemAttachments.folder(app),new File(app.getFilesDir(),"attachment_work")}){
            File[] files=folder.listFiles();
            if(files!=null)for(File file:files)assertTrue(file.delete());
        }
    }
    private long item(String type){
        long now=System.currentTimeMillis();
        db.getWritableDatabase().execSQL("INSERT INTO items(type,title,created_at,updated_at) VALUES(?,'Prueba',?,?)",new Object[]{type,now,now});
        try(android.database.Cursor c=db.getReadableDatabase().rawQuery("SELECT MAX(id) FROM items",null)){c.moveToFirst();return c.getLong(0);}
    }
    private File stored(long owner) throws Exception {
        JSONArray rows=ItemAttachments.list(app,db,owner);
        assertEquals(1,rows.length());
        return new File(rows.getJSONObject(0).getString("path"));
    }
    private int files(){
        File[] files=ItemAttachments.folder(app).listFiles();
        return files==null?0:files.length;
    }
    /** Mitad izquierda roja y derecha azul. */
    private File jpeg(int width,int height,int orientation) throws Exception {
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);canvas.drawColor(Color.BLUE);
        Paint red=new Paint();red.setColor(Color.RED);
        canvas.drawRect(0,0,width/2f,height,red);
        File file=AttachmentImporter.newCameraFile(app);
        try(OutputStream out=new FileOutputStream(file)){assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG,95,out));}
        bitmap.recycle();
        ExifInterface exif=new ExifInterface(file.getPath());
        exif.setAttribute(ExifInterface.TAG_ORIENTATION,String.valueOf(orientation));
        exif.saveAttributes();
        // Fuera de la carpeta de trabajo: así la prueba detecta si Nexo deja restos en ella.
        File photo=new File(app.getCacheDir(),"foto_prueba.jpg");
        java.nio.file.Files.move(file.toPath(),photo.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return photo;
    }
    /** Girada 90°, la mitad izquierda queda arriba. */
    private static void assertUpright(Bitmap bitmap){
        assertNotNull(bitmap);
        assertEquals(2048,bitmap.getHeight());
        assertEquals(1365,bitmap.getWidth(),1);
        int top=bitmap.getPixel(bitmap.getWidth()/2,200),bottom=bitmap.getPixel(bitmap.getWidth()/2,1800);
        assertTrue("Arriba rojo",Color.red(top)>200&&Color.blue(top)<60);
        assertTrue("Abajo azul",Color.blue(bottom)>200&&Color.red(bottom)<60);
    }
    private static WebView web(View view){
        if(view instanceof WebView)return (WebView)view;
        if(view instanceof ViewGroup)for(int n=0;n<((ViewGroup)view).getChildCount();n++){
            WebView found=web(((ViewGroup)view).getChildAt(n));
            if(found!=null)return found;
        }
        return null;
    }
    private static String js(Activity activity,String code) throws Exception {
        java.util.concurrent.ArrayBlockingQueue<String> answer=new java.util.concurrent.ArrayBlockingQueue<>(1);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->
            web(activity.getWindow().getDecorView()).evaluateJavascript(code,answer::offer));
        return answer.poll(20,java.util.concurrent.TimeUnit.SECONDS);
    }
    private static void await(String message,int seconds,Callable<Boolean> condition) throws Exception {
        long limit=SystemClock.elapsedRealtime()+seconds*1000L;
        while(!condition.call()){
            assertTrue(message,SystemClock.elapsedRealtime()<limit);
            SystemClock.sleep(300);
        }
    }
}
