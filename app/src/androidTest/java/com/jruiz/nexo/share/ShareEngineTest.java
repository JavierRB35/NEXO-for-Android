package com.jruiz.nexo.share;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.jruiz.nexo.core.NexoService;
import com.jruiz.nexo.core.RecurrenceEngine;
import com.jruiz.nexo.data.DatabaseHelper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Dos Nexo completos, cada uno con su base de datos, compartiendo citas. Datos inventados. */
@RunWith(AndroidJUnit4.class)
public class ShareEngineTest {
    private static int sequence;

    /** Un móvil: base de datos y ajustes propios sobre el mismo contexto real. */
    private static final class Phone {
        final Context context;
        final SharedPreferences account;
        final File folder;
        DatabaseHelper db;
        NexoService service;
        ShareTestServer server;
        List<ShareEngine.Notice> notices=new ArrayList<>();
        int rejected;

        Phone(ShareTestServer server){
            Context app=InstrumentationRegistry.getInstrumentation().getTargetContext();
            String name="movil-"+System.nanoTime()+"-"+(++sequence);
            folder=new File(app.getCacheDir(),name);
            assertTrue(folder.mkdirs());
            context=new ContextWrapper(app){
                @Override public File getDatabasePath(String file){return new File(folder,file);}
            };
            account=app.getSharedPreferences(name,Context.MODE_PRIVATE);
            this.server=server;
            open();
        }
        void open(){db=new DatabaseHelper(context);service=new NexoService(context,db);}
        File file(){return new File(folder,DatabaseHelper.databaseName());}

        interface Action { Object run(ShareEngine engine) throws Exception; }
        Object with(Action action) throws Exception {
            ShareEngine engine=new ShareEngine(context,account,db,server);
            try{return action.run(engine);}
            finally{notices.addAll(engine.notices);rejected=engine.rejected;}
        }
        void sync() throws Exception {with(ShareEngine::sync);}
        boolean linked() throws Exception {return (Boolean)with(ShareEngine::linked);}

        long add(String title,long due,String recurrence) throws Exception {
            JSONObject r=service.saveCapture(new JSONObject().put("type","event").put("title",title).put("body","Notas de "+title)
                .put("category","Salud").put("dueAt",due).put("endAt",due+3600_000L).put("hasTime",true)
                .put("locationText","Calle Inventada 1").put("recurrence",recurrence));
            assertTrue(r.toString(),r.getBoolean("ok"));
            return r.getLong("id");
        }
        void edit(long id,String key,Object value) throws Exception {
            assertTrue(service.updateItem(new JSONObject().put("id",id).put(key,value)).getBoolean("ok"));
        }
        void share(long id,long occurrence) throws Exception {assertEquals("",new ShareStore(db).share(id,occurrence));}
        JSONObject info(long id) throws Exception {return new ShareStore(db).info(id,0);}
        JSONArray all(){return db.getAppointments();}
        JSONObject only(String title) throws Exception {
            JSONObject found=null;
            for(int i=0;i<all().length();i++)if(title.equals(all().getJSONObject(i).getString("title"))){
                assertNull("«"+title+"» está repetida",found);
                found=all().getJSONObject(i);
            }
            assertNotNull("Falta «"+title+"»",found);
            return found;
        }
        long id(String title) throws Exception {return only(title).getLong("id");}
        int count(){return all().length();}
        String kinds(){StringBuilder s=new StringBuilder();for(ShareEngine.Notice n:notices)s.append(n.kind).append(' ');notices.clear();return s.toString().trim();}
        /** Borra y agota el margen de «Deshacer». */
        void delete(long id) throws Exception {
            JSONObject r=service.deleteItem(id);
            assertTrue(r.getBoolean("ok"));
            assertTrue(service.finalizeDelete(r.getString("undoToken")).getBoolean("ok"));
        }
    }

    private ShareTestServer server;
    private Phone uno,dos;
    private long due;

    @Before public void setUp() throws Exception {
        server=ShareTestServer.create();
        uno=new Phone(server);dos=new Phone(server);
        due=at(LocalDate.now().plusDays(3),18,0);
    }
    @After public void tearDown(){uno.db.close();dos.db.close();}

