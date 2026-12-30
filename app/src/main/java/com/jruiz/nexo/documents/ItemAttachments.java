package com.jruiz.nexo.documents;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;

import com.jruiz.nexo.data.DatabaseHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Fotos y archivos de una nota o un evento. Los ficheros viven en la carpeta de adjuntos, que ya
 * entra en la copia .nexo; la tabla guarda solo su nombre, válido también tras restaurar en otro móvil.
 */
public final class ItemAttachments {
    /** Propietario provisional: adjuntos de una nota nueva que todavía no se ha guardado. */
    public static final long NOTE_DRAFT=-1L;
    private ItemAttachments(){}

    // ── Enganches de DatabaseHelper ──────────────────────────────────

    public static void createTables(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS item_attachments (id INTEGER PRIMARY KEY AUTOINCREMENT,item_id INTEGER NOT NULL,"+
            "file TEXT NOT NULL,name TEXT NOT NULL,mime TEXT NOT NULL DEFAULT '',created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_item_attachments_item ON item_attachments(item_id)");
    }

    public static void onItemPurged(SQLiteDatabase db,long itemId){
        db.delete("item_attachments","item_id=?",args(itemId));
    }

    /** Al partir una serie («esta y las siguientes»), las dos partes conservan los mismos ficheros. */
    public static void onSeriesSplit(SQLiteDatabase db,long oldId,long newId){
        db.execSQL("INSERT INTO item_attachments(item_id,file,name,mime,created_at) "+
            "SELECT "+newId+",file,name,mime,created_at FROM item_attachments WHERE item_id="+oldId+" ORDER BY id");
    }

    public static boolean references(SQLiteDatabase db,String path){
        try(Cursor c=db.rawQuery("SELECT 1 FROM item_attachments WHERE file=? LIMIT 1",new String[]{new File(path).getName()})){
            return c.moveToFirst();
        }
    }

    // ── Consulta ─────────────────────────────────────────────────────

    public static File folder(Context context){return new File(context.getFilesDir(),"attachments");}

    /** El identificador negativo es el adjunto único que traen los elementos creados al compartir un archivo con Nexo. */
    public static JSONArray list(Context context,DatabaseHelper helper,long owner) throws JSONException {
        JSONArray out=new JSONArray();
        if(owner>0){
            JSONObject single=single(helper,owner);
            if(single!=null)out.put(describe(context,single));
        }
        try(Cursor c=helper.getReadableDatabase().rawQuery(
            "SELECT id,file,name,mime,created_at FROM item_attachments WHERE item_id=? ORDER BY id",args(owner))){
            while(c.moveToNext())out.put(describe(context,row(c)));
        }
        return out;
    }

    public static JSONObject get(Context context,DatabaseHelper helper,long id) throws Exception {
        JSONObject found=null;
        if(id<0)found=single(helper,-id);
        else try(Cursor c=helper.getReadableDatabase().rawQuery(
            "SELECT id,file,name,mime,created_at FROM item_attachments WHERE id=?",args(id))){
            if(c.moveToFirst())found=row(c);
        }
        if(found==null)throw new IOException("Este adjunto ya no existe.");
        return describe(context,found);
    }

    private static JSONObject row(Cursor c) throws JSONException {
        return new JSONObject().put("id",c.getLong(0)).put("file",c.getString(1)).put("name",c.getString(2))
            .put("mime",c.getString(3)).put("createdAt",c.getLong(4));
    }

    private static JSONObject single(DatabaseHelper helper,long itemId) throws JSONException {
        JSONObject item=helper.getItem(itemId);
        String path=item.optString("attachmentPath","");
        if(path.isBlank())return null;
        String file=new File(path).getName(),name=item.optString("attachmentName","");
        return new JSONObject().put("id",-itemId).put("file",file).put("name",name.isBlank()?file:name)
            .put("mime",item.optString("attachmentMime","")).put("createdAt",item.optLong("createdAt"));
    }

    private static JSONObject describe(Context context,JSONObject row) throws JSONException {
        File file=new File(folder(context),row.getString("file"));
        String mime=DocumentProvider.mimeType(row.getString("name"),row.getString("mime"));
        boolean available=file.isFile();
        return row.put("path",file.getPath()).put("mime",mime).put("available",available)
            .put("size",available?file.length():0).put("photo",available&&AttachmentImporter.displayable(mime))
            .put("url",available?Uri.fromFile(file).toString():"");
    }

    // ── Cambios ──────────────────────────────────────────────────────

    /** {@code stored} ya está en la carpeta de adjuntos; si no se puede anotar, se retira para no dejar restos. */
    static long insert(DatabaseHelper helper,long owner,File stored,String name,String mime) throws IOException {
        try{
            if(owner!=NOTE_DRAFT&&helper.getItem(owner).optLong("id",0)<=0)throw new IOException("Este elemento ya no existe en Nexo.");
            ContentValues v=new ContentValues();
            v.put("item_id",owner);v.put("file",stored.getName());v.put("name",name);v.put("mime",mime);
            v.put("created_at",System.currentTimeMillis());
            return helper.getWritableDatabase().insertOrThrow("item_attachments",null,v);
        }catch(IOException | RuntimeException e){
            stored.delete();
            throw e;
        }
    }

    /** Los adjuntos de la nota sin guardar pasan a la nota recién creada. */
    public static boolean claimDraft(DatabaseHelper helper,long itemId){
        if(itemId<=0)return false;
        ContentValues v=new ContentValues();v.put("item_id",itemId);
        return helper.getWritableDatabase().update("item_attachments",v,"item_id=?",args(NOTE_DRAFT))>0;
    }

    public static boolean remove(Context context,DatabaseHelper helper,long id){
        try{
            String path=get(context,helper,id).getString("path");
            SQLiteDatabase db=helper.getWritableDatabase();
            int rows;
            if(id<0){
                ContentValues v=new ContentValues();
                v.put("attachment_path","");v.put("attachment_name","");v.put("attachment_mime","");
                rows=db.update("items",v,"id=?",args(-id));
            }else rows=db.delete("item_attachments","id=?",args(id));
            if(rows>0)deleteUnused(helper,new File(path));
            return rows>0;
        }catch(Exception e){return false;}
    }

    public static void discardDraft(Context context,DatabaseHelper helper){
        List<File> files=files(context,helper,NOTE_DRAFT);
        helper.getWritableDatabase().delete("item_attachments","item_id=?",args(NOTE_DRAFT));
        for(File file:files)deleteUnused(helper,file);
    }

    public static List<File> files(Context context,DatabaseHelper helper,long owner){
        List<File> out=new ArrayList<>();
        try(Cursor c=helper.getReadableDatabase().rawQuery("SELECT file FROM item_attachments WHERE item_id=?",args(owner))){
            while(c.moveToNext())out.add(new File(folder(context),c.getString(0)));
        }
        return out;
    }

    public static void deleteUnused(DatabaseHelper helper,File file){
        if(!helper.isAttachmentReferenced(file.getPath())&&file.isFile())file.delete();
    }

    private static String[] args(long value){return new String[]{String.valueOf(value)};}
}
