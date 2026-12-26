package com.jruiz.nexo.share;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;

import com.jruiz.nexo.data.DatabaseHelper;
import com.jruiz.nexo.reminders.ReminderScheduler;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * Mantiene iguales las citas compartidas de dos Nexo. Trae lo nuevo del servidor, lo mezcla con lo
 * que hay aquí y envía lo que falte. Cada paso se guarda antes de seguir, así que puede
 * interrumpirse en cualquier punto y continuar en la siguiente sincronización.
 */
final class ShareEngine {
    interface Server { JSONObject call(String function,JSONObject arguments) throws IOException; }

    static final class Notice {
        static final String ADDED="added",CHANGED="changed",REMOVED="removed",LINKED="linked",UNLINKED="unlinked";
        final String kind,title,who;
        final long itemId;
        Notice(String kind,String title,String who,long itemId){this.kind=kind;this.title=title;this.who=who;this.itemId=itemId;}
    }

    /** Margen de «Deshacer» antes de borrar la cita también en el otro móvil. */
    static final long UNDO_MS=15_000L;
    private static final int MAX_ROUNDS=6;

    private final Context context;
    private final SharedPreferences account;
    private final DatabaseHelper helper;
    private final ShareStore store;
    private final Server server;
    final List<Notice> notices=new ArrayList<>();
    /** Citas que el servidor no acepta, por ejemplo por su tamaño. */
    int rejected;
    /** Hay un borrado esperando a que pase el margen de «Deshacer». */
    boolean waitingUndo;

    ShareEngine(Context context,SharedPreferences account,DatabaseHelper helper,Server server){
        this.context=context;this.account=account;this.helper=helper;this.server=server;
        store=new ShareStore(helper);
    }

    // ── Vinculación ──────────────────────────────────────────────────

    boolean linked(){return account.getBoolean("linked",false);}
    private String secret(){return account.getString("secret","");}

    private void newCredentials(){
        account.edit().putString("secret",random()).putString("recovery",random()).commit();
    }
    private static String random(){
        byte[] bytes=new byte[32];
        new SecureRandom().nextBytes(bytes);
        StringBuilder out=new StringBuilder();
        for(byte b:bytes)out.append(String.format(java.util.Locale.ROOT,"%02x",b));
        return out.toString();
    }

    /** Pide un código para enseñárselo a la otra persona. Devuelve "" o el motivo del fallo. */
    String start(String name,long now) throws Exception {
        if(linked())return "linked";
        if(secret().isEmpty())newCredentials();
        JSONObject r=server.call("share_start",new JSONObject().put("p_name",name).put("p_secret",secret())
            .put("p_recovery",account.getString("recovery","")));
        if(!r.optBoolean("ok"))return r.optString("error","invalid");
        account.edit().putString("member",r.getString("member")).putString("link",r.getString("link"))
            .putString("name",name).putString("code",r.getString("code")).putLong("codeUntil",now+r.getLong("seconds")*1000).commit();
        return "";
    }

    String join(String code,String name) throws Exception {
        if(linked())return "linked";
        if(secret().isEmpty())newCredentials();
        JSONObject r=server.call("share_join",new JSONObject().put("p_code",code).put("p_name",name).put("p_secret",secret())
            .put("p_recovery",account.getString("recovery","")));
        if(!r.optBoolean("ok"))return r.optString("error","invalid");
        account.edit().putString("member",r.getString("member")).putString("link",r.getString("link")).putString("name",name).commit();
        sync();
        return "";
    }

    String rename(String name) throws Exception {
        if(linked()){
            JSONObject r=server.call("share_rename",new JSONObject().put("p_secret",secret()).put("p_name",name));
            if(!r.optBoolean("ok"))return r.optString("error","invalid");
            store.rename(name);
        }
        account.edit().putString("name",name).commit();
        return "";
    }

    void leave() throws Exception {
        if(!secret().isEmpty())server.call("share_leave",new JSONObject().put("p_secret",secret()));
        forget();
    }

