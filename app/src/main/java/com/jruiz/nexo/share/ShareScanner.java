package com.jruiz.nexo.share;

import android.app.Activity;

import com.google.android.gms.common.moduleinstall.InstallStatusListener;
import com.google.android.gms.common.moduleinstall.ModuleInstall;
import com.google.android.gms.common.moduleinstall.ModuleInstallClient;
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest;
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

/**
 * Lector de QR de los servicios de Google Play. La cámara la abre Google, así que Nexo no pide
 * permiso de cámara. La primera vez puede tener que descargar el lector.
 */
public final class ShareScanner {
    public interface Callback {
        void read(String content);
        void cancelled();
        void unavailable();
        void downloading();
    }
    private ShareScanner(){}

    public static void scan(Activity activity,Callback callback){
        GmsBarcodeScanner scanner=GmsBarcodeScanning.getClient(activity,
            new GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build());
        ModuleInstallClient modules=ModuleInstall.getClient(activity);
        InstallStatusListener progress=new InstallStatusListener(){
            @Override public void onInstallStatusUpdated(ModuleInstallStatusUpdate update){
                int state=update.getInstallState();
                if(state==ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED){
                    modules.unregisterListener(this);
                    open(activity,scanner,callback);
                }else if(state==ModuleInstallStatusUpdate.InstallState.STATE_FAILED||state==ModuleInstallStatusUpdate.InstallState.STATE_CANCELED){
                    modules.unregisterListener(this);
                    callback.unavailable();
                }
            }
        };
        modules.installModules(ModuleInstallRequest.newBuilder().addApi(scanner).setListener(progress).build())
            .addOnSuccessListener(activity,response->{
                if(response.areModulesAlreadyInstalled()){modules.unregisterListener(progress);open(activity,scanner,callback);}
                else callback.downloading();
            })
            .addOnFailureListener(activity,failure->callback.unavailable());
    }

    private static void open(Activity activity,GmsBarcodeScanner scanner,Callback callback){
        if(activity.isFinishing()||activity.isDestroyed())return;
        scanner.startScan()
            .addOnSuccessListener(barcode->callback.read(barcode.getRawValue()))
            .addOnCanceledListener(callback::cancelled)
            .addOnFailureListener(failure->callback.unavailable());
    }
}