    private static long at(LocalDate day,int hour,int minute){
        return day.atTime(LocalTime.of(hour,minute)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
    private void link() throws Exception {
        assertEquals("",uno.with(e->e.start("Uno",System.currentTimeMillis())));
        uno.sync();
        assertFalse("Nadie ha usado el código",uno.linked());
        assertEquals("",dos.with(e->e.join(uno.account.getString("code",""),"Dos")));
        assertTrue(dos.linked());
        uno.sync();
        assertTrue(uno.linked());
        assertEquals("linked",uno.kinds());assertEquals("linked",dos.kinds());
    }
    /** Hasta que ninguno tiene nada que contar al otro. */
    private void exchange() throws Exception {
        for(int i=0;i<3;i++){uno.sync();dos.sync();}
        int before=server.calls;
        uno.sync();dos.sync();
        assertEquals("Los dos móviles siguen intercambiando cambios",2,server.calls-before);
    }

    @Test public void laCitaLlegaSolaYDiceQuienLaComparte() throws Exception {
        link();
        long id=uno.add("Dentista",due,"none");
        uno.add("Solo mía",due,"none");
        uno.share(id,0);
        exchange();
        assertEquals("Solo viaja la elegida",1,dos.count());
        JSONObject copy=dos.only("Dentista");
        assertEquals("Uno",copy.getString("shareFrom"));
        assertEquals("event",copy.getString("type"));
        assertEquals("Notas de Dentista",copy.getString("body"));
        assertEquals("Calle Inventada 1",copy.getString("locationText"));
        assertEquals(due,copy.getLong("dueAt"));assertEquals(due+3600_000L,copy.getLong("endAt"));
        assertFalse(copy.getBoolean("needsReview"));
        assertFalse("La mía no se marca como recibida",uno.only("Dentista").has("shareFrom"));
        assertEquals("all",uno.info(id).getString("scope"));
        assertEquals("added",dos.kinds());assertEquals("",uno.kinds());
        JSONArray month=dos.db.getCalendar(due-1000,due+1000);
        assertEquals("Uno",month.getJSONObject(0).getString("shareFrom"));
    }

    @Test public void losDosPuedenCambiarla() throws Exception {
        link();
        long id=uno.add("Cena",due,"none");
        uno.share(id,0);exchange();dos.kinds();
        dos.edit(dos.id("Cena"),"title","Cena en casa");
        exchange();
        assertEquals("Cena en casa",uno.db.getItem(id).getString("title"));
        assertEquals("changed",uno.kinds());
        // Cambios a la vez en datos distintos: se conservan los dos.
        uno.edit(id,"body","Llevar postre");
        assertTrue(dos.service.updateItem(new JSONObject().put("id",dos.id("Cena en casa")).put("dueAt",due+7200_000L)).getBoolean("ok"));
        exchange();
        for(Phone p:new Phone[]{uno,dos}){
            JSONObject cita=p.only("Cena en casa");
            assertEquals("Llevar postre",cita.getString("body"));
            assertEquals(due+7200_000L,cita.getLong("dueAt"));
        }
        // El mismo dato a la vez: los dos acaban con el mismo, el último que llegó.
        uno.edit(id,"title","A");
        dos.edit(dos.id("Cena en casa"),"title","B");
        exchange();
        assertEquals("B",uno.db.getItem(id).getString("title"));
        assertEquals(1,dos.count());dos.only("B");
    }

    @Test public void loPersonalNoViaja() throws Exception {
        link();
        long id=uno.add("Revisión",due,"none");
        uno.service.updateItem(new JSONObject().put("id",id).put("favorite",true));
        uno.share(id,0);exchange();
        long copy=dos.id("Revisión");
        assertFalse(dos.db.getItem(copy).getBoolean("favorite"));
        dos.edit(copy,"category","Personal");
        dos.edit(copy,"status","done");
        exchange();
        assertEquals("Salud",uno.db.getItem(id).getString("category"));
        assertNotEquals("done",uno.db.getItem(id).getString("status"));
        dos.edit(copy,"status","cancelled");
        exchange();
        assertEquals("Cancelar sí es para los dos","cancelled",uno.db.getItem(id).getString("status"));
    }

    @Test public void borrarYDeshacer() throws Exception {
        link();
        long id=uno.add("Fisio",due,"none");
        uno.share(id,0);exchange();
        String undo=uno.service.deleteItem(id).getString("undoToken");
        uno.sync();dos.sync();
        assertEquals("Mientras se pueda deshacer no se borra en el otro",1,dos.count());
        assertTrue(uno.service.restoreItem(undo).getBoolean("ok"));
        exchange();dos.kinds();
        uno.delete(id);
        exchange();
        assertEquals(0,dos.count());
        assertEquals("removed",dos.kinds());
    }

    @Test public void quienLaRecibeSoloLaQuitaDeSuMovil() throws Exception {
        link();
        long id=uno.add("Reunión",due,"none");
        uno.share(id,0);exchange();
        dos.delete(dos.id("Reunión"));
        exchange();
        assertEquals(1,uno.count());
        uno.edit(id,"title","Reunión de padres");
        exchange();
        assertEquals("No vuelve a aparecer aunque cambie",0,dos.count());
    }

    @Test public void dejarDeCompartirYVolver() throws Exception {
        link();
        long id=uno.add("Viaje",due,"none");
        uno.share(id,0);exchange();
        assertTrue(new ShareStore(uno.db).unshare(id,0));
        exchange();
        assertEquals(0,dos.count());assertEquals("La mía se queda",1,uno.count());
        uno.edit(id,"title","Viaje a la costa");exchange();
        assertEquals(0,dos.count());
        uno.share(id,0);exchange();
        assertEquals(1,dos.count());dos.only("Viaje a la costa");
        dos.edit(dos.id("Viaje a la costa"),"body","Maletas");exchange();
        assertEquals("Maletas",uno.db.getItem(id).getString("body"));
    }

    @Test public void serieEnteraConSusExcepciones() throws Exception {
        link();
        long id=uno.add("Clase",due,"weekly");
        List<Long> keys=RecurrenceEngine.occurrencesBetween(due,"weekly",0,due,due+40L*86400_000L,ZoneId.systemDefault(),9);
        uno.share(id,0);exchange();
        long copy=dos.id("Clase");
        assertTrue(uno.service.deleteOccurrence(id,keys.get(1),"single").getBoolean("ok"));
        assertTrue(dos.service.updateOccurrence(new JSONObject().put("seriesId",copy).put("occurrenceAt",keys.get(2))
            .put("title","Clase especial").put("dueAt",keys.get(2)+3600_000L).put("hasTime",true),"single").getBoolean("ok"));
        assertTrue(dos.service.setOccurrenceStatus(copy,keys.get(3),"done").getBoolean("ok"));
        exchange();
        for(Phone p:new Phone[]{uno,dos}){
            long series=p.id("Clase");
            assertEquals(0,p.db.getOccurrence(series,keys.get(1)).length());
            JSONObject special=p.db.getOccurrence(series,keys.get(2));
            assertEquals("Clase especial",special.getString("title"));
            assertEquals(keys.get(2)+3600_000L,special.getLong("dueAt"));
        }
        assertNotEquals("done",uno.db.getOccurrence(id,keys.get(3)).getString("status"));
        assertEquals("done",dos.db.getOccurrence(copy,keys.get(3)).getString("status"));
        // «Esta y las siguientes» parte la serie: la parte nueva sigue compartida.
        assertTrue(uno.service.updateOccurrence(new JSONObject().put("seriesId",id).put("occurrenceAt",keys.get(4))
            .put("title","Clase nueva").put("dueAt",keys.get(4)).put("hasTime",true),"following").getBoolean("ok"));
        exchange();
        assertEquals(2,dos.count());
        assertEquals("Uno",dos.only("Clase nueva").getString("shareFrom"));
        assertEquals("weekly",dos.only("Clase nueva").getString("recurrence"));
    }

    @Test public void unaSolaAparicion() throws Exception {
        link();
        long id=uno.add("Turno",due,"weekly");
        List<Long> keys=RecurrenceEngine.occurrencesBetween(due,"weekly",0,due,due+40L*86400_000L,ZoneId.systemDefault(),9);
        uno.share(id,keys.get(1));exchange();
        JSONObject copy=dos.only("Turno");
        assertEquals("none",copy.getString("recurrence"));assertEquals((long)keys.get(1),copy.getLong("dueAt"));
        dos.edit(copy.getLong("id"),"title","Turno cambiado");
        exchange();
        assertEquals("Turno cambiado",uno.db.getOccurrence(id,keys.get(1)).getString("title"));
        assertEquals("El resto de la serie no cambia","Turno",uno.db.getOccurrence(id,keys.get(2)).getString("title"));
        // Cambiar la hora de toda la serie arrastra la aparición compartida.
        assertTrue(uno.service.updateOccurrence(new JSONObject().put("seriesId",id).put("occurrenceAt",keys.get(2)).put("dateChanged",true)
            .put("dueAt",keys.get(2)+3600_000L).put("hasTime",true),"all").getBoolean("ok"));
        exchange();
        assertEquals(1,dos.count());
        // Compartir después la serie entera no deja la cita repetida.
        uno.share(id,0);exchange();
        assertEquals(1,dos.count());assertEquals("weekly",dos.all().getJSONObject(0).getString("recurrence"));
    }

    @Test public void sinConexionYRespuestasPerdidas() throws Exception {
        link();
        long id=uno.add("Taller",due,"none");
        uno.share(id,0);
        server.offline=true;
        try{uno.sync();fail("Debía fallar");}catch(IOException expected){}
        uno.edit(id,"title","Taller del coche");
        server.offline=false;server.loseNextAnswer=true;
        try{uno.with(e->{e.sendChanges();return null;});fail("Debía fallar");}catch(IOException expected){}
        exchange();
        assertEquals(1,dos.count());dos.only("Taller del coche");
        assertEquals(1,uno.count());
        int before=server.calls;
        uno.with(e->{e.sendChanges();return null;});
        assertEquals("Sin cambios no se usa la red",before,server.calls);
    }

    @Test public void desvincularConservaLasCitas() throws Exception {
        link();
        long id=uno.add("Notaría",due,"none");
        uno.share(id,0);exchange();dos.kinds();
        dos.with(e->{e.leave();return null;});
        uno.sync();
        assertEquals("unlinked",uno.kinds());
        assertFalse(uno.linked());assertFalse(dos.linked());
        assertEquals(1,uno.count());assertEquals(1,dos.count());
        assertFalse("Ya no es una cita compartida",dos.only("Notaría").has("shareFrom"));
        // Al volver a vincularse, la misma cita no se duplica.
        server=ShareTestServer.create();uno.server=server;dos.server=server;
        link();
        assertEquals(1,dos.count());
        uno.edit(id,"title","Notaría a las seis");
        uno.share(id,0);exchange();
        assertEquals(1,dos.count());dos.only("Notaría a las seis");
    }

    @Test public void restaurarUnaCopiaAntiguaNoPierdeNiDuplica() throws Exception {
        long id=uno.add("Previa",due,"none");
        File before=copy(uno,"antes");
        link();
        uno.share(id,0);
        dos.share(dos.add("De Dos",due,"none"),0);
        exchange();
        File later=copy(uno,"despues");
        dos.edit(dos.id("Previa"),"title","Previa cambiada");
        long added=uno.add("Posterior",due,"none");
        uno.share(added,0);
        exchange();
        for(File backup:new File[]{later,before}){
            restore(uno,backup);
            exchange();
            assertEquals(3,uno.count());assertEquals(3,dos.count());
            for(Phone p:new Phone[]{uno,dos})for(String title:new String[]{"Previa cambiada","Posterior","De Dos"})p.only(title);
            assertEquals("Dos",uno.only("De Dos").getString("shareFrom"));
            assertFalse(uno.only("Previa cambiada").has("shareFrom"));
        }
    }

    @Test public void movilNuevoSustituyeAlAnterior() throws Exception {
        link();
        uno.share(uno.add("Médico",due,"none"),0);exchange();
        Phone nuevo=new Phone(server);
        restore(nuevo,copy(uno,"mudanza"));
        assertTrue((Boolean)nuevo.with(ShareEngine::recoverable));
        nuevo.sync();
        assertFalse("No se une sin preguntar",nuevo.linked());
        assertEquals("",nuevo.with(ShareEngine::recover));
        nuevo.edit(nuevo.id("Médico"),"title","Médico de cabecera");
        nuevo.sync();dos.sync();
        dos.only("Médico de cabecera");
        uno.sync();
        assertFalse("El móvil anterior deja de recibir",uno.linked());
        assertEquals("y conserva sus citas",1,uno.count());
        nuevo.db.close();
    }

    @Test public void unaCitaDesaparecidaSinBorrarNoSePropaga() throws Exception {
        link();
        uno.share(uno.add("Colegio",due,"none"),0);exchange();
        uno.db.getWritableDatabase().execSQL("DELETE FROM items");
        exchange();
        assertEquals(1,dos.count());assertEquals(1,uno.count());
        uno.only("Colegio");
    }

    @Test public void muchasCitas() throws Exception {
        link();
        for(int i=0;i<25;i++){Phone p=i%2==0?uno:dos;p.share(p.add("Cita "+i,due+i*3600_000L,"none"),0);}
        exchange();
        assertEquals(25,uno.count());assertEquals(25,dos.count());
    }

    private static File copy(Phone phone,String name) throws Exception {
        File out=new File(phone.folder,name+".db");
        phone.db.getWritableDatabase().execSQL("VACUUM INTO '"+out.getPath()+"'");
        return out;
    }
    private static void restore(Phone phone,File copy) throws Exception {
        phone.db.close();
        for(String suffix:new String[]{"-wal","-shm","-journal"})new File(phone.file().getPath()+suffix).delete();
        Files.copy(copy.toPath(),phone.file().toPath(),StandardCopyOption.REPLACE_EXISTING);
        phone.open();
    }
}
