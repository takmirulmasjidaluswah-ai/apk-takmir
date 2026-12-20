package id.desa.mutiara.persatuanduka;


import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

/**
 * Memeriksa pemberitahuan terbaru ke server aplikasi secara berkala dan menampilkannya sebagai notifikasi.
 * Isi dan kategorinya diatur oleh pengurus di menu Pengaturan aplikasi.
 */
public class PollService extends JobService {
    static final int JOB_ID = 4201;

    static void jadwalkan(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            for (JobInfo j : js.getAllPendingJobs()) {
                if (j.getId() == JOB_ID) return;
            }
            JobInfo.Builder b = new JobInfo.Builder(JOB_ID, new ComponentName(c, PollService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .setPeriodic(15L * 60L * 1000L);
            js.schedule(b.build());
        } catch (Throwable ignore) {
            // jangan sampai aplikasi berhenti hanya karena penjadwalan gagal
        }
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    periksa(getApplicationContext());
                } catch (Throwable ignore) {
                    // percobaan berikutnya akan dijalankan penjadwal
                }
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    static String ambil(String alamat) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(alamat).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(25000);
        h.setInstanceFollowRedirects(true);
        h.setRequestProperty("User-Agent", "PersatuanDukaApp/" + BuildConfig.VERSION_NAME);
        try {
            int kode = h.getResponseCode();
            if (kode != 200) throw new IOException("HTTP " + kode);
            BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String baris;
            while ((baris = r.readLine()) != null) sb.append(baris);
            r.close();
            return sb.toString();
        } finally {
            h.disconnect();
        }
    }

    static boolean lebihBaru(String tag, String sekarang) {
        String[] a = tag.replaceFirst("^[vV]", "").split("\\.");
        String[] b = sekarang.replaceFirst("^[vV]", "").split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? angka(a[i]) : 0;
            int y = i < b.length ? angka(b[i]) : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    private static int angka(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    static boolean jamSenyap(JSONObject cfg) {
        int mulai = cfg == null ? 22 : cfg.optInt("senyapMulai", 22);
        int selesai = cfg == null ? 5 : cfg.optInt("senyapSelesai", 5);
        int jam = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (mulai == selesai) return false;
        if (mulai < selesai) return jam >= mulai && jam < selesai;
        return jam >= mulai || jam < selesai;
    }

    static void periksa(Context c) throws Exception {
        SharedPreferences sp = c.getSharedPreferences("pd", Context.MODE_PRIVATE);
        if (!sp.getBoolean("notif", true)) return;
        String dasar = BuildConfig.APP_URL;
        String alamat = dasar + (dasar.contains("?") ? "&" : "?") + "aksi=notif&repo="
                + URLEncoder.encode(BuildConfig.REPO, "UTF-8") + "&v=" + URLEncoder.encode(BuildConfig.VERSION_NAME, "UTF-8");
        JSONObject o = new JSONObject(ambil(alamat));
        if (!o.optBoolean("ok")) return;
        JSONObject cfg = o.optJSONObject("cfg");
        int selang = cfg == null ? 30 : cfg.optInt("interval", 30);
        long kini = System.currentTimeMillis();
        if (kini - sp.getLong("terakhir", 0L) < (selang - 5L) * 60000L) return;   // hormati selang pemeriksaan dari pengaturan
        sp.edit().putLong("terakhir", kini).apply();
        if (cfg != null && !cfg.optBoolean("aktif", true)) return;

        boolean awal = !sp.getBoolean("awal", false);          // pertama kali: tandai yang sudah ada tanpa membanjiri notifikasi
        boolean senyap = jamSenyap(cfg);
        Set<String> dilihat = new HashSet<String>(sp.getStringSet("dilihat", new HashSet<String>()));
        Set<String> sekarangAda = new HashSet<String>();
        JSONArray items = o.optJSONArray("items");
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.getJSONObject(i);
                String id = it.optString("id");
                if (id.length() == 0) continue;
                sekarangAda.add(id);
                if (dilihat.contains(id)) continue;
                if (awal) {
                    dilihat.add(id);
                } else if (!senyap) {
                    Notif.tampil(c, id, it.optString("judul", "Persatuan Duka"), it.optString("isi", ""));
                    dilihat.add(id);
                }
            }
        }
        // buang catatan lama yang sudah tidak ada di server agar tidak menumpuk
        Set<String> simpan = new HashSet<String>();
        for (String s : dilihat) {
            if (sekarangAda.contains(s)) simpan.add(s);
        }
        SharedPreferences.Editor ed = sp.edit().putStringSet("dilihat", simpan).putBoolean("awal", true);

        JSONObject apk = o.optJSONObject("apk");
        if (apk != null && apk.optBoolean("ok") && (cfg == null || cfg.optBoolean("update", true))) {
            String tag = apk.optString("tag");
            if (tag.length() > 0 && lebihBaru(tag, BuildConfig.VERSION_NAME) && !tag.equals(sp.getString("upd", "")) && !senyap && !awal) {
                Notif.tampil(c, "update-" + tag, "Pembaruan aplikasi tersedia",
                        "Versi " + tag + " siap dipasang. Buka aplikasi lalu ketuk nomor versi di bagian bawah.");
                ed.putString("upd", tag);
            }
        }
        ed.apply();
    }
}