    private void forget(){
        store.forget();
        String name=account.getString("name","");
        account.edit().clear().putString("name",name).commit();
    }

    /** La copia restaurada trae un vínculo que este móvil todavía no tiene. */
    boolean recoverable(){return !linked()&&store.identity()!=null;}

    /** Este móvil sustituye al anterior. */
    String recover() throws Exception {
        ShareStore.Identity identity=store.identity();
        if(identity==null)return "unknown";
        newCredentials();
        JSONObject r=server.call("share_recover",new JSONObject().put("p_recovery",identity.recovery).put("p_secret",secret()));
        if(!r.optBoolean("ok")){
            String error=r.optString("error","invalid");
            if("unknown".equals(error))forget();
            return error;
        }
        account.edit().putString("recovery",identity.recovery).putString("member",identity.member).putString("link",identity.link)
            .putString("name",r.optString("name",identity.name)).putBoolean("linked",true).commit();
        sync();
        return "";
    }
    /** Mis citas se quedan, pero este móvil no se une al vínculo de la copia. */
    void declineRecovery(){store.forget();}

    // ── Sincronización ───────────────────────────────────────────────

    /** @return si había un vínculo que revisar. */
    boolean sync() throws Exception {
        if(secret().isEmpty())return false;
        if(!pull())return false;
        if(push())pull(); // El servidor tenía algo más nuevo.
        push();
        return true;
    }

    /** Solo envía lo que haya cambiado aquí; no usa la red si no hay nada. */
    void sendChanges() throws Exception {
        if(!linked()||!matches(store.identity()))return;
        if(push()&&pull())push();
    }

    private boolean matches(ShareStore.Identity identity){
        return identity!=null&&identity.member.equals(account.getString("member",""))&&identity.link.equals(account.getString("link",""));
    }

    private boolean pull() throws Exception {
        for(boolean more=true;more;){
            // Una copia restaurada puede traer otro vínculo, o ninguno: manda el de este móvil.
            if(linked()&&!matches(store.identity()))adopt();
            long since=linked()?store.identity().cursor:0;
            JSONObject r=server.call("share_sync",new JSONObject().put("p_secret",secret()).put("p_since",since));
            if(!r.optBoolean("ok")||r.optBoolean("ended")){lost();return false;}
            if(r.isNull("partner"))return false; // El código sigue sin usarse.
            String partner=r.getString("partner");
            if(!linked()){
                account.edit().putBoolean("linked",true).remove("code").remove("codeUntil").commit();
                adopt();
                notices.add(new Notice(Notice.LINKED,"",partner,0));
            }
            store.receive(r.getJSONArray("items"),r.getString("name"),partner);
            more=r.optBoolean("more");
        }
        return true;
    }
    private void adopt(){
        store.adopt(account.getString("member",""),account.getString("link",""),account.getString("recovery",""),account.getString("name",""));
    }

    private void lost(){
        boolean was=linked();
        ShareStore.Identity identity=store.identity();
        forget();
        if(was)notices.add(new Notice(Notice.UNLINKED,"",identity==null?"":identity.partner,0));
    }

    /** @return true si conviene volver a pedir al servidor. */
    private boolean push() throws Exception {
        rejected=0;
        waitingUndo=false;
        boolean stale=false;
        String partner=store.identity().partner;
        for(ShareStore.Link link:store.links()){
            for(int round=0;round<MAX_ROUNDS;round++){
                Push push=settle(link.uid);
                if(push==null)break;
                JSONObject r=server.call("share_push",new JSONObject().put("p_secret",secret()).put("p_uid",link.uid).put("p_base",push.rev)
                    .put("p_payload",push.payload).put("p_removed",push.removed==null?JSONObject.NULL:push.removed));
                if(r.optBoolean("ok")){sent(link.uid,push,r.getLong("rev"));continue;}
                String error=r.optString("error");
                if("conflict".equals(error)){store.receive(r.getJSONObject("item"),partner);continue;}
                if("ended".equals(error)||"unknown".equals(error)){lost();return false;}
                if("forbidden".equals(error))stale=true;else rejected++;
                break;
            }
        }
        return stale;
    }

