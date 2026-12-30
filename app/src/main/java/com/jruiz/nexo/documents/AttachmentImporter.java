package com.jruiz.nexo.documents;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.provider.OpenableColumns;

import com.jruiz.nexo.data.DatabaseHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Guarda una foto o un archivo como adjunto. Las fotos se reducen porque la copia de seguridad es un
 * único archivo que se vuelve a subir entero; los archivos se conservan intactos.
 */
public final class AttachmentImporter {
    static final int PHOTO_SIDE=2048;
    private static final int PHOTO_QUALITY=82;
    /** Una foto así de ligera se guarda tal cual. */
    private static final long LIGHT_PHOTO=700L*1024;
    static final long MAX_FILE=25L*1024*1024;
    private static final long MAX_PHOTO_SOURCE=100L*1024*1024;
    private static final long LEFTOVER_MS=24L*60*60*1000;

    private AttachmentImporter(){}

    /** Carpeta de trabajo, fuera de los adjuntos: una copia de seguridad nunca ve un fichero a medias. */
    public static File workFolder(Context context) throws IOException {
        File folder=new File(context.getFilesDir(),"attachment_work");
        if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("No hay espacio para guardar el adjunto.");
        File[] files=folder.listFiles();
        if(files!=null)for(File file:files)
            if(System.currentTimeMillis()-file.lastModified()>LEFTOVER_MS)file.delete();
        return folder;
    }

    /** Fichero vacío en el que la cámara dejará la foto. */
    public static File newCameraFile(Context context) throws IOException {
        return File.createTempFile("camara_",".jpg",workFolder(context));
    }

    public static long camera(Context context,DatabaseHelper db,long owner,File taken) throws IOException {
        String name="Foto "+new SimpleDateFormat("yyyy-MM-dd HH.mm.ss",Locale.ROOT).format(new Date())+".jpg";
        return photo(context,db,owner,taken,name,"image/jpeg");
    }

    public static long uri(Context context,DatabaseHelper db,long owner,Uri uri,boolean photo) throws IOException {
        String name=DocumentFiles.safeName(displayName(context,uri));
        String mime=DocumentProvider.mimeType(name,context.getContentResolver().getType(uri));
        File copy=File.createTempFile("copia_",".tmp",workFolder(context));
        try{
            copy(context,uri,copy,photo?MAX_PHOTO_SOURCE:MAX_FILE,name);
            return photo?photo(context,db,owner,copy,name,mime):store(context,db,owner,copy,name,mime);
        }finally{
            copy.delete();
        }
    }

    private static long photo(Context context,DatabaseHelper db,long owner,File source,String name,String mime) throws IOException {
        BitmapFactory.Options size=new BitmapFactory.Options();
        size.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(source.getPath(),size);
        boolean small=size.outWidth>0&&Math.max(size.outWidth,size.outHeight)<=PHOTO_SIDE&&source.length()<=LIGHT_PHOTO;
        if(displayable(mime)&&(small||"image/gif".equals(mime)))return store(context,db,owner,source,name,mime);
        File reduced=File.createTempFile("foto_",".jpg",workFolder(context));
        try{
            if(!reduce(source,reduced))return store(context,db,owner,source,name,mime); // Mejor pesada que perdida.
            int dot=name.lastIndexOf('.');
            return store(context,db,owner,reduced,(dot>0?name.substring(0,dot):name)+".jpg","image/jpeg");
        }finally{
            reduced.delete();
        }
    }

    /** Mueve el fichero terminado a la carpeta de adjuntos y lo anota. */
    private static long store(Context context,DatabaseHelper db,long owner,File ready,String name,String mime) throws IOException {
        if(ready.length()>MAX_FILE)throw tooBig(name);
        File folder=ItemAttachments.folder(context);
        if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("No hay espacio para guardar el adjunto.");
        File stored=new File(folder,"nexo_"+java.util.UUID.randomUUID()+"_"+DocumentFiles.safeName(name));
        if(!ready.renameTo(stored))throw new IOException("No se pudo guardar el adjunto. Comprueba el espacio libre.");
        return ItemAttachments.insert(db,owner,stored,name,mime);
    }

    static boolean displayable(String mime){
        return "image/jpeg".equals(mime)||"image/png".equals(mime)||"image/webp".equals(mime)||"image/gif".equals(mime);
    }

