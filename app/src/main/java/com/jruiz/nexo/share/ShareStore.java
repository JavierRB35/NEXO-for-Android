package com.jruiz.nexo.share;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.jruiz.nexo.core.RecurrenceEngine;
import com.jruiz.nexo.data.DatabaseHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Lo que Nexo recuerda de las citas compartidas. Vive en la misma base de datos, así que viaja en
 * las copias. Las tablas se crean al abrirla: no cambian la versión del esquema y las copias
 * siguen sirviendo en versiones anteriores de Nexo.
 */
public final class ShareStore {
    // Estados de una cita compartida.
    static final String NEW="new";         // recibida, sin crear todavía en este móvil
    static final String ACTIVE="active";   // se mantiene igual en los dos móviles
    static final String HIDDEN="hidden";   // recibida y borrada solo aquí
    static final String STOPPED="stopped"; // mía, ya no la comparto
    static final String DELETED="deleted"; // mía y borrada
    static final String GONE="gone";       // recibida y retirada por quien la compartió
    static final String ENDED="ended";     // el vínculo se rompió; la cita se queda

    /** Datos de una excepción de una serie que se comparten. El resto es personal. */
    private static final String[] OVERRIDE_KEYS={"title","body","dueAt","endAt","hasTime","allDay","timeZone","mapsUrl","durationMinutes","locationText"};

    static final class Link {
        String uid,state,pending,author,base,remote,removed;
        long itemId,occurrenceAt,rev,remoteRev;
        boolean mine,byMe;
        boolean incoming(){return remoteRev>rev;}
    }
    static final class Identity { String member,link,recovery,name,partner; long cursor; }

    private final DatabaseHelper helper;
    ShareStore(DatabaseHelper helper){this.helper=helper;}
    private SQLiteDatabase db(){return helper.getWritableDatabase();}

    // ── Enganches de DatabaseHelper ──────────────────────────────────

    public static void createTables(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS share_identity (id INTEGER PRIMARY KEY CHECK(id=1),member TEXT NOT NULL,link TEXT NOT NULL,"+
            "recovery TEXT NOT NULL,name TEXT NOT NULL DEFAULT '',partner TEXT NOT NULL DEFAULT '',cursor INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS share_links (uid TEXT PRIMARY KEY,item_id INTEGER NOT NULL DEFAULT 0,occurrence_at INTEGER NOT NULL DEFAULT 0,"+
            "mine INTEGER NOT NULL,author TEXT NOT NULL DEFAULT '',state TEXT NOT NULL,pending TEXT,base TEXT,rev INTEGER NOT NULL DEFAULT 0,"+
            "remote TEXT,remote_rev INTEGER NOT NULL DEFAULT 0,removed TEXT,by_me INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_share_links_item ON share_links(item_id,state)");
    }

    /** Borrar una cita propia la quita para los dos; borrar una recibida solo la oculta aquí. */
    public static void onItemPurged(SQLiteDatabase db,long itemId){
        db.execSQL("UPDATE share_links SET pending=CASE WHEN mine=1 THEN 'deleted' END,"+
            "state=CASE WHEN mine=1 THEN 'deleted' ELSE 'hidden' END WHERE state='active' AND item_id="+itemId);
    }

    /** Al partir una serie («esta y las siguientes»), la parte nueva sigue compartida. */
    public static void onSeriesSplit(DatabaseHelper helper,long oldId,long newId,long occurrenceAt){
        SQLiteDatabase db=helper.getWritableDatabase();
        try(Cursor c=db.rawQuery("SELECT 1 FROM share_links WHERE state='active' AND occurrence_at=0 AND item_id="+oldId,null)){
            if(c.moveToFirst())insert(db,newId,0);
        }
        db.execSQL("UPDATE share_links SET item_id="+newId+" WHERE state='active' AND item_id="+oldId+" AND occurrence_at>="+occurrenceAt);
    }