    private static final class Push { long rev; JSONObject payload=new JSONObject(); String removed; }

    private void sent(String uid,Push push,long rev){
        ShareStore.Link l=store.link(uid);
        l.rev=rev;
        if(push.removed==null)l.base=push.payload.toString();
        else l.pending=null;
        store.save(l);
    }

    /** Aplica lo recibido de una cita y devuelve lo que falte por enviar, o null si está al día. */
    private Push settle(String uid) throws Exception {
        List<Notice> found=new ArrayList<>();
        JSONArray cancelled=new JSONArray();
        long[] changedItem={0};
        Push push;
        // Todo en una transacción: ningún cambio hecho en la pantalla se cuela a medias.
        SQLiteDatabase db=helper.getWritableDatabase();
        db.beginTransaction();
        try{
            push=settle(store.link(uid),found,cancelled,changedItem);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        cancel(cancelled);
        if(changedItem[0]>0)refreshReminders(changedItem[0]);
        notices.addAll(found);
        return push;
    }

    private Push settle(ShareStore.Link l,List<Notice> found,JSONArray cancelled,long[] changedItem) throws Exception {
        if(l==null)return null;
        JSONObject local=store.snapshot(l);

        // Un borrado mío, mientras no se deshaga, gana a cualquier cambio.
        if(ShareStore.DELETED.equals(l.state)&&local!=null){l.state=ShareStore.ACTIVE;l.pending=null;l.base=null;store.save(l);}
        if(l.pending!=null){
            if(l.incoming()){accept(l);if(l.removed!=null)l.pending=null;store.save(l);}
            if(l.pending==null)return null;
            Push push=new Push();
            push.rev=l.rev;push.removed=l.pending;
            return push;
        }

        if(l.incoming()&&l.removed!=null){
            if(ShareStore.ACTIVE.equals(l.state)){
                if(l.mine)l.state=ShareStore.STOPPED; // Retirada desde otra copia de este Nexo.
                else{
                    if(local!=null){
                        cancelReminders(l.itemId,cancelled);
                        helper.setItemDeleted(l.itemId,true);
                        if(!l.byMe)found.add(new Notice(Notice.REMOVED,local.optString("title"),l.author,0));
                    }
                    gone(l);
                }
            }else if(!l.mine)gone(l);
            accept(l);
            l.base=null;
            store.save(l);
            return null;
        }

        switch(l.state){
            case ShareStore.STOPPED:case ShareStore.DELETED:
                if(l.incoming()){accept(l);store.save(l);}
                return null;
            case ShareStore.HIDDEN:
                if(local==null)return null; // Lo recibido queda guardado por si se recupera.
                l.state=ShareStore.ACTIVE;
                store.save(l);
                break;
            case ShareStore.ENDED:
                if(!l.incoming())return null;
                l.state=ShareStore.ACTIVE;
                if(local==null)return create(l,found,changedItem);
                break;
            case ShareStore.ACTIVE:break;
            default: // Nueva, o retirada y vuelta a compartir.
                if(!l.incoming())return null;
                if(!l.mine||!store.findOriginal(l,new JSONObject(l.remote)))return create(l,found,changedItem);
                l.state=ShareStore.ACTIVE;
                local=store.snapshot(l);
                if(local==null)return create(l,found,changedItem);
        }

        if(local==null){
            JSONObject item=helper.getItemIncludingDeleted(l.itemId);
            if(item.length()==0){
                // Desapareció sin que nadie la borrara (por ejemplo, al rehacer la agenda): se recupera.
                if(l.incoming()||l.base!=null)return create(l,found,changedItem);
                store.remove(l);
                return null;
            }
            long deletedAt=item.optLong("deletedAt");
            if(deletedAt>0&&System.currentTimeMillis()-deletedAt<UNDO_MS){waitingUndo=true;return null;}
            if(!l.mine){l.state=ShareStore.HIDDEN;store.save(l);return null;}
            l.state=ShareStore.DELETED;
            l.pending=ShareStore.DELETED;
            store.save(l);
            Push push=new Push();
            push.rev=l.incoming()?l.remoteRev:l.rev;push.removed=ShareStore.DELETED;
            return push;
        }

        if(l.incoming()){
            JSONObject remote=new JSONObject(l.remote),base=l.base==null?local:new JSONObject(l.base);
            ShareMerge.Result changes=ShareMerge.merge(base,local,remote);
            if(!changes.isEmpty()){
                store.apply(l,remote,changes);
                changedItem[0]=l.itemId;
                if(!l.byMe)found.add(new Notice(Notice.CHANGED,remote.optString("title"),store.identity().partner,l.itemId));
            }
            l.base=base.toString();
            JSONObject after=store.snapshot(l);
            JSONObject common=ShareMerge.rebase(base,local,after,remote);
            if(l.occurrenceAt>0){
                common.put("repeat",remote.opt("repeat"));
                common.put(ShareMerge.EXCEPTIONS,ShareMerge.object(remote));
            }
            l.base=common.toString();
            accept(l);
            store.save(l);
            local=store.snapshot(l);
        }

        if(l.base!=null&&equal(local,new JSONObject(l.base)))return null;
        Push push=new Push();
        push.rev=l.rev;push.payload=local;
        return push;
    }

    private static boolean equal(JSONObject a,JSONObject b){
        for(String part:ShareMerge.PARTS)if(!ShareMerge.same(a.opt(part),b.opt(part)))return false;
        return ShareMerge.same(ShareMerge.object(a),ShareMerge.object(b));
    }

    private static void accept(ShareStore.Link l){l.rev=l.remoteRev;l.remote=null;}
    private static void gone(ShareStore.Link l){l.state=ShareStore.GONE;l.itemId=0;l.occurrenceAt=0;}

    private Push create(ShareStore.Link l,List<Notice> found,long[] changedItem) throws Exception {
        boolean arriving=l.incoming();
        JSONObject payload=new JSONObject(arriving?l.remote:l.base);
        l.itemId=store.create(payload,l.mine);
        l.occurrenceAt=0;
        l.state=ShareStore.ACTIVE;
        l.base=payload.toString();
        l.base=store.snapshot(l).toString();
        if(arriving){
            accept(l);
            if(!l.mine&&!l.byMe)found.add(new Notice(Notice.ADDED,payload.optString("title"),l.author,l.itemId));
        }
        store.save(l);
        changedItem[0]=l.itemId;
        return null;
    }

    // ── Avisos programados ───────────────────────────────────────────

    private void cancelReminders(long itemId,JSONArray out){
        JSONArray active=helper.getActiveRemindersForItem(itemId);
        for(int i=0;i<active.length();i++){
            JSONObject r=active.optJSONObject(i);
            if(r==null)continue;
            helper.setReminderEnabled(r.optLong("id"),false);
            out.put(r.optLong("id"));
        }
    }
    private void cancel(JSONArray ids){for(int i=0;i<ids.length();i++)ReminderScheduler.cancel(context,ids.optLong(i));}

    private void refreshReminders(long itemId){
        JSONArray active=helper.getActiveRemindersForItem(itemId);
        for(int i=0;i<active.length();i++){JSONObject r=active.optJSONObject(i);if(r!=null)ReminderScheduler.cancel(context,r.optLong("id"));}
        JSONArray next=helper.rescheduleRemindersForItem(itemId);
        for(int i=0;i<next.length();i++){
            JSONObject r=next.optJSONObject(i);
            if(r!=null)ReminderScheduler.schedule(context,r.optLong("id"),r.optString("title"),r.optLong("triggerAt"));
        }
    }
}