    /** Devuelve false si Android no sabe leer la imagen. Aplica siempre la orientación con la que se hizo. */
    static boolean reduce(File source,File target){
        Bitmap bitmap=null,flat=null;
        try{
            bitmap=Build.VERSION.SDK_INT>=28?decode(source):decodeLegacy(source);
            if(bitmap==null)return false;
            flat=bitmap;
            if(bitmap.hasAlpha()){ // JPEG no tiene transparencia: el fondo pasa a blanco.
                flat=Bitmap.createBitmap(bitmap.getWidth(),bitmap.getHeight(),Bitmap.Config.ARGB_8888);
                Canvas canvas=new Canvas(flat);
                canvas.drawColor(Color.WHITE);
                canvas.drawBitmap(bitmap,0,0,null);
            }
            try(OutputStream out=new FileOutputStream(target)){
                return flat.compress(Bitmap.CompressFormat.JPEG,PHOTO_QUALITY,out);
            }
        }catch(IOException | RuntimeException | OutOfMemoryError e){
            return false;
        }finally{
            if(flat!=null&&flat!=bitmap)flat.recycle();
            if(bitmap!=null)bitmap.recycle();
        }
    }

    @android.annotation.TargetApi(28)
    private static Bitmap decode(File source) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(source),(decoder,info,origin)->{
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int width=info.getSize().getWidth(),height=info.getSize().getHeight(),longest=Math.max(width,height);
            if(longest>PHOTO_SIDE)decoder.setTargetSize(
                Math.max(1,Math.round(width*(float)PHOTO_SIDE/longest)),Math.max(1,Math.round(height*(float)PHOTO_SIDE/longest)));
        });
    }

    static Bitmap decodeLegacy(File source) throws IOException {
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(source.getPath(),options);
        int longest=Math.max(options.outWidth,options.outHeight);
        if(longest<=0)return null;
        options.inJustDecodeBounds=false;
        options.inSampleSize=1;
        while(longest/(options.inSampleSize*2)>=PHOTO_SIDE)options.inSampleSize*=2;
        Bitmap raw=BitmapFactory.decodeFile(source.getPath(),options);
        if(raw==null)return null;
        Matrix matrix=new Matrix();
        float scale=Math.min(1f,(float)PHOTO_SIDE/Math.max(raw.getWidth(),raw.getHeight()));
        matrix.postScale(scale,scale);
        switch(new ExifInterface(source.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)){
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: matrix.postScale(-1,1);break;
            case ExifInterface.ORIENTATION_ROTATE_180: matrix.postRotate(180);break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: matrix.postScale(1,-1);break;
            case ExifInterface.ORIENTATION_TRANSPOSE: matrix.postRotate(90);matrix.postScale(-1,1);break;
            case ExifInterface.ORIENTATION_ROTATE_90: matrix.postRotate(90);break;
            case ExifInterface.ORIENTATION_TRANSVERSE: matrix.postRotate(-90);matrix.postScale(-1,1);break;
            case ExifInterface.ORIENTATION_ROTATE_270: matrix.postRotate(270);break;
            default: break;
        }
        Bitmap out=Bitmap.createBitmap(raw,0,0,raw.getWidth(),raw.getHeight(),matrix,true);
        if(out!=raw)raw.recycle();
        return out;
    }

    private static void copy(Context context,Uri uri,File target,long limit,String name) throws IOException {
        try(InputStream in=context.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(target)){
            if(in==null)throw new IOException("El archivo seleccionado no está disponible.");
            byte[] buffer=new byte[64*1024];long total=0;int read;
            while((read=in.read(buffer))!=-1){
                total+=read;
                if(total>limit)throw tooBig(name);
                out.write(buffer,0,read);
            }
        }catch(SecurityException e){
            throw new IOException("El archivo seleccionado no está disponible.");
        }
    }

    private static IOException tooBig(String name){
        return new TooBigException("«"+name+"» ocupa más de 25 MB. No se adjunta para que tu copia de seguridad siga funcionando.");
    }
    /** Su mensaje está escrito para mostrarse tal cual. */
    public static final class TooBigException extends IOException {
        TooBigException(String message){super(message);}
    }

    private static String displayName(Context context,Uri uri){
        try(Cursor c=context.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)return c.getString(0);
        }catch(RuntimeException ignored){}
        String last=uri.getLastPathSegment();
        return last==null?"archivo":last;
    }
}
