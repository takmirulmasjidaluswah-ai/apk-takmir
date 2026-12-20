package id.desa.mutiara.persatuanduka;


import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/** Menyajikan berkas milik aplikasi (berkas pembaruan APK dan foto kamera) lewat alamat content://. */
public class CacheProvider extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    private File berkas(Uri uri) {
        List<String> seg = uri.getPathSegments();
        if (seg.size() != 2 || getContext() == null) return null;
        String dir = seg.get(0);
        String nama = seg.get(1);
        if (!nama.matches("[A-Za-z0-9._-]+") || nama.startsWith(".")) return null;
        File dasar;
        if ("apk".equals(dir)) {
            dasar = getContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        } else if ("foto".equals(dir)) {
            dasar = new File(getContext().getCacheDir(), "foto");
        } else {
            return null;
        }
        return dasar == null ? null : new File(dasar, nama);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = berkas(uri);
        if (f == null) throw new FileNotFoundException(String.valueOf(uri));
        if (mode.contains("w") && f.getParentFile() != null) f.getParentFile().mkdirs();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode));
    }

    @Override
    public String getType(Uri uri) {
        List<String> seg = uri.getPathSegments();
        return !seg.isEmpty() && "apk".equals(seg.get(0)) ? "application/vnd.android.package-archive" : "image/jpeg";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
