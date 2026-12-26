package com.jruiz.nexo.share;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Servidor en memoria con las mismas reglas que server/compartir/schema.sql. Permite cortar la red
 * y perder respuestas. El servidor real se prueba aparte en ShareServerTest.
 */
class ShareTestServer implements ShareEngine.Server {
    private static final class Member { String id=UUID.randomUUID().toString(),name,secret,recovery; }
    private static final class Item { String uid,removed; JSONObject payload; Member author,by; long rev; }

    private final List<Member> members=new ArrayList<>();
    private final Map<String,Item> items=new LinkedHashMap<>();
    private final String link=UUID.randomUUID().toString();
    private String code="";
    private long rev;
    private boolean ended;
    boolean offline,loseNextAnswer;
    int calls;

    static ShareTestServer create(){return new ShareTestServer();}

    @Override public synchronized JSONObject call(String function,JSONObject a) throws IOException {
        calls++;
        if(offline)throw new IOException("Sin conexión");
        try{
            JSONObject answer=new JSONObject(answer(function,new JSONObject(a.toString())).toString());
            if(loseNextAnswer){loseNextAnswer=false;throw new IOException("Respuesta perdida");}
            return answer;
        }catch(org.json.JSONException e){throw new IOException(e);}
    }

    private JSONObject answer(String function,JSONObject a) throws org.json.JSONException {
        if("share_start".equals(function)){
            Member m=new Member();
            m.name=a.getString("p_name");m.secret=a.getString("p_secret");m.recovery=a.getString("p_recovery");
            members.add(m);
            code="482915";
            return ok().put("member",m.id).put("link",link).put("code",code).put("seconds",600);
        }
        if("share_join".equals(function)){
            if(code.isEmpty()||!code.equals(a.getString("p_code")))return error("code");
            code="";
            Member m=new Member();
            m.name=a.getString("p_name");m.secret=a.getString("p_secret");m.recovery=a.getString("p_recovery");
            members.add(m);
            return ok().put("member",m.id).put("link",link).put("partner",members.get(0).name);
        }
        if("share_recover".equals(function)){
            for(Member m:members)if(!ended&&m.recovery.equals(a.getString("p_recovery"))){
                m.secret=a.getString("p_secret");
                return ok().put("member",m.id).put("link",link).put("name",m.name);
            }
            return error("unknown");
        }
        Member me=null,partner=null;
        for(Member m:members)if(m.secret.equals(a.getString("p_secret")))me=m;
        if(me==null)return error("unknown");
        for(Member m:members)if(m!=me)partner=m;
        switch(function){
            case "share_rename":me.name=a.getString("p_name");return ok();
            case "share_leave":ended=true;items.clear();return ok();
            case "share_sync":
                JSONArray news=new JSONArray();
                List<Item> sorted=new ArrayList<>(items.values());
                sorted.sort((x,y)->Long.compare(x.rev,y.rev));
                for(Item i:sorted)if(i.rev>a.getLong("p_since")&&news.length()<2)news.put(json(i,me));
                return ok().put("member",me.id).put("link",link).put("name",me.name)
                    .put("partner",partner==null?JSONObject.NULL:partner.name).put("ended",ended)
                    .put("items",news).put("more",news.length()==2);
            case "share_push":
                if(ended)return error("ended");
                Item item=items.get(a.getString("p_uid"));
                String removed=a.isNull("p_removed")?null:a.getString("p_removed");
                if(item!=null&&item.rev!=a.getLong("p_base"))return error("conflict").put("item",json(item,me));
                if(item==null&&removed!=null)return ok().put("rev",0);
                if(item!=null&&item.author!=me&&(removed!=null||item.removed!=null))return error("forbidden");
                if(item==null){item=new Item();item.uid=a.getString("p_uid");item.author=me;items.put(item.uid,item);}
                item.by=me;item.rev=++rev;item.removed=removed;
                item.payload=removed==null?a.getJSONObject("p_payload"):new JSONObject();
                return ok().put("rev",item.rev);
            default:return error("invalid");
        }
    }
    private static JSONObject json(Item i,Member me) throws org.json.JSONException {
        return new JSONObject().put("uid",i.uid).put("rev",i.rev).put("mine",i.author==me).put("byMe",i.by==me)
            .put("removed",i.removed==null?JSONObject.NULL:i.removed).put("payload",i.payload);
    }
    private static JSONObject ok() throws org.json.JSONException {return new JSONObject().put("ok",true);}
    private static JSONObject error(String e) throws org.json.JSONException {return new JSONObject().put("ok",false).put("error",e);}
}
