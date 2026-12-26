package com.jruiz.nexo.share;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** El QR lleva el mismo código de seis cifras que se puede escribir a mano. */
public final class ShareQr {
    private static final String PREFIX="NEXO:";
    private static final Pattern CONTENT=Pattern.compile("NEXO:(\\d{6})");

    private ShareQr(){}

    /** Dibujo del QR para un SVG de {@code size(code)} unidades de lado. */
    public static String path(String code){
        BitMatrix m=matrix(code);
        StringBuilder out=new StringBuilder();
        for(int y=0;y<m.getHeight();y++)for(int x=0;x<m.getWidth();x++){
            if(!m.get(x,y))continue;
            int start=x;
            while(x<m.getWidth()&&m.get(x,y))x++;
            out.append('M').append(start).append(' ').append(y).append('h').append(x-start).append("v1h-").append(x-start).append('z');
        }
        return out.toString();
    }
    public static int size(String code){return matrix(code).getWidth();}

    private static BitMatrix matrix(String code){
        Map<EncodeHintType,Object> hints=new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.MARGIN,4);
        try{return new QRCodeWriter().encode(PREFIX+code,BarcodeFormat.QR_CODE,0,0,hints);}
        catch(WriterException impossible){throw new IllegalStateException(impossible);}
    }

    /** Código que contiene un QR leído, o "" si no es de Nexo. */
    public static String read(String content){
        Matcher m=CONTENT.matcher(content==null?"":content.trim());
        return m.matches()?m.group(1):"";
    }
}