    private static void insert(SQLiteDatabase db,long itemId,long occurrenceAt){
        ContentValues v=new ContentValues();
        v.put("uid",UUID.randomUUID().toString());v.put("item_id",itemId);v.put("occurrence_at",occurrenceAt);
        v.put("mine",1);v.put("state",ACTIVE);
        db.insertOrThrow("share_links",null,v);
    }

    // ── Vínculo ──────────────────────────────────────────────────────

    Identity identity(){
        try(Cursor c=db().rawQuery("SELECT member,link,recovery,name,partner,cursor FROM share_identity",null)){
            if(!c.moveToFirst())return null;
            Identity i=new Identity();
            i.member=c.getString(0);i.link=c.getString(1);i.recovery=c.getString(2);i.name=c.getString(3);i.partner=c.getString(4);i.cursor=c.getLong(5);
            return i;
        }
    }

    /** Asocia esta base de datos al vínculo del móvil y vuelve a pedirlo todo al servidor. */
    void adopt(String member,String link,String recovery,String name){
        Identity old=identity();
        SQLiteDatabase db=db();
        db.beginTransaction();
        try{
            if(old!=null&&!old.link.equals(link))endLinks(db);
            ContentValues v=new ContentValues();
            v.put("id",1);v.put("member",member);v.put("link",link);v.put("recovery",recovery);v.put("name",name);
            v.put("partner",old!=null&&old.link.equals(link)?old.partner:"");v.put("cursor",0);
            db.insertWithOnConflict("share_identity",null,v,SQLiteDatabase.CONFLICT_REPLACE);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }

    /** Fin del vínculo: las citas se quedan en este móvil y dejan de estar compartidas. */
    void forget(){
        SQLiteDatabase db=db();
        db.beginTransaction();
        try{
            endLinks(db);
            db.delete("share_identity",null,null);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }

    private static void endLinks(SQLiteDatabase db){
        // Las filas con cita se conservan para reconocerla si se vuelve a compartir.
        db.execSQL("DELETE FROM share_links WHERE state<>'active' AND state<>'ended' AND state<>'stopped'");
        db.execSQL("UPDATE share_links SET state='ended',pending=NULL,base=NULL,rev=0,remote=NULL,remote_rev=0,removed=NULL");
    }

    void rename(String name){
        ContentValues v=new ContentValues();v.put("name",name);
        db().update("share_identity",v,null,null);
    }

    /** Guarda lo recibido antes de aplicarlo: si Nexo se cierra a medias, no se pierde nada. */
    void receive(JSONArray items,String name,String partner) throws JSONException {
        SQLiteDatabase db=db();
        Identity identity=identity();
        db.beginTransaction();
        try{
            long cursor=identity.cursor;
            for(int i=0;i<items.length();i++){
                JSONObject item=items.getJSONObject(i);
                receive(db,item,partner);
                cursor=Math.max(cursor,item.getLong("rev"));
            }
            if(cursor!=identity.cursor||!partner.equals(identity.partner)||!name.equals(identity.name)){
                ContentValues v=new ContentValues();v.put("cursor",cursor);v.put("partner",partner);v.put("name",name);
                db.update("share_identity",v,null,null);
            }
            if(!partner.equals(identity.partner)){
                ContentValues v=new ContentValues();v.put("author",partner);
                db.update("share_links",v,"mine=0 AND state<>'ended'",null);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }

    void receive(JSONObject item,String partner) throws JSONException {receive(db(),item,partner);}

    private static void receive(SQLiteDatabase db,JSONObject item,String partner) throws JSONException {
        String uid=item.getString("uid");
        boolean mine=item.getBoolean("mine");
        ContentValues row=new ContentValues();
        row.put("uid",uid);row.put("mine",mine?1:0);row.put("state",NEW);
        db.insertWithOnConflict("share_links",null,row,SQLiteDatabase.CONFLICT_IGNORE);
        ContentValues v=new ContentValues();
        v.put("mine",mine?1:0);v.put("author",mine?"":partner);
        v.put("remote",item.getJSONObject("payload").toString());v.put("remote_rev",item.getLong("rev"));
        if(item.isNull("removed"))v.putNull("removed");else v.put("removed",item.getString("removed"));
        v.put("by_me",item.optBoolean("byMe")?1:0);
        String rev=String.valueOf(item.getLong("rev"));
        db.update("share_links",v,"uid=? AND rev<CAST(? AS INTEGER) AND remote_rev<CAST(? AS INTEGER)",new String[]{uid,rev,rev});
    }

    // ── Citas compartidas ────────────────────────────────────────────

    private static final String COLUMNS="uid,item_id,occurrence_at,mine,author,state,pending,base,rev,remote,remote_rev,removed,by_me";

    private List<Link> query(String where){
        List<Link> out=new ArrayList<>();
        try(Cursor c=db().rawQuery("SELECT "+COLUMNS+" FROM share_links WHERE "+where,null)){
            while(c.moveToNext()){
                Link l=new Link();
                l.uid=c.getString(0);l.itemId=c.getLong(1);l.occurrenceAt=c.getLong(2);l.mine=c.getInt(3)==1;l.author=c.getString(4);
                l.state=c.getString(5);l.pending=c.getString(6);l.base=c.getString(7);l.rev=c.getLong(8);l.remote=c.getString(9);
                l.remoteRev=c.getLong(10);l.removed=c.getString(11);l.byMe=c.getInt(12)==1;
                out.add(l);
            }
        }
        return out;
    }
    List<Link> links(){return query("1 ORDER BY remote_rev,uid");}
    Link link(String uid){
        List<Link> found=query("uid='"+uid.replace("'","''")+"'");
        return found.isEmpty()?null:found.get(0);
    }
    int count(boolean mine){return query("state='active' AND mine="+(mine?1:0)).size();}

    void save(Link l){
        ContentValues v=new ContentValues();
        v.put("item_id",l.itemId);v.put("occurrence_at",l.occurrenceAt);v.put("state",l.state);v.put("pending",l.pending);
        v.put("base",l.base);v.put("rev",l.rev);v.put("remote",l.remote);v.put("remote_rev",l.remoteRev);v.put("removed",l.removed);
        db().update("share_links",v,"uid=?",new String[]{l.uid});
    }
    void remove(Link l){db().delete("share_links","uid=?",new String[]{l.uid});}

    private List<Link> forItem(long itemId,String extra){return query("state='active' AND item_id="+itemId+" AND "+extra);}

    /** Cómo está compartida la cita que se ve en pantalla: {@code scope} es "", "one" o "all". */
    JSONObject info(long itemId,long occurrenceAt) throws JSONException {
        JSONObject out=new JSONObject().put("scope","").put("from","");
        for(Link l:forItem(itemId,"1")){
            if(!l.mine)return out.put("from",l.author);
            if(l.occurrenceAt==0)out.put("scope","all");
            else if(l.occurrenceAt==occurrenceAt&&out.getString("scope").isEmpty())out.put("scope","one");
        }
        return out;
    }

    /** @param occurrenceAt 0 comparte la cita o la serie entera; si no, solo esa aparición. */
    String share(long itemId,long occurrenceAt) throws Exception {
        JSONObject item=helper.getItem(itemId);
        if(item.length()==0)return "Esa cita ya no existe.";
        if(item.optLong("dueAt")<=0)return "Ponle una fecha para poder compartirla.";
        if(!RecurrenceEngine.isRecurring(item.optString("recurrence")))occurrenceAt=0;
        SQLiteDatabase db=db();
        db.beginTransaction();
        try{
            for(Link l:forItem(itemId,"1")){
                if(!l.mine||l.occurrenceAt==0||l.occurrenceAt==occurrenceAt)return ""; // Ya está compartida.
                // Compartir la serie entera sustituye a las apariciones sueltas.
                if(occurrenceAt==0)stop(l);
            }
            List<Link> earlier=query("mine=1 AND state IN ('stopped','ended') AND item_id="+itemId+" AND occurrence_at="+occurrenceAt+" LIMIT 1");
            if(earlier.isEmpty())insert(db,itemId,occurrenceAt);
            else{
                Link l=earlier.get(0);
                l.state=ACTIVE;l.pending=null;l.base=null;
                save(l);
            }
            JSONObject payload=snapshot(forItem(itemId,"occurrence_at="+occurrenceAt).get(0));
            if(payload==null)return "Esa cita ya no existe.";
            if(payload.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>90_000)
                return "La descripción es demasiado larga para compartirla.";
            db.setTransactionSuccessful();
            return "";
        }finally{db.endTransaction();}
    }

    boolean unshare(long itemId,long occurrenceAt){
        boolean any=false;
        for(Link l:forItem(itemId,"mine=1 AND occurrence_at IN (0,"+occurrenceAt+")")){stop(l);any=true;}
        return any;
    }
    private void stop(Link l){l.state=STOPPED;l.pending=STOPPED;l.base=null;save(l);}

    // ── Conversión entre la cita local y lo que viaja ────────────────

    /** Aparición a la que se refiere el vínculo, o 0 si ya no existe en la serie. */
    private long occurrence(Link l,JSONObject series){
        JSONObject exception=helper.getRecurrenceException(l.itemId,l.occurrenceAt);
        if(DELETED.equals(exception.optString("state")))return 0;
        long due=series.optLong("dueAt"),until=series.optLong("recurrenceUntil");
        String recurrence=series.optString("recurrence");
        ZoneId zone=ZoneId.systemDefault();
        if(!RecurrenceEngine.isRecurring(recurrence))return 0;
        // Si cambió la hora de toda la serie, la aparición de ese mismo día es la compartida.
        LocalDate day=Instant.ofEpochMilli(l.occurrenceAt).atZone(zone).toLocalDate();
        List<Long> sameDay=RecurrenceEngine.occurrencesBetween(due,recurrence,until,day.atStartOfDay(zone).toInstant().toEpochMilli(),
            day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1,zone,5);
        if(sameDay.contains(l.occurrenceAt))return l.occurrenceAt;
        return sameDay.isEmpty()?0:sameDay.get(0);
    }

    /** Fotografía de lo que se comparte, o null si la cita ya no existe aquí. */
    JSONObject snapshot(Link l) throws Exception {
        if(l.itemId<=0)return null;
        JSONObject item=helper.getItemIncludingDeleted(l.itemId);
        if(item.length()==0||item.optLong("deletedAt")>0)return null;
        JSONObject previous=l.base==null?new JSONObject():new JSONObject(l.base);
        JSONObject repeat,exceptions;
        if(l.occurrenceAt>0){
            long key=occurrence(l,item);
            if(key<=0)return null;
            l.occurrenceAt=key;
            item=helper.getOccurrence(l.itemId,key);
            // Lo que la otra persona haga con la repetición de su copia no afecta a mi serie.
            repeat=previous.optJSONObject("repeat");
            exceptions=ShareMerge.object(previous);
            if(repeat==null)repeat=repeat(RecurrenceEngine.NONE,0,"");
        }else{
            repeat=repeat(item.optString("recurrence"),item.optLong("recurrenceUntil"),item.optString("recurrenceRule"));
            exceptions=exceptions(l.itemId);
        }
        return new JSONObject()
            .put("type",previous.optString("type",item.optString("type")))
            .put("category",previous.optString("category",item.optString("category")))
            .put("ref",previous.has("ref")?previous.get("ref"):new JSONObject().put("created",item.optLong("createdAt")).put("occurrence",l.occurrenceAt))
            .put("title",item.optString("title")).put("body",item.optString("body"))
            .put("when",new JSONObject().put("dueAt",item.optLong("dueAt")).put("endAt",item.optLong("endAt"))
                .put("hasTime",item.optBoolean("hasTime")).put("allDay",item.optBoolean("allDay"))
                .put("timeZone",item.optString("timeZone")).put("durationMinutes",item.optInt("durationMinutes")))
            .put("repeat",repeat)
            .put("place",new JSONObject().put("text",item.optString("locationText")).put("maps",item.optString("mapsUrl"))
                .put("lat",item.isNull("lat")?JSONObject.NULL:item.get("lat")).put("lon",item.isNull("lon")?JSONObject.NULL:item.get("lon")))
            .put("cancelled","cancelled".equals(item.optString("status")))
            .put(ShareMerge.EXCEPTIONS,exceptions);
    }

    private static JSONObject repeat(String recurrence,long until,String rule) throws JSONException {
        return new JSONObject().put("recurrence",recurrence).put("until",until).put("rule",rule);
    }

    private JSONObject exceptions(long seriesId) throws JSONException {
        JSONObject out=new JSONObject();
        try(Cursor c=db().rawQuery("SELECT occurrence_at,state,override_json FROM recurrence_exceptions WHERE series_id="+seriesId,null)){
            while(c.moveToNext()){
                String state=c.getString(1);
                JSONObject shared=new JSONObject(),override=parse(c.getString(2));
                if(shareable(state))shared.put("state",state);
                if(!DELETED.equals(state)){
                    JSONObject values=new JSONObject();
                    for(String key:OVERRIDE_KEYS)if(override.has(key))values.put(key,override.get(key));
                    if(values.length()>0)shared.put("o",values);
                }
                // «Completada» o «pospuesta» es personal: no viaja.
                if(shared.length()>0)out.put(String.valueOf(c.getLong(0)),shared);
            }
        }
        return out;
    }
    private static boolean shareable(String state){return DELETED.equals(state)||"cancelled".equals(state);}
    private static JSONObject parse(String json){
        try{return json==null||json.trim().isEmpty()?new JSONObject():new JSONObject(json);}
        catch(JSONException broken){return new JSONObject();}
    }

    /**
     * Al restaurar una copia anterior a compartir, mi cita ya está aquí, quizá con otro título.
     * Se reconoce por el momento exacto en que se creó, y así no se duplica.
     */
    boolean findOriginal(Link l,JSONObject payload){
        JSONObject ref=payload.optJSONObject("ref");
        if(ref==null||ref.optLong("created")<=0)return false;
        try(Cursor c=db().rawQuery("SELECT id FROM items WHERE deleted_at=0 AND created_at="+ref.optLong("created")+
                " AND id NOT IN (SELECT item_id FROM share_links WHERE state='active' AND occurrence_at="+ref.optLong("occurrence")+") LIMIT 1",null)){
            if(!c.moveToFirst())return false;
            l.itemId=c.getLong(0);
            l.occurrenceAt=ref.optLong("occurrence");
            return true;
        }
    }

    /** Crea en este móvil la cita recibida. Los avisos, adjuntos y enlaces son de cada uno. */
    long create(JSONObject payload,boolean mine) throws Exception {
        JSONObject in=new JSONObject().put("type",mine?payload.optString("type","event"):"event")
            .put("category",payload.optString("category","Otros")).put("source","shared")
            .put("status",payload.optBoolean("cancelled")?"cancelled":"pending").put("statusManual",payload.optBoolean("cancelled"));
        for(String part:ShareMerge.PARTS)putPart(in,part,payload);
        JSONObject place=payload.optJSONObject("place");
        if(place!=null)in.put("lat",place.opt("lat")).put("lon",place.opt("lon"));
        long id=helper.insertItem(in);
        JSONObject exceptions=ShareMerge.object(payload);
        for(java.util.Iterator<String> it=exceptions.keys();it.hasNext();){String key=it.next();applyException(id,key,exceptions.optJSONObject(key));}
        return id;
    }

    private static void putPart(JSONObject in,String part,JSONObject payload) throws JSONException {
        JSONObject group=payload.optJSONObject(part);
        switch(part){
            case "title":in.put("title",payload.optString("title"));break;
            case "body":in.put("body",payload.optString("body"));break;
            case "when":if(group!=null)for(String key:new String[]{"dueAt","endAt","hasTime","allDay","timeZone","durationMinutes"})if(group.has(key))in.put(key,group.get(key));break;
            case "repeat":if(group!=null)in.put("recurrence",group.optString("recurrence")).put("recurrenceUntil",group.optLong("until")).put("recurrenceRule",group.optString("rule"));break;
            case "place":if(group!=null)in.put("locationText",group.optString("text")).put("mapsUrl",group.optString("maps"));break;
            default:
        }
    }

    /** Aplica en la cita local solo los bloques que cambió la otra persona. */
    void apply(Link l,JSONObject remote,ShareMerge.Result changes) throws Exception {
        if(l.occurrenceAt>0){applyToOccurrence(l,remote,changes);return;}
        if(!changes.apply.isEmpty()){
            JSONObject in=new JSONObject().put("id",l.itemId);
            for(String part:changes.apply)putPart(in,part,remote);
            if(changes.apply.contains("cancelled"))putStatus(in,remote);
            helper.updateItem(in);
            if(changes.apply.contains("place")){
                JSONObject place=remote.optJSONObject("place");
                ContentValues v=new ContentValues();
                for(String key:new String[]{"lat","lon"})
                    if(place==null||place.isNull(key))v.putNull(key);else v.put(key,place.getDouble(key));
                db().update("items",v,"id=?",new String[]{String.valueOf(l.itemId)});
            }
        }
        JSONObject exceptions=ShareMerge.object(remote);
        for(String key:changes.applyExceptions)applyException(l.itemId,key,exceptions.optJSONObject(key));
    }

    private static void putStatus(JSONObject in,JSONObject remote) throws JSONException {
        boolean cancelled=remote.optBoolean("cancelled");
        in.put("status",cancelled?"cancelled":"pending").put("statusManual",cancelled);
    }

    private void applyException(long seriesId,String key,JSONObject shared) throws JSONException {
        long occurrenceAt=Long.parseLong(key);
        JSONObject old=helper.getRecurrenceException(seriesId,occurrenceAt),override=parse(old.optString("overrideJson"));
        String state=old.optString("state","active");
        if(shareable(state))state="active";
        for(String name:OVERRIDE_KEYS)override.remove(name);
        if(shared!=null){
            if(shareable(shared.optString("state")))state=shared.optString("state");
            JSONObject values=shared.optJSONObject("o");
            if(values!=null)for(String name:OVERRIDE_KEYS)if(values.has(name))override.put(name,values.get(name));
        }
        if("active".equals(state)&&override.length()==0)helper.deleteOccurrenceException(seriesId,occurrenceAt);
        else helper.saveOccurrenceException(seriesId,occurrenceAt,state,override);
    }

    private void applyToOccurrence(Link l,JSONObject remote,ShareMerge.Result changes) throws Exception {
        JSONObject old=helper.getRecurrenceException(l.itemId,l.occurrenceAt),override=parse(old.optString("overrideJson"));
        String state=old.optString("state","active");
        boolean touched=false;
        for(String part:changes.apply){
            if("repeat".equals(part))continue;
            if("cancelled".equals(part))state=remote.optBoolean("cancelled")?"cancelled":"active";
            else putPart(override,part,remote);
            touched=true;
        }
        if(touched)helper.saveOccurrenceException(l.itemId,l.occurrenceAt,state,override);
    }
}
