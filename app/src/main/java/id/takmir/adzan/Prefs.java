package id.takmir.adzan;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/** Penyimpanan pengaturan sederhana (SharedPreferences). */
final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("adzan", Context.MODE_PRIVATE);
    }

    /** Halaman yang dibuka di aplikasi: pilihan pengguna, atau alamat bawaan (Google Sites) dari res/values/strings.xml. */
    static String url(Context c) {
        String v = sp(c).getString("url", "");
        return v.isEmpty() ? c.getString(R.string.url_default).trim() : v;
    }

    /** Alamat web app Apps Script untuk jadwal dan audio. Bila pengguna memasukkan alamat /exec sendiri, itu yang dipakai. */
    static String urlApi(Context c) {
        String v = sp(c).getString("url", "");
        if (v.contains("script.google.com/macros")) {
            int q = v.indexOf('?');
            return q > 0 ? v.substring(0, q) : v;
        }
        return c.getString(R.string.url_api).trim();
    }
    static void setUrl(Context c, String v) { sp(c).edit().putString("url", v == null ? "" : v.trim()).apply(); }

    static String jadwal(Context c) { return sp(c).getString("jadwal", ""); }
    static void setJadwal(Context c, String json) {
        sp(c).edit().putString("jadwal", json).putLong("jadwalWaktu", System.currentTimeMillis()).apply();
    }
    static long jadwalWaktu(Context c) { return sp(c).getLong("jadwalWaktu", 0L); }

    static boolean aktif(Context c, int idx) { return sp(c).getBoolean("aktif" + idx, true); }
    static void setAktif(Context c, int idx, boolean v) { sp(c).edit().putBoolean("aktif" + idx, v).apply(); }

    static int volume(Context c) { return sp(c).getInt("volume", 100); }
    static void setVolume(Context c, int v) { sp(c).edit().putInt("volume", Math.max(0, Math.min(100, v))).apply(); }

    /** Nama berkas audio terunduh (di folder audio). Kosong bila belum ada. */
    static String berkasAdzan(Context c) { return sp(c).getString("berkasAdzan", ""); }
    static String berkasSubuh(Context c) { return sp(c).getString("berkasSubuh", ""); }
    static void setBerkas(Context c, String adzan, String subuh) {
        sp(c).edit().putString("berkasAdzan", adzan == null ? "" : adzan)
            .putString("berkasSubuh", subuh == null ? "" : subuh).apply();
    }

    static boolean shalawatAktif(Context c) { return sp(c).getBoolean("shalawatAktif", true); }
    static void setShalawatAktif(Context c, boolean v) { sp(c).edit().putBoolean("shalawatAktif", v).apply(); }
    static int shalawatMenit(Context c) { return sp(c).getInt("shalawatMenit", 5); }
    static void setShalawatMenit(Context c, int v) { sp(c).edit().putInt("shalawatMenit", Math.max(1, Math.min(30, v))).apply(); }
    static String berkasShalawat(Context c) { return sp(c).getString("berkasShalawat", ""); }
    static void setBerkasShalawat(Context c, String v) { sp(c).edit().putString("berkasShalawat", v == null ? "" : v).apply(); }

    /** Berkas shalawat tahrim; null bila belum diunduh. */
    static File fileShalawat(Context c) {
        String n = berkasShalawat(c);
        if (n.isEmpty()) return null;
        File f = new File(folderAudio(c), n);
        return f.exists() && f.length() > 10 * 1024 ? f : null;
    }

    static File folderAudio(Context c) {
        File d = new File(c.getFilesDir(), "audio");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Berkas yang dipakai untuk waktu idx (0 = Subuh). null bila tidak ada, maka dipakai nada bawaan. */
    static File fileUntuk(Context c, int idx) {
        String n = (idx == 0 && !berkasSubuh(c).isEmpty()) ? berkasSubuh(c) : berkasAdzan(c);
        if (n.isEmpty()) return null;
        File f = new File(folderAudio(c), n);
        return f.exists() && f.length() > 10 * 1024 ? f : null;
    }
}
