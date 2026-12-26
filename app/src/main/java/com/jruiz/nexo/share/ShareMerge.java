package com.jruiz.nexo.share;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.TreeSet;

/**
 * Mezcla a tres bandas de una cita compartida. Cada bloque (título, horario, lugar…) se decide
 * por separado comparando con la última versión común: se aplica lo que cambió la otra persona,
 * salvo que aquí se haya cambiado el mismo bloque. En ese caso queda el que llega el último al
 * servidor, que es el de este móvil.
 */
public final class ShareMerge {
    /** Bloques que se sincronizan. La categoría y el tipo solo viajan al crear la cita. */
    static final String[] PARTS={"title","body","when","repeat","place","cancelled"};
    static final String EXCEPTIONS="ex";

    /** Resultado de la mezcla. */
    public static final class Result {
        /** Bloques que cambió la otra persona y hay que aplicar aquí. */
        public final List<String> apply;
        /** Apariciones de una serie que cambió la otra persona. */
        public final List<String> applyExceptions;
        Result(List<String> apply,List<String> applyExceptions){this.apply=apply;this.applyExceptions=applyExceptions;}
        public boolean isEmpty(){return apply.isEmpty()&&applyExceptions.isEmpty();}
    }

    private ShareMerge(){}

    public static Result merge(JSONObject base,JSONObject local,JSONObject remote){
        List<String> apply=new ArrayList<>(),applyExceptions=new ArrayList<>();
        for(String part:PARTS)
            if(remote.has(part)&&takeRemote(base.opt(part),local.opt(part),remote.opt(part)))apply.add(part);
        JSONObject baseEx=object(base),localEx=object(local),remoteEx=object(remote);
        TreeSet<String> keys=new TreeSet<>();
        addKeys(keys,localEx);addKeys(keys,remoteEx);
        for(String key:keys)
            if(takeRemote(baseEx.opt(key),localEx.opt(key),remoteEx.opt(key)))applyExceptions.add(key);
        return new Result(apply,applyExceptions);
    }

    private static boolean takeRemote(Object base,Object local,Object remote){
        return !same(local,remote)&&same(local,base);
    }

    /**
     * Nueva versión común tras aplicar lo recibido. Lo que se cambió aquí conserva la versión del
     * servidor, para que siga constando como pendiente de enviar.
     */
    static JSONObject rebase(JSONObject base,JSONObject before,JSONObject after,JSONObject remote) throws Exception {
        JSONObject next=new JSONObject(after.toString());
        for(String part:PARTS)if(!same(before.opt(part),base.opt(part)))put(next,part,remote.opt(part));
        JSONObject baseEx=object(base),beforeEx=object(before),remoteEx=object(remote),nextEx=object(next);
        TreeSet<String> keys=new TreeSet<>();
        addKeys(keys,baseEx);addKeys(keys,beforeEx);
        for(String key:keys)if(!same(beforeEx.opt(key),baseEx.opt(key)))put(nextEx,key,remoteEx.opt(key));
        next.put(EXCEPTIONS,nextEx);
        return next;
    }

    static JSONObject object(JSONObject payload){
        JSONObject ex=payload==null?null:payload.optJSONObject(EXCEPTIONS);
        return ex==null?new JSONObject():ex;
    }

    private static void put(JSONObject target,String key,Object value) throws Exception {
        if(value==null)target.remove(key);else target.put(key,value);
    }

    private static void addKeys(TreeSet<String> keys,JSONObject source){
        for(Iterator<String> it=source.keys();it.hasNext();)keys.add(it.next());
    }

    public static boolean same(Object a,Object b){return canonical(a).equals(canonical(b));}

    /** Texto estable: el servidor devuelve las claves en otro orden y los números con otro tipo. */
    static String canonical(Object value){
        if(value==null||value==JSONObject.NULL)return "null";
        if(value instanceof JSONObject){
            JSONObject object=(JSONObject)value;
            TreeSet<String> keys=new TreeSet<>();
            addKeys(keys,object);
            StringBuilder out=new StringBuilder("{");
            for(String key:keys)out.append(quote(key)).append(':').append(canonical(object.opt(key))).append(',');
            return out.append('}').toString();
        }
        if(value instanceof JSONArray){
            JSONArray array=(JSONArray)value;
            StringBuilder out=new StringBuilder("[");
            for(int i=0;i<array.length();i++)out.append(canonical(array.opt(i))).append(',');
            return out.append(']').toString();
        }
        if(value instanceof Number){
            double number=((Number)value).doubleValue();
            return number==Math.rint(number)&&Math.abs(number)<9e15?Long.toString(((Number)value).longValue()):Double.toString(number);
        }
        if(value instanceof Boolean)return value.toString();
        return quote(value.toString());
    }

    private static String quote(String text){return '"'+text.replace("\\","\\\\").replace("\"","\\\"")+'"';}
}
