package com.jruiz.nexo.documents;
import java.io.File;
import java.util.*;
/** Los adjuntos se prueban en Android (AttachmentDeviceTest); aquí basta con que no haya ninguno. */
public final class ItemAttachments {
    public static List<File> files(android.content.Context context,com.jruiz.nexo.data.DatabaseHelper db,long owner) { return new ArrayList<>(); }
    public static void deleteUnused(com.jruiz.nexo.data.DatabaseHelper db,File file) {}
}
