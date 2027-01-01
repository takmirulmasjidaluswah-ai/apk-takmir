package id.takmir.adzan;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.widget.RemoteViews;

/**
 * Widget layar utama: menampilkan potongan ayat Al-Quran beserta artinya sebagai nasihat/penyemangat.
 * Berganti otomatis tiap 30 menit; tombol putar di pojok kanan atas untuk ayat berikutnya; ketuk widget untuk membuka aplikasi.
 */
public class AyatWidget extends AppWidgetProvider {
    private static final String AKSI_LANJUT = "id.takmir.adzan.AYAT_LANJUT";
    private static final String PREF = "ayat_widget";
    private static final long SLOT_MS = 30L * 60L * 1000L;

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int i = 0; i < ids.length; i++) gambar(c, m, ids[i]);
    }

    @Override public void onReceive(Context c, Intent intent) {
        if (AKSI_LANJUT.equals(intent.getAction())) {
            SharedPreferences p = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            p.edit().putInt("geser", p.getInt("geser", 0) + 1).apply();
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, AyatWidget.class));
            for (int i = 0; i < ids.length; i++) gambar(c, m, ids[i]);
            return;
        }
        super.onReceive(c, intent);
    }

    private static int indeks(Context c) {
        int n = AyatData.DAFTAR.length;
        int geser = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("geser", 0);
        long slot = System.currentTimeMillis() / SLOT_MS;
        return (int) (((slot + geser) % n + n) % n);
    }

    private static void gambar(Context c, AppWidgetManager m, int id) {
        String[] a = AyatData.DAFTAR[indeks(c)];
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_ayat);
        v.setTextViewText(R.id.wa_arab, a[0]);
        v.setTextViewText(R.id.wa_arti, "\u201C" + a[1] + "\u201D");
        v.setTextViewText(R.id.wa_sumber, a[2]);
        int flag = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Intent buka = new Intent(c, MainActivity.class);
        v.setOnClickPendingIntent(R.id.wa_akar, PendingIntent.getActivity(c, 0, buka, flag));
        Intent lanjut = new Intent(c, AyatWidget.class); lanjut.setAction(AKSI_LANJUT);
        v.setOnClickPendingIntent(R.id.wa_lanjut, PendingIntent.getBroadcast(c, 1, lanjut, flag));
        m.updateAppWidget(id, v);
    }
}
