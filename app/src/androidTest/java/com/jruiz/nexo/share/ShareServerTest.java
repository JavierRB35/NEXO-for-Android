package com.jruiz.nexo.share;

import static org.junit.Assert.*;

import android.app.job.JobScheduler;
import android.content.Context;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.jruiz.nexo.core.NexoService;
import com.jruiz.nexo.data.DatabaseHelper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nexo completo contra el servidor real, con otra persona simulada por HTTP. Datos inventados: el
 * vínculo se deshace al terminar y el servidor borra todo lo que se haya compartido.
 */
@RunWith(AndroidJUnit4.class)
public class ShareServerTest {
    private final String other=secret("a"),otherRecovery=secret("b");
    private Context app;
    private DatabaseHelper db;
    private NexoService service;
    private volatile String notices="";

    private static String secret(String salt){
        return (UUID.randomUUID().toString()+UUID.randomUUID()+salt).replace("-","").substring(0,64);
    }

    @Before public void setUp(){
        app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        ShareSync.account(app).edit().clear().commit();
        db=new DatabaseHelper(app);
        db.getWritableDatabase().execSQL("DELETE FROM items");
        db.getWritableDatabase().execSQL("DELETE FROM share_links");
        db.getWritableDatabase().execSQL("DELETE FROM share_identity");
        service=new NexoService(app,db);
    }
    @After public void tearDown() throws Exception {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->ShareSync.visible(app,null));
        ShareApi.call("share_leave",new JSONObject().put("p_secret",other));
        String mine=ShareSync.account(app).getString("secret","");
        if(!mine.isEmpty())ShareApi.call("share_leave",new JSONObject().put("p_secret",mine));
        ShareSync.account(app).edit().clear().commit();
        app.getSystemService(JobScheduler.class).cancel(ShareJob.PERIODIC_JOB_ID);
        app.getSystemService(JobScheduler.class).cancel(ShareJob.CHANGE_JOB_ID);
        db.close();
    }

    @Test public void vincularCompartirYCambiarConElServidorReal() throws Exception {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->
            ShareSync.visible(app,update->notices+=update.optJSONArray("notices")));
        ShareSync.start(app,"Prueba uno",error->notices+="start:"+error+";");
        await("No llega el código",()->ShareSync.status(app,db).optString("code").length()==6);
        JSONObject joined=ShareApi.call("share_join",new JSONObject().put("p_code",ShareSync.status(app,db).getString("code"))
            .put("p_name","Prueba dos").put("p_secret",other).put("p_recovery",otherRecovery));
        assertTrue(joined.toString(),joined.getBoolean("ok"));
        assertEquals("Prueba uno",joined.getString("partner"));
        await("El móvil que enseña el QR no se entera de que ya lo han leído",()->ShareSync.status(app,db).getBoolean("linked"));
        assertEquals("Prueba dos",ShareSync.status(app,db).getString("partner"));
        await("Falta la revisión con Nexo cerrado",()->app.getSystemService(JobScheduler.class).getPendingJob(ShareJob.PERIODIC_JOB_ID)!=null);

        // Mi cita llega al servidor sola.
        long due=System.currentTimeMillis()+3*86400_000L;
        long id=service.saveCapture(new JSONObject().put("type","event").put("title","Cita de prueba").put("dueAt",due).put("hasTime",true)).getLong("id");
        assertEquals("",ShareSync.share(app,db,id,0));
        await("La cita no llega",()->find("Cita de prueba")!=null);
        JSONObject received=find("Cita de prueba");
        assertFalse(received.getBoolean("mine"));

        // El cambio de la otra persona se aplica aquí.
        JSONObject payload=received.getJSONObject("payload").put("title","Cita cambiada");
        JSONObject pushed=ShareApi.call("share_push",new JSONObject().put("p_secret",other).put("p_uid",received.getString("uid"))
            .put("p_base",received.getLong("rev")).put("p_payload",payload).put("p_removed",JSONObject.NULL));
        assertTrue(pushed.toString(),pushed.getBoolean("ok"));
        await("El cambio no se aplica",()->"Cita cambiada".equals(db.getItem(id).optString("title")));

        // Un cambio local se detecta y se envía sin pedirlo.
        assertTrue(service.updateItem(new JSONObject().put("id",id).put("body","Llevar los papeles")).getBoolean("ok"));
        await("El cambio local no se envía",()->{
            JSONObject now=find("Cita cambiada");
            return now!=null&&"Llevar los papeles".equals(now.getJSONObject("payload").getString("body"));
        });

        // Una cita suya entra directa y dice de quién es.
        String uid=UUID.randomUUID().toString();
        JSONObject theirs=new JSONObject(payload.toString()).put("title","Cita de la otra persona");
        assertTrue(ShareApi.call("share_push",new JSONObject().put("p_secret",other).put("p_uid",uid).put("p_base",0)
            .put("p_payload",theirs).put("p_removed",JSONObject.NULL)).getBoolean("ok"));
        await("Su cita no aparece",()->calendar(due,"Cita de la otra persona")!=null);
        assertEquals("Prueba dos",calendar(due,"Cita de la otra persona").getString("shareFrom"));

        // Al desvincular, las citas se quedan y el servidor ya no las tiene.
        ShareSync.leave(app,error->notices+="leave:"+error+";");
        await("No se desvincula",()->!ShareSync.status(app,db).getBoolean("linked"));
        assertNotNull(calendar(due,"Cita de la otra persona"));
        assertFalse(calendar(due,"Cita de la otra persona").has("shareFrom"));
        JSONObject after=ShareApi.call("share_sync",new JSONObject().put("p_secret",other).put("p_since",0));
        assertTrue(after.getBoolean("ended"));
        assertEquals(0,after.getJSONArray("items").length());
        assertTrue(notices,notices.contains("linked")&&notices.contains("changed")&&notices.contains("added"));
    }

    @Test public void unSecretoDesconocidoNoVeNada() throws Exception {
        JSONObject r=ShareApi.call("share_sync",new JSONObject().put("p_secret",secret("x")).put("p_since",0));
        assertFalse(r.getBoolean("ok"));
        assertEquals("unknown",r.getString("error"));
    }

    /** Sincronizar no debe provocar otra sincronización: gastaría batería sin que se note. */
    @Test public void enReposoNoSeRepite() throws Exception {
        ShareSync.account(app).edit().putBoolean("linked",true).commit();
        service.saveCapture(new JSONObject().put("type","note").put("title","Nota de prueba"));
        await("El cambio no se revisa",()->ShareSync.account(app).getLong("lastSync",0)>0);
        SystemClock.sleep(15_000);
        long last=ShareSync.account(app).getLong("lastSync",0);
        SystemClock.sleep(15_000);
        assertEquals(last,ShareSync.account(app).getLong("lastSync",0));
    }

    @Test public void elQrLlevaElCodigo() throws Exception {
        String path=ShareQr.path("048291");
        int size=ShareQr.size("048291"),scale=8,side=size*scale;
        int[] pixels=new int[side*side];
        Arrays.fill(pixels,0xffffffff);
        Matcher runs=Pattern.compile("M(\\d+) (\\d+)h(\\d+)v1h-\\d+z").matcher(path);
        while(runs.find()){
            int x=Integer.parseInt(runs.group(1)),y=Integer.parseInt(runs.group(2)),w=Integer.parseInt(runs.group(3));
            for(int row=y*scale;row<(y+1)*scale;row++)Arrays.fill(pixels,row*side+x*scale,row*side+(x+w)*scale,0xff000000);
        }
        String text=new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(side,side,pixels)))).getText();
        assertEquals("048291",ShareQr.read(text));
        for(String wrong:Arrays.asList("","https://example.com","482915","NEXO:12345",null))assertEquals("",ShareQr.read(wrong));
    }

    private JSONObject find(String title) throws Exception {
        JSONArray items=ShareApi.call("share_sync",new JSONObject().put("p_secret",other).put("p_since",0)).getJSONArray("items");
        for(int i=0;i<items.length();i++)
            if(title.equals(items.getJSONObject(i).getJSONObject("payload").optString("title")))return items.getJSONObject(i);
        return null;
    }
    private JSONObject calendar(long due,String title) throws Exception {
        JSONArray items=db.getCalendar(due-86400_000L,due+86400_000L);
        for(int i=0;i<items.length();i++)if(title.equals(items.getJSONObject(i).getString("title")))return items.getJSONObject(i);
        return null;
    }
    private void await(String message,Callable<Boolean> condition) throws Exception {
        long limit=SystemClock.elapsedRealtime()+90_000L;
        while(!condition.call()){
            if(SystemClock.elapsedRealtime()>limit)fail(message+" · "+ShareSync.status(app,db)+" · "+notices);
            SystemClock.sleep(1_500);
        }
    }
}
