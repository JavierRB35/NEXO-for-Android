package com.jruiz.nexo.share;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Llamadas al servidor de «Compartir agenda» (server/compartir/schema.sql). La clave es pública:
 * solo permite usar las funciones share_*, que exigen el secreto de cada Nexo.
 */
final class ShareApi {
    private static final String BASE="https://nenmxcvfvxqdhxohbpbn.supabase.co/rest/v1/rpc/";
    private static final String PUBLIC_KEY="sb_publishable_K-oMJmfY1nD5CAdsnU0vew_528dUTzm";

    private ShareApi(){}

    /** Respuesta del servidor. Cualquier fallo de red o del servicio es una IOException. */
    static JSONObject call(String function,JSONObject arguments) throws IOException {
        HttpURLConnection connection=(HttpURLConnection)new URL(BASE+function).openConnection();
        try{
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(15_000);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey",PUBLIC_KEY);
            connection.setRequestProperty("Content-Type","application/json");
            byte[] body=arguments.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(body.length);
            try(OutputStream out=connection.getOutputStream()){out.write(body);}
            int status=connection.getResponseCode();
            if(status!=200)throw new IOException("El servicio de compartir ha respondido "+status);
            try(InputStream in=connection.getInputStream()){return new JSONObject(read(in));}
            catch(org.json.JSONException invalid){throw new IOException("Respuesta no válida del servicio de compartir",invalid);}
        }finally{connection.disconnect();}
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192];
        for(int n;(n=in.read(buffer))>0;)out.write(buffer,0,n);
        return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }
}
