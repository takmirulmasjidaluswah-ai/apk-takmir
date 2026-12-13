package id.takmir.adzan;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;

/** Membuka aplikasi web takmir di WebView + pengaturan adzan di perangkat. */
public class MainActivity extends Activity {
    private WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Tanpa bar judul: tampilan web memenuhi layar dan menyatu dengan aplikasi.
        getWindow().setStatusBarColor(0xFF0F5D6A);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);   // aplikasi Apps Script di dalam Google Sites
        s.setUserAgentString(s.getUserAgentString() + " AdzanTakmirApp/1.3");   // dikenali web untuk menyembunyikan lonceng
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if ("adzantakmir".equals(r.getUrl().getScheme())) {   // tautan dari halaman web: adzantakmir://pengaturan
                    ui.post(new Runnable() { @Override public void run() { dialogAdzan(); } });
                    return true;
                }
                if (!r.isForMainFrame()) return false;
                String h = r.getUrl().getHost() == null ? "" : r.getUrl().getHost();
                if (h.endsWith("google.com") || h.endsWith("googleusercontent.com")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (Exception ignored) {}
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onJsAlert(WebView v, String u, String m, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(m)
                    .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { r.confirm(); } })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        @Override public void onCancel(DialogInterface d) { r.cancel(); } }).show();
                return true;
            }
            @Override public boolean onJsConfirm(WebView v, String u, String m, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(m)
                    .setPositiveButton("Ya", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { r.confirm(); } })
                    .setNegativeButton("Batal", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { r.cancel(); } })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        @Override public void onCancel(DialogInterface d) { r.cancel(); } }).show();
                return true;
            }
        });

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        if (Prefs.url(this).isEmpty()) {
            dialogAlamat(true);
        } else {
            web.loadUrl(Prefs.url(this));
            segarkanLatar(false);
        }
        bukaPengaturanBilaDiminta(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        bukaPengaturanBilaDiminta(i);
    }

    /** Jalan pintas peluncur (tekan lama ikon aplikasi) membuka pengaturan adzan. */
    private void bukaPengaturanBilaDiminta(Intent i) {
        if (i != null && "id.takmir.adzan.PENGATURAN".equals(i.getAction())) {
            ui.post(new Runnable() { @Override public void run() { dialogAdzan(); } });
        }
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void segarkanLatar(final boolean beriTahu) {
        new Thread(new Runnable() {
            @Override public void run() {
                final String galat = Penjadwal.semua(getApplicationContext());
                if (beriTahu) ui.post(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(MainActivity.this, galat == null ? "Jadwal dan audio diperbarui." : "Catatan: " + galat, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void dialogAlamat(final boolean pertama) {
        final EditText et = new EditText(this);
        et.setHint("https://script.google.com/macros/s/.../exec");
        et.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        et.setText(Prefs.url(this));
        new AlertDialog.Builder(this)
            .setTitle("Alamat halaman")
            .setMessage("Alamat halaman yang dibuka aplikasi (Google Sites atau alamat web app berakhiran /exec). Kosongkan lalu Simpan untuk kembali ke alamat bawaan.")
            .setView(et)
            .setCancelable(!pertama)
            .setPositiveButton("Simpan", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String u = et.getText().toString().trim();
                    if (!u.isEmpty() && !u.startsWith("https://")) { Toast.makeText(MainActivity.this, "Alamat harus diawali https://", Toast.LENGTH_LONG).show(); dialogAlamat(pertama); return; }
                    Prefs.setUrl(MainActivity.this, u);
                    web.loadUrl(Prefs.url(MainActivity.this));
                    segarkanLatar(true);
                }
            })
            .setNegativeButton(pertama ? null : "Batal", null)
            .show();
    }

    private String ringkasan() {
        StringBuilder sb = new StringBuilder();
        try {
            String j = Prefs.jadwal(this);
            if (j.isEmpty()) return "Jadwal belum diambil. Tekan \"Segarkan jadwal & audio\".";
            JSONObject o = new JSONObject(j);
            JSONObject jam = o.getJSONObject("jam");
            sb.append("Jadwal ").append(o.optString("tanggal")).append(" (").append(o.optString("zona")).append(")\n");
            for (int i = 0; i < Penjadwal.KUNCI.length; i++) {
                sb.append(Penjadwal.LABEL[i]).append(": ").append(jam.optString(Penjadwal.KUNCI[i], "-")).append("\n");
            }
            sb.append("Diperbarui: ").append(DateFormat.getDateTimeInstance().format(new Date(Prefs.jadwalWaktu(this)))).append("\n");
        } catch (Exception e) { return "Data jadwal rusak. Tekan Segarkan."; }
        sb.append("Audio adzan: ").append(Prefs.fileUntuk(this, 1) != null ? "siap (tersimpan di HP)" : "belum diunduh, memakai nada bawaan").append("\n");
        sb.append("Shalawat tahrim: ").append(Prefs.fileShalawat(this) != null ? "siap" : "belum ada audio (unggah berkas bernama \"tahrim\" di folder audio)").append("\n");
        sb.append("Audio Subuh: ").append(Prefs.fileUntuk(this, 0) != null && !Prefs.berkasSubuh(this).isEmpty() ? "siap" : "memakai audio adzan biasa");
        return sb.toString();
    }

    private void dialogAdzan() {
        LinearLayout kol = new LinearLayout(this);
        kol.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        kol.setPadding(p, p, p, p);

        TextView status = new TextView(this);
        status.setText(ringkasan());
        kol.addView(status);

        TextView t = new TextView(this);
        t.setText("\nAlarm aktif per waktu:");
        kol.addView(t);
        for (int i = 0; i < Penjadwal.LABEL.length; i++) {
            final int idx = i;
            CheckBox cb = new CheckBox(this);
            cb.setText(Penjadwal.LABEL[i]);
            cb.setChecked(Prefs.aktif(this, i));
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton v, boolean c) {
                    Prefs.setAktif(MainActivity.this, idx, c);
                    Penjadwal.pasang(MainActivity.this);
                }
            });
            kol.addView(cb);
        }

        TextView tv = new TextView(this);
        tv.setText("\nVolume adzan: " + Prefs.volume(this) + "%");
        kol.addView(tv);
        final TextView tvVol = tv;
        SeekBar sb = new SeekBar(this);
        sb.setMax(100);
        sb.setProgress(Prefs.volume(this));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean u) { tvVol.setText("\nVolume adzan: " + v + "%"); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { Prefs.setVolume(MainActivity.this, s.getProgress()); }
        });
        kol.addView(sb);

        CheckBox cs = new CheckBox(this);
        cs.setText("Putar shalawat tahrim sebelum adzan");
        cs.setChecked(Prefs.shalawatAktif(this));
        cs.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean c) {
                Prefs.setShalawatAktif(MainActivity.this, c);
                Penjadwal.pasang(MainActivity.this);
            }
        });
        kol.addView(cs);
        final TextView tvMenit = new TextView(this);
        tvMenit.setText("Mulai " + Prefs.shalawatMenit(this) + " menit sebelum adzan");
        kol.addView(tvMenit);
        SeekBar sm = new SeekBar(this);
        sm.setMax(29);                                   // 1..30 menit
        sm.setProgress(Prefs.shalawatMenit(this) - 1);
        sm.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s2, int v, boolean u) { tvMenit.setText("Mulai " + (v + 1) + " menit sebelum adzan"); }
            @Override public void onStartTrackingTouch(SeekBar s2) {}
            @Override public void onStopTrackingTouch(SeekBar s2) {
                Prefs.setShalawatMenit(MainActivity.this, s2.getProgress() + 1);
                Penjadwal.pasang(MainActivity.this);
            }
        });
        kol.addView(sm);

        TextView tn = new TextView(this);
        tn.setText("\nNotifikasi melayang:");
        kol.addView(tn);
        String[][] kat = {
            {"JUMAT", "Petugas Shalat Jum'at & Idul Fitri/Adha"},
            {"TARAWIH", "Petugas Shalat Tarawih"},
            {"BUKAPUASA", "Pemberi buka puasa"},
            {"KEGIATAN", "Informasi kegiatan"},
            {"INFO", "Pengumuman & informasi penting"}};
        for (final String[] k : kat) {
            CheckBox ck = new CheckBox(this);
            ck.setText(k[1]);
            ck.setChecked(Prefs.notifKat(this, k[0]));
            ck.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton v, boolean c) {
                    Prefs.setNotifKat(MainActivity.this, k[0], c);
                    Penjadwal.jadwalkanNotif(MainActivity.this);
                }
            });
            kol.addView(ck);
        }
        kol.addView(tombolDialog("Uji notifikasi", new Runnable() { @Override public void run() {
            Notif.tampilkan(MainActivity.this, "uji-" + System.currentTimeMillis(), "Uji notifikasi",
                "Notifikasi melayang berfungsi. Petugas, kegiatan, dan informasi masjid akan tampil seperti ini."); } }));

        kol.addView(tombolDialog("Muat ulang halaman", new Runnable() { @Override public void run() { web.reload(); } }));
        kol.addView(tombolDialog("Segarkan jadwal & audio", new Runnable() { @Override public void run() { segarkanLatar(true); } }));
        kol.addView(tombolDialog("Uji adzan sekarang", new Runnable() { @Override public void run() { ujiAdzan(); } }));
        kol.addView(tombolDialog("Uji shalawat tahrim", new Runnable() { @Override public void run() { ujiShalawat(); } }));
        kol.addView(tombolDialog("Hentikan adzan", new Runnable() { @Override public void run() {
            startService(new Intent(MainActivity.this, AdzanService.class).setAction(AdzanService.ACTION_STOP)); } }));
        kol.addView(tombolDialog("Izinkan berjalan di latar belakang", new Runnable() { @Override public void run() { izinBaterai(); } }));
        kol.addView(tombolDialog("Ganti alamat aplikasi", new Runnable() { @Override public void run() { dialogAlamat(false); } }));

        ScrollView sv = new ScrollView(this);
        sv.addView(kol);
        new AlertDialog.Builder(this).setTitle("Pengaturan adzan").setView(sv).setPositiveButton("Tutup", null).show();
    }

    private Button tombolDialog(String teks, final Runnable aksi) {
        Button b = new Button(this);
        b.setText(teks);
        b.setAllCaps(false);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { aksi.run(); } });
        return b;
    }

    private void ujiAdzan() {
        Intent s = new Intent(this, AdzanService.class).putExtra("idx", 1).putExtra("uji", true);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(s); else startService(s);
        } catch (Exception e) { Toast.makeText(this, "Gagal memulai: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private void ujiShalawat() {
        Intent s2 = new Intent(this, AdzanService.class).putExtra("idx", 1).putExtra("shalawat", true).putExtra("uji", true);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(s2); else startService(s2);
        } catch (Exception e) { Toast.makeText(this, "Gagal memulai: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private void izinBaterai() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
                Toast.makeText(this, "Sudah diizinkan.", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception ignored) {}
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override protected void onResume() { super.onResume(); if (web != null) web.onResume(); }
    @Override protected void onPause() { if (web != null) web.onPause(); super.onPause(); }
}
