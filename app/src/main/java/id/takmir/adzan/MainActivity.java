package id.takmir.adzan;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;


/** Membuka aplikasi web takmir di WebView + pengaturan adzan di perangkat. */
public class MainActivity extends Activity {
    private WebView web;
    private TextView bannerUpdate;
    private FrameLayout splash;
    private LinearLayout navBar;
    private TextView navHandle, navKembaliV, navBerandaV, navMenuV, navLoginV;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Tanpa bar judul: tampilan web memenuhi layar dan menyatu dengan aplikasi.
        getWindow().setStatusBarColor(0xFF0F5D6A);
        web = new WebView(this);
        web.setBackgroundColor(0xFF0A3328);   // selaras dengan layar pembuka, tanpa kilat putih
        LinearLayout akar = new LinearLayout(this);
        akar.setOrientation(LinearLayout.VERTICAL);
        akar.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        // Spanduk pembaruan di bagian bawah: muncul bila ada versi aplikasi yang lebih baru di GitHub.
        bannerUpdate = new TextView(this);
        bannerUpdate.setBackgroundColor(0xFFF5B800);
        bannerUpdate.setTextColor(0xFF1B1B1B);
        bannerUpdate.setTextSize(13);
        bannerUpdate.setGravity(Gravity.CENTER);
        bannerUpdate.setPadding(dp(12), dp(10), dp(12), dp(10));
        bannerUpdate.setVisibility(View.GONE);
        bannerUpdate.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Update.buka(MainActivity.this); } });
        akar.addView(bannerUpdate, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bangunNav();
        akar.addView(navBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout dasar = new FrameLayout(this);
        dasar.addView(akar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Tab kecil untuk memunculkan kembali bilah navigasi yang disembunyikan
        navHandle = new TextView(this);
        navHandle.setText("\u25B4");
        navHandle.setTextColor(0xFFFFFFFF);
        navHandle.setTextSize(16);
        navHandle.setGravity(Gravity.CENTER);
        navHandle.setBackgroundColor(0xCC0F5D6A);
        navHandle.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Prefs.setNavTampil(MainActivity.this, true); terapkanNav(); } });
        dasar.addView(navHandle, new FrameLayout.LayoutParams(dp(44), dp(24), Gravity.BOTTOM | Gravity.START));
        setContentView(dasar);
        terapkanNav();
        pasangSplash(dasar);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);   // aplikasi Apps Script di dalam Google Sites
        s.setUserAgentString(s.getUserAgentString() + " AdzanTakmirApp/1.8");   // dikenali web untuk menyembunyikan lonceng
        web.addJavascriptInterface(new Object() {
            // Lokasi perangkat untuk penyesuaian waktu shalat (hasil dibaca halaman lewat lokasiHasil(), satu kali baca)
            @JavascriptInterface public void lokasiMinta() { ui.post(new Runnable() { @Override public void run() { mintaLokasi(); } }); }
            @JavascriptInterface public String lokasiHasil() { String h = lokHasil; lokHasil = ""; return h; }
            @JavascriptInterface public void lokasiSet(boolean aktif, String lat, String lng) {
                Prefs.setLokasi(getApplicationContext(), aktif, lat == null ? "" : lat, lng == null ? "" : lng);
            }
            // Warna tema aplikasi untuk widget ayat di layar utama.
            @JavascriptInterface public void temaSet(final String a, final String b, final String g) {
                try { AyatWidget.simpanTema(getApplicationContext(), a, b, g); } catch (Exception e) {}
            }
            @JavascriptInterface public void splashSelesai() { ui.post(new Runnable() { @Override public void run() { tutupSplash(); } }); }
            @JavascriptInterface public void pengaturan() {
                ui.post(new Runnable() { @Override public void run() { bukaPengaturan(); } });
            }
            @JavascriptInterface public void terapkan(final String json) {
                // Pengaturan dari halaman "Notifikasi Adzan & Audio": disimpan di perangkat dan dipakai alarm.
                final Context ctx = getApplicationContext();
                new Thread(new Runnable() { @Override public void run() {
                    try {
                        JSONObject baru = new JSONObject(json);
                        JSONObject lama = Prefs.cfgObjek(ctx);
                        if (lama != null && lama.toString().equals(baru.toString())) return;
                        Prefs.setPengaturan(ctx, baru.toString());
                        Penjadwal.semua(ctx);
                    } catch (Exception ignored) {}
                } }).start();
            }
            @JavascriptInterface public String navGet() {
                try {
                    return new JSONObject().put("tampil", Prefs.navTampil(MainActivity.this)).put("kembali", Prefs.navTombol(MainActivity.this, "kembali"))
                        .put("beranda", Prefs.navTombol(MainActivity.this, "beranda")).put("menu", Prefs.navTombol(MainActivity.this, "menu")).put("login", Prefs.navTombol(MainActivity.this, "login")).toString();
                } catch (Exception e) { return "{}"; }
            }
            @JavascriptInterface public void navSet(final String kunci, final boolean nilai) {
                ui.post(new Runnable() { @Override public void run() {
                    if ("tampil".equals(kunci)) Prefs.setNavTampil(MainActivity.this, nilai);
                    else if ("kembali".equals(kunci) || "beranda".equals(kunci) || "menu".equals(kunci) || "login".equals(kunci)) Prefs.setNavTombol(MainActivity.this, kunci, nilai);
                    terapkanNav();
                } });
            }
            @JavascriptInterface public String status() {
                StringBuilder sb = new StringBuilder("Versi aplikasi: " + Update.namaTerpasang(MainActivity.this));
                if (Update.adaUpdate(MainActivity.this)) sb.append(" (tersedia ").append(Prefs.namaTerbaru(MainActivity.this)).append(")");
                try {
                    String j = Prefs.jadwal(MainActivity.this);
                    if (j.isEmpty()) sb.append("\nJadwal belum diambil.");
                    else {
                        JSONObject o = new JSONObject(j), jam = o.getJSONObject("jam");
                        sb.append("\nJadwal ").append(o.optString("tanggal")).append(": ");
                        for (int i = 0; i < Penjadwal.KUNCI.length; i++) sb.append(i > 0 ? ", " : "").append(Penjadwal.LABEL[i]).append(" ").append(jam.optString(Penjadwal.KUNCI[i], "-"));
                    }
                } catch (Exception ignored) {}
                return sb.toString();
            }
            // Bagikan berkas (PDF/gambar) dari halaman ke WhatsApp, Telegram, dll. lewat lembar Bagikan Android.
            @JavascriptInterface public boolean bagikanBerkas(final String nama, final String mime, final String base64) {
                try {
                    String aman = nama == null ? "berkas" : nama.replaceAll("[^A-Za-z0-9._-]", "_");
                    java.io.File dir = new java.io.File(getCacheDir(), "bagikan"); dir.mkdirs();
                    final java.io.File f = new java.io.File(dir, aman);
                    java.io.FileOutputStream o = new java.io.FileOutputStream(f);
                    o.write(android.util.Base64.decode(base64, android.util.Base64.DEFAULT)); o.close();
                    final String tipe = (mime == null || mime.length() == 0) ? "application/pdf" : mime;
                    ui.post(new Runnable() { @Override public void run() { try {
                        Uri u = Uri.parse("content://" + getPackageName() + ".berkas/" + f.getName());
                        Intent i = new Intent(Intent.ACTION_SEND); i.setType(tipe); i.putExtra(Intent.EXTRA_STREAM, u);
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(i, "Bagikan"));
                    } catch (Exception e) { Toast.makeText(MainActivity.this, "Gagal membagikan berkas", Toast.LENGTH_SHORT).show(); } } });
                    return true;
                } catch (Exception e) { return false; }
            }
            @JavascriptInterface public void aksi(final String nama) {
                ui.post(new Runnable() { @Override public void run() { jalankanAksi(nama); } });
            }
            // Login biometrik (lihat Biometrik.java). Hasil dibaca halaman lewat bioHasil() (satu kali baca).
            @JavascriptInterface public boolean bioTersedia() { return Biometrik.tersedia(MainActivity.this); }
            @JavascriptInterface public boolean bioAktif() { return Biometrik.aktif(MainActivity.this); }
            @JavascriptInterface public String bioUser() { return Biometrik.user(MainActivity.this); }
            @JavascriptInterface public void bioSimpan(final String u, final String p) {
                ui.post(new Runnable() { @Override public void run() { Biometrik.simpan(MainActivity.this, u, p); } });
            }
            @JavascriptInterface public void bioMasuk() {
                ui.post(new Runnable() { @Override public void run() { Biometrik.masuk(MainActivity.this); } });
            }
            @JavascriptInterface public void bioHapus() { Biometrik.hapus(MainActivity.this); }
            @JavascriptInterface public boolean bioAuto() { return Biometrik.ambilOtomatis(); }
            @JavascriptInterface public String bioHasil() { return Biometrik.ambilHasil(); }
            @JavascriptInterface public boolean adaUpdate() { return Update.adaUpdate(MainActivity.this); }
            @JavascriptInterface public String versi() { return Update.namaTerpasang(MainActivity.this); }
            @JavascriptInterface public String versiTerbaru() { return Prefs.namaTerbaru(MainActivity.this); }
            @JavascriptInterface public void perbarui() { Update.buka(MainActivity.this); }
            @JavascriptInterface public void warna(final String hex) {
                ui.post(new Runnable() { @Override public void run() { warnaBilah(hex); } });
            }
        }, "AdzanApp");
        web.setWebViewClient(new WebViewClient() {
            @Override public void onReceivedError(WebView v, WebResourceRequest r, android.webkit.WebResourceError e) {
                if (r != null && r.isForMainFrame()) tutupSplash();   // tampilkan halaman galat/offline, jangan tertutup layar pembuka
            }
            @Override public void onPageFinished(WebView v, String u) {
                super.onPageFinished(v, u);
                String h = Uri.parse(u == null ? "" : u).getHost();
                if (h != null && h.endsWith("google.com")) v.evaluateJavascript(SKRIP_SPANDUK, null);   // web app /exec langsung
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if ("adzantakmir".equals(r.getUrl().getScheme())) {   // tautan dari halaman web: adzantakmir://pengaturan
                    ui.post(new Runnable() { @Override public void run() { bukaPengaturan(); } });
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

        web.loadUrl(Prefs.url(this));
        segarkanLatar(false);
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
            ui.post(new Runnable() { @Override public void run() { bukaPengaturan(); } });
        }
    }

    /** Pengaturan adzan, audio, notifikasi, dan tampilan ada di satu halaman web. */
    private void bukaPengaturan() {
        web.loadUrl(Prefs.urlApi(this) + "?page=notifadzan");
    }

    private void jalankanAksi(String nama) {
        if ("segarkan".equals(nama)) segarkanLatar(true);
        else if ("ujiDzuhur".equals(nama)) ujiAdzan(1);
        else if ("ujiSubuh".equals(nama)) ujiAdzan(0);
        else if ("ujiShalawat".equals(nama)) ujiShalawat();
        else if ("ujiNotif".equals(nama)) Notif.tampilkan(this, "uji-" + System.currentTimeMillis(), "Uji notifikasi",
            "Notifikasi melayang berfungsi. Petugas, kegiatan, dan informasi masjid akan tampil seperti ini.");
        else if ("hentikan".equals(nama)) startService(new Intent(this, AdzanService.class).setAction(AdzanService.ACTION_STOP));
        else if ("baterai".equals(nama)) izinBaterai();
        else if ("periksaUpdate".equals(nama)) periksaUpdate(true);
        else if ("muatUlang".equals(nama)) web.reload();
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



    // ---- Bilah tombol navigasi (dapat ditampilkan/disembunyikan; pilihan tersimpan di perangkat ini) ----
    private TextView navTombol(String ikon, String label, final Runnable aksi) {
        TextView t = new TextView(this);
        t.setText(ikon + "\n" + label);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(11);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(6), 0, dp(6));
        t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { aksi.run(); } });
        navBar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    private void bangunNav() {
        navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(0xFF0F5D6A);
        navKembaliV = navTombol("\u25C0", "Kembali", new Runnable() { @Override public void run() {
            if (web.canGoBack()) web.goBack(); else web.loadUrl(Prefs.url(MainActivity.this)); } });
        navBerandaV = navTombol("\u2302", "Beranda", new Runnable() { @Override public void run() { web.loadUrl(Prefs.url(MainActivity.this)); } });
        navMenuV = navTombol("\u2630", "Menu", new Runnable() { @Override public void run() {
            String dasarUrl = Prefs.urlApi(MainActivity.this);
            web.loadUrl(dasarUrl.isEmpty() ? Prefs.url(MainActivity.this) : dasarUrl + "?page=login"); } });
        navLoginV = navTombol("\uD83D\uDD11", "Login", new Runnable() { @Override public void run() {
            Biometrik.mintaOtomatis();   // bila login biometrik aktif, halaman login langsung meminta sidik jari / wajah
            String dasarUrl = Prefs.urlApi(MainActivity.this);
            web.loadUrl(dasarUrl.isEmpty() ? Prefs.url(MainActivity.this) : dasarUrl + "?page=login"); } });
        navTombol("\u2699", "Adzan", new Runnable() { @Override public void run() { bukaPengaturan(); } });
        navTombol("\u25BE", "Sembunyi", new Runnable() { @Override public void run() { Prefs.setNavTampil(MainActivity.this, false); terapkanNav(); } });
    }

    private void terapkanNav() {
        boolean t = Prefs.navTampil(this);
        navBar.setVisibility(t ? View.VISIBLE : View.GONE);
        navHandle.setVisibility(View.GONE);   // tanpa tab pemulih agar tidak menutupi menu web; bilah dihidupkan lagi dari halaman Notifikasi Adzan & Audio
        navKembaliV.setVisibility(Prefs.navTombol(this, "kembali") ? View.VISIBLE : View.GONE);
        navBerandaV.setVisibility(Prefs.navTombol(this, "beranda") ? View.VISIBLE : View.GONE);
        navMenuV.setVisibility(Prefs.navTombol(this, "menu") ? View.VISIBLE : View.GONE);
        navLoginV.setVisibility(Prefs.navTombol(this, "login") ? View.VISIBLE : View.GONE);
    }




    // ---------- Lokasi perangkat ----------
    private volatile String lokHasil = "";

    private void mintaLokasi() {
        lokHasil = "";
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}, 2);
            return;
        }
        ambilLokasi();
    }

    @Override public void onRequestPermissionsResult(int kode, String[] izin, int[] hasil) {
        super.onRequestPermissionsResult(kode, izin, hasil);
        if (kode != 2) return;
        boolean ok = false;
        for (int i = 0; i < hasil.length; i++) if (hasil[i] == PackageManager.PERMISSION_GRANTED) ok = true;
        if (ok) ambilLokasi(); else lokHasil = "{\"ok\":false,\"galat\":\"ditolak\"}";
    }

    private void simpanHasilLokasi(Location l) {
        lokHasil = "{\"ok\":true,\"lat\":" + l.getLatitude() + ",\"lng\":" + l.getLongitude() + "}";
    }

    private void ambilLokasi() {
        try {
            final LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            Location terbaik = null;
            for (String p : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (terbaik == null || l.getTime() > terbaik.getTime())) terbaik = l;
            }
            if (terbaik != null && System.currentTimeMillis() - terbaik.getTime() < 6L * 3600 * 1000) { simpanHasilLokasi(terbaik); return; }
            String prov = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER
                : (lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ? LocationManager.GPS_PROVIDER : null);
            final Location cadangan = terbaik;
            if (prov == null) {
                if (cadangan != null) simpanHasilLokasi(cadangan); else lokHasil = "{\"ok\":false,\"galat\":\"gagal\"}";
                return;
            }
            final LocationListener ll = new LocationListener() {
                @Override public void onLocationChanged(Location l) { try { lm.removeUpdates(this); } catch (Exception ignore) { } if (l != null) simpanHasilLokasi(l); }
                public void onStatusChanged(String p, int s, Bundle e) { }
                @Override public void onProviderEnabled(String p) { }
                @Override public void onProviderDisabled(String p) { }
            };
            lm.requestSingleUpdate(prov, ll, Looper.getMainLooper());
            ui.postDelayed(new Runnable() { @Override public void run() {
                try { lm.removeUpdates(ll); } catch (Exception ignore) { }
                if (lokHasil.isEmpty()) { if (cadangan != null) simpanHasilLokasi(cadangan); else lokHasil = "{\"ok\":false,\"galat\":\"gagal\"}"; }
            } }, 20000);
        } catch (SecurityException e) {
            lokHasil = "{\"ok\":false,\"galat\":\"ditolak\"}";
        } catch (Exception e) {
            lokHasil = "{\"ok\":false,\"galat\":\"gagal\"}";
        }
    }

    /** Layar pembuka asli: langsung tampil saat aplikasi dibuka, menutupi jeda memuat halaman web (launcher web ikut tampil serupa). */
    private void pasangSplash(FrameLayout dasar) {
        // Warna mengikuti tema aplikasi (disimpan dari Dashboard), bawaan hijau tua Masjid Al-Uswah.
        android.content.SharedPreferences tp = getSharedPreferences("ayat_widget", MODE_PRIVATE);
        int wa = 0xFF0F4A3A, wb = 0xFF0A3328, wg = 0xFFE8BE54;
        try { wa = android.graphics.Color.parseColor(tp.getString("tema_a", "#0F4A3A")); } catch (Exception e) {}
        try { wb = android.graphics.Color.parseColor(tp.getString("tema_b", "#0A3328")); } catch (Exception e) {}
        try { wg = android.graphics.Color.parseColor(tp.getString("tema_g", "#E8BE54")); } catch (Exception e) {}
        splash = new FrameLayout(this);
        splash.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{wa, wb}));
        splash.setClickable(true);
        LinearLayout kol = new LinearLayout(this);
        kol.setOrientation(LinearLayout.VERTICAL);
        kol.setGravity(Gravity.CENTER);
        FrameLayout lingkar = new FrameLayout(this);
        GradientDrawable bulat = new GradientDrawable();
        bulat.setShape(GradientDrawable.OVAL);
        bulat.setColor(0xFFFFFFFF);
        bulat.setStroke(dp(3), wg);
        lingkar.setBackground(bulat);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher_foreground);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        lingkar.addView(logo, new FrameLayout.LayoutParams(dp(112), dp(112), Gravity.CENTER));
        kol.addView(lingkar, new LinearLayout.LayoutParams(dp(132), dp(132)));
        TextView nama = new TextView(this);
        nama.setText("Masjid Al-Uswah");
        nama.setTextColor(wg);
        nama.setTextSize(22);
        nama.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        nama.setGravity(Gravity.CENTER);
        nama.setPadding(0, dp(18), 0, 0);
        kol.addView(nama, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView t = new TextView(this);
        t.setText("Memuat aplikasi\u2026");
        t.setTextColor(0xE6FFFFFF);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(6), 0, dp(14));
        kol.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        android.widget.ProgressBar pb = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setIndeterminate(true);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(wg));
        kol.addView(pb, new LinearLayout.LayoutParams(dp(170), dp(4)));
        splash.addView(kol, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        dasar.addView(splash, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ui.postDelayed(new Runnable() { @Override public void run() { tutupSplash(); } }, 15000);   // pengaman
    }

    private void tutupSplash() {
        final FrameLayout sp = splash;
        if (sp == null) return;
        splash = null;
        sp.animate().alpha(0f).setDuration(300).withEndAction(new Runnable() {
            @Override public void run() { ViewGroup p = (ViewGroup) sp.getParent(); if (p != null) p.removeView(sp); }
        }).start();
    }

    /** Menyembunyikan spanduk peringatan bawaan Apps Script ("dibuat oleh pengguna Google Apps Script lain") di halaman /exec. */
    private static final String SKRIP_SPANDUK =
        "(function(){if(window.__sp)return;window.__sp=1;"
        + "var re=/(dibuat oleh pengguna|created by another|bukan oleh Google|not by Google)/i;"
        + "function cari(){var n=document.body?document.body.getElementsByTagName('*'):[];"
        + "for(var i=0;i<n.length;i++){var e=n[i],t=e.tagName;"
        + "if(t==='IFRAME'||t==='SCRIPT'||t==='STYLE'||e.getAttribute('data-sp'))continue;"
        + "if(e.children.length>4||e.querySelector('iframe'))continue;"
        + "var x=e.textContent||'';"
        + "if(x.length<400&&re.test(x)){var w=e;"
        + "while(w.parentElement&&w.parentElement!==document.body&&!w.parentElement.querySelector('iframe')&&(w.parentElement.textContent||'').length<500)w=w.parentElement;"
        + "w.setAttribute('data-sp','1');w.style.setProperty('display','none','important');}}}"
        + "cari();try{new MutationObserver(cari).observe(document.documentElement,{childList:true,subtree:true});}catch(e){}"
        + "setTimeout(cari,800);setTimeout(cari,2500);})();";

    /** Tampilkan spanduk bila ada versi baru; periksa GitHub paling sering tiap 10 menit (atau paksa dari dialog). */
    private void perbaruiSpanduk() {
        if (bannerUpdate == null) return;
        if (Update.adaUpdate(this)) {
            bannerUpdate.setText("Versi baru " + Prefs.namaTerbaru(this) + " tersedia (terpasang " + Update.namaTerpasang(this) + "). Ketuk untuk memperbarui.");
            bannerUpdate.setVisibility(View.VISIBLE);
        } else {
            bannerUpdate.setVisibility(View.GONE);
        }
    }

    private void periksaUpdate(final boolean paksa) {
        if (!Update.aktif(this)) { if (paksa) Toast.makeText(this, "Pemeriksaan pembaruan hanya untuk aplikasi yang dibangun lewat GitHub.", Toast.LENGTH_LONG).show(); return; }
        if (!paksa && System.currentTimeMillis() - Prefs.cekUpdateWaktu(this) < 10L * 60 * 1000) { perbaruiSpanduk(); return; }
        new Thread(new Runnable() { @Override public void run() {
            final String galat = Update.periksa(MainActivity.this);
            ui.post(new Runnable() { @Override public void run() {
                perbaruiSpanduk();
                if (paksa) Toast.makeText(MainActivity.this, galat != null ? "Gagal memeriksa: " + galat
                    : (Update.adaUpdate(MainActivity.this) ? "Versi baru tersedia: " + Prefs.namaTerbaru(MainActivity.this) : "Aplikasi sudah versi terbaru."), Toast.LENGTH_LONG).show();
            } });
        } }).start();
    }

    /** Warna bilah status mengikuti tema waktu di beranda. Kosong = kembali ke warna bawaan. */
    private void warnaBilah(String hex) {
        int w = 0xFF0F5D6A;
        try { if (hex != null && hex.matches("#[0-9A-Fa-f]{6}")) w = 0xFF000000 | Integer.parseInt(hex.substring(1), 16); } catch (Exception ignored) {}
        getWindow().setStatusBarColor(w);
    }




    private void ujiAdzan(int idx) {
        Intent s = new Intent(this, AdzanService.class).putExtra("idx", idx).putExtra("uji", true);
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

    @Override protected void onResume() { super.onResume(); if (web != null) web.onResume(); perbaruiSpanduk(); periksaUpdate(false); }
    @Override protected void onPause() { if (web != null) web.onPause(); super.onPause(); }
}
