package com.jruiz.nexo.backup;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

public final class FakeCloudProvider extends ContentProvider {
    static final Uri DOCUMENT=Uri.parse("content://com.jruiz.nexo.test.cloud/Nexo.nexo");
    private static volatile boolean broken;

    private File file(){return new File(getContext().getFilesDir(),"Nexo.nexo");}
    @Override public boolean onCreate(){return true;}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        if(broken)throw new FileNotFoundException("Archivo no disponible");
        return ParcelFileDescriptor.open(file(),ParcelFileDescriptor.parseMode(mode));
    }
    @Override public Bundle call(String method,String arg,Bundle extras){
        if("reset".equals(method)){broken=false;file().delete();}
        if("break".equals(method))broken=true;
        if("repair".equals(method))broken=false;
        return null;
    }
    @Override public Cursor query(Uri uri,String[] p,String s,String[] a,String o){return null;}
    @Override public String getType(Uri uri){return "application/zip";}
    @Override public Uri insert(Uri uri,ContentValues values){return null;}
    @Override public int delete(Uri uri,String s,String[] a){return 0;}
    @Override public int update(Uri uri,ContentValues v,String s,String[] a){return 0;}
}
