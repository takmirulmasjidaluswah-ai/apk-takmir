package id.takmir.adzan;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.widget.RemoteViews;

/**
 * Widget layar utama: menampilkan potongan ayat Al-Quran beserta artinya sebagai nasihat/penyemangat.
 * Berganti otomatis tiap 30 menit; tombol putar di pojok kanan atas untuk ayat berikutnya; ketuk widget untuk membuka aplikasi.
 */
public class AyatWidget extends AppWidgetProvider {
    /** Tata letak yang dipakai; diganti oleh ukuran Kecil dan Besar. */
    protected int tataLetak() { return R.layout.widget_ayat; }

    private static final String AKSI_LANJUT = "id.takmir.adzan.AYAT_LANJUT";
    private static final String PREF = "ayat_widget";
    private static final long SLOT_MS = 30L * 60L * 1000L;

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int i = 0; i < ids.length; i++) gambar(c, m, ids[i], tataLetak());
    }

    @Override public void onReceive(Context c, Intent intent) {
        if (AKSI_LANJUT.equals(intent.getAction())) {
            SharedPreferences p = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            p.edit().putInt("geser", p.getInt("geser", 0) + 1).apply();
            segarkan(c);
            return;
        }
        super.onReceive(c, intent);
    }

    /** Dipanggil saat warna tema aplikasi berubah. */
    public static void segarkan(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        perbarui(c, m, AyatWidget.class, R.layout.widget_ayat);
        perbarui(c, m, AyatWidgetKecil.class, R.layout.widget_ayat_kecil);
        perbarui(c, m, AyatWidgetBesar.class, R.layout.widget_ayat_besar);
    }

    private static void perbarui(Context c, AppWidgetManager m, Class<?> k, int layout) {
        int[] ids = m.getAppWidgetIds(new ComponentName(c, k));
        for (int i = 0; i < ids.length; i++) gambar(c, m, ids[i], layout);
    }

    public static void simpanTema(Context c, String a, String b, String g) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("tema_a", a).putString("tema_b", b).putString("tema_g", g).apply();
        segarkan(c);
    }

    private static int warna(SharedPreferences p, String k, int bawaan) {
        try { return Color.parseColor(p.getString(k, "")); } catch (Exception e) { return bawaan; }
    }

    private static double terang(int w) {
        return (0.299 * Color.red(w) + 0.587 * Color.green(w) + 0.114 * Color.blue(w)) / 255.0;
    }

    private static int indeks(Context c) {
        int n = AyatData.DAFTAR.length;
        int geser = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("geser", 0);
        long slot = System.currentTimeMillis() / SLOT_MS;
        return (int) (((slot + geser) % n + n) % n);
    }

    private static void gambar(Context c, AppWidgetManager m, int id, int layout) {
        String[] a = AyatData.DAFTAR[indeks(c)];
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        v.setTextViewText(R.id.wa_arab, a[0]);
        v.setTextViewText(R.id.wa_arti, "\u201C" + a[1] + "\u201D");
        v.setTextViewText(R.id.wa_sumber, a[2]);
        // Warna latar mengikuti tema aplikasi (agak transparan); warna teks disesuaikan agar tetap terbaca.
        SharedPreferences p = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        int tua = warna(p, "tema_b", Color.parseColor("#0A3328"));
        boolean gelap = terang(tua) < 0.62;
        v.setInt(R.id.wa_bg, "setColorFilter", Color.rgb(Color.red(tua), Color.green(tua), Color.blue(tua)));
        v.setInt(R.id.wa_bg, "setImageAlpha", 0xCC);
        int tArab = gelap ? Color.parseColor("#FFE9A8") : Color.parseColor("#4A3300");
        int tUtama = gelap ? Color.WHITE : Color.parseColor("#10201A");
        int tSumber = gelap ? Color.parseColor("#CFE5DA") : Color.parseColor("#2B4A3C");
        v.setTextColor(R.id.wa_arab, tArab); v.setTextColor(R.id.wa_arti, tUtama); v.setTextColor(R.id.wa_sumber, tSumber);
        int flag = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Intent buka = new Intent(c, MainActivity.class);
        v.setOnClickPendingIntent(R.id.wa_akar, PendingIntent.getActivity(c, 0, buka, flag));
        Intent lanjut = new Intent(c, AyatWidget.class); lanjut.setAction(AKSI_LANJUT);
        v.setOnClickPendingIntent(R.id.wa_lanjut, PendingIntent.getBroadcast(c, 1, lanjut, flag));
        m.updateAppWidget(id, v);
    }
}
