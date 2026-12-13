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
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;

/** Membuka aplikasi web takmir di WebView + pengaturan adzan di perangkat. */
public class MainActivity extends Activity {
    private WebView web;
    private TextView bannerUpdate;
    private LinearLayout navBar;
    private TextView navHandle, navKembaliV, navBerandaV, navMenuV;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Tanpa bar judul: tampilan web memenuhi layar dan menyatu dengan aplikasi.
        getWindow().setStatusBarColor(0xFF0F5D6A);
        web = new WebView(this);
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

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);   // aplikasi Apps Script di dalam Google Sites
        s.setUserAgentString(s.getUserAgentString() + " AdzanTakmirApp/1.7");   // dikenali web untuk menyembunyikan lonceng
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void pengaturan() {
                ui.post(new Runnable() { @Override public void run() { dialogAdzan(); } });
            }
            @JavascriptInterface public boolean adaUpdate() { return Update.adaUpdate(MainActivity.this); }
            @JavascriptInterface public String versi() { return Update.namaTerpasang(MainActivity.this); }
            @JavascriptInterface public String versiTerbaru() { return Prefs.namaTerbaru(MainActivity.this); }
            @JavascriptInterface public void perbarui() { Update.buka(MainActivity.this); }
            @JavascriptInterface public void warna(final String hex) {
                ui.post(new Runnable() { @Override public void run() { warnaBilah(hex); } });
            }
        }, "AdzanApp");
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String u) {
                super.onPageFinished(v, u);
                String h = Uri.parse(u == null ? "" : u).getHost();
                if (h != null && h.endsWith("google.com")) v.evaluateJavascript(SKRIP_SPANDUK, null);   // web app /exec langsung
            }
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
        navTombol("\u2699", "Adzan", new Runnable() { @Override public void run() { dialogAdzan(); } });
        navTombol("\u25BE", "Sembunyi", new Runnable() { @Override public void run() { Prefs.setNavTampil(MainActivity.this, false); terapkanNav(); } });
    }

    private void terapkanNav() {
        boolean t = Prefs.navTampil(this);
        navBar.setVisibility(t ? View.VISIBLE : View.GONE);
        navHandle.setVisibility(t ? View.GONE : View.VISIBLE);
        navKembaliV.setVisibility(Prefs.navTombol(this, "kembali") ? View.VISIBLE : View.GONE);
        navBerandaV.setVisibility(Prefs.navTombol(this, "beranda") ? View.VISIBLE : View.GONE);
        navMenuV.setVisibility(Prefs.navTombol(this, "menu") ? View.VISIBLE : View.GONE);
    }

    private CheckBox cekNav(String teks, boolean nilai, CompoundButton.OnCheckedChangeListener l) {
        CheckBox cb = new CheckBox(this);
        cb.setText(teks);
        cb.setChecked(nilai);
        cb.setOnCheckedChangeListener(l);
        return cb;
    }

    // ---- Pilihan audio adzan (per perangkat) ----
    private String namaPilihan(String id, boolean subuh) {
        if ("SAMA".equals(id) && subuh) return "Sama dengan adzan biasa";
        if (id != null && !id.isEmpty()) {
            try {
                org.json.JSONArray a = new org.json.JSONArray(Prefs.daftarAudio(this));
                for (int i = 0; i < a.length(); i++) if (id.equals(a.getJSONObject(i).optString("id"))) return a.getJSONObject(i).optString("nama").replaceAll("\\.(mp3|m4a|wav|ogg)$", "");
            } catch (Exception ignored) {}
        }
        return "Otomatis";
    }

    private void dialogPilihAudio(final boolean subuh) {
        final org.json.JSONArray a;
        try { a = new org.json.JSONArray(Prefs.daftarAudio(this)); } catch (Exception e) { return; }
        if (a.length() == 0) { Toast.makeText(this, "Belum ada audio dari server. Tekan \"Segarkan jadwal & audio\" lebih dulu.", Toast.LENGTH_LONG).show(); return; }
        final java.util.ArrayList<String> nama = new java.util.ArrayList<String>();
        final java.util.ArrayList<String> kode = new java.util.ArrayList<String>();
        nama.add("Otomatis (dari server)"); kode.add("");
        if (subuh) { nama.add("Sama dengan adzan biasa"); kode.add("SAMA"); }
        for (int i = 0; i < a.length(); i++) {
            org.json.JSONObject f = a.optJSONObject(i);
            if (f == null) continue;
            nama.add(f.optString("nama").replaceAll("\\.(mp3|m4a|wav|ogg)$", "")); kode.add(f.optString("id"));
        }
        String sekarang = subuh ? Prefs.pilihSubuh(this) : Prefs.pilihAdzan(this);
        int cur = Math.max(0, kode.indexOf(sekarang));
        new AlertDialog.Builder(this).setTitle(subuh ? "Audio adzan Subuh" : "Audio adzan")
            .setSingleChoiceItems(nama.toArray(new String[0]), cur, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    if (subuh) Prefs.setPilihSubuh(MainActivity.this, kode.get(which)); else Prefs.setPilihAdzan(MainActivity.this, kode.get(which));
                    d.dismiss();
                    Toast.makeText(MainActivity.this, "Memakai: " + nama.get(which) + ". Mengunduh audio...", Toast.LENGTH_LONG).show();
                    segarkanLatar(true);
                }
            }).setNegativeButton("Batal", null).show();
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

    /** Tampilkan spanduk bila ada versi baru; periksa GitHub paling sering tiap 6 jam (atau paksa dari dialog). */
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
        if (!paksa && System.currentTimeMillis() - Prefs.cekUpdateWaktu(this) < 6L * 3600 * 1000) { perbaruiSpanduk(); return; }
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

    /** Ringkasan pengaturan yang berasal dari server (hanya baca). */
    private String ringkasanPengaturan() {
        if (!Prefs.adaPengaturan(this)) return "Pengaturan dari server belum diambil. Tekan \"Segarkan jadwal & audio\".";
        StringBuilder sb = new StringBuilder("Pengaturan dari server\n(diubah pengurus di menu Pengaturan Aplikasi)\n\nAdzan: ");
        boolean ada = false;
        for (int i = 0; i < Penjadwal.LABEL.length; i++) {
            if (Prefs.aktif(this, i)) { sb.append(ada ? ", " : "").append(Penjadwal.LABEL[i]); ada = true; }
        }
        if (!ada) sb.append("semua dimatikan");
        sb.append("\nVolume: ").append(Prefs.volume(this)).append("%");
        sb.append("\nShalawat tahrim: ").append(Prefs.shalawatAktif(this) ? Prefs.shalawatMenit(this) + " menit sebelum adzan" : "dimatikan");
        String[][] kat = {{"JUMAT", "Jum'at/Id"}, {"TARAWIH", "Tarawih"}, {"BUKAPUASA", "Buka puasa"}, {"KEGIATAN", "Kegiatan"}, {"INFO", "Pengumuman"}};
        sb.append("\nNotifikasi: ");
        ada = false;
        for (String[] k : kat) {
            if (Prefs.notifKat(this, k[0])) { sb.append(ada ? ", " : "").append(k[1]); ada = true; }
        }
        if (!ada) sb.append("semua dimatikan");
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

        TextView srv = new TextView(this);
        srv.setText("\n" + ringkasanPengaturan() + "\n");
        kol.addView(srv);

        TextView ta = new TextView(this);
        ta.setText("\nAudio adzan (khusus perangkat ini):");
        kol.addView(ta);
        kol.addView(tombolDialog("Adzan: " + namaPilihan(Prefs.pilihAdzan(this), false), new Runnable() { @Override public void run() { dialogPilihAudio(false); } }));
        kol.addView(tombolDialog("Adzan Subuh: " + namaPilihan(Prefs.pilihSubuh(this), true), new Runnable() { @Override public void run() { dialogPilihAudio(true); } }));

        TextView tnv = new TextView(this);
        tnv.setText("\nTombol navigasi (khusus perangkat ini):");
        kol.addView(tnv);
        kol.addView(cekNav("Tampilkan bilah tombol navigasi", Prefs.navTampil(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean c) { Prefs.setNavTampil(MainActivity.this, c); terapkanNav(); } }));
        final String[][] tb = {{"kembali", "Tombol Kembali"}, {"beranda", "Tombol Beranda"}, {"menu", "Tombol Menu"}};
        for (final String[] k : tb) {
            kol.addView(cekNav(k[1], Prefs.navTombol(this, k[0]), new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton v, boolean c) { Prefs.setNavTombol(MainActivity.this, k[0], c); terapkanNav(); } }));
        }
        kol.addView(tombolDialog("Uji notifikasi", new Runnable() { @Override public void run() {
            Notif.tampilkan(MainActivity.this, "uji-" + System.currentTimeMillis(), "Uji notifikasi",
                "Notifikasi melayang berfungsi. Petugas, kegiatan, dan informasi masjid akan tampil seperti ini."); } }));

        TextView ver = new TextView(this);
        ver.setText("\nVersi aplikasi: " + Update.namaTerpasang(this) + (Update.adaUpdate(this) ? "  (tersedia " + Prefs.namaTerbaru(this) + ")" : ""));
        kol.addView(ver);
        kol.addView(tombolDialog("Periksa pembaruan aplikasi", new Runnable() { @Override public void run() { periksaUpdate(true); } }));
        if (Update.adaUpdate(this)) kol.addView(tombolDialog("Unduh & perbarui sekarang", new Runnable() { @Override public void run() { Update.buka(MainActivity.this); } }));
        kol.addView(tombolDialog("Muat ulang halaman", new Runnable() { @Override public void run() { web.reload(); } }));
        kol.addView(tombolDialog("Segarkan jadwal & audio", new Runnable() { @Override public void run() { segarkanLatar(true); } }));
        kol.addView(tombolDialog("Uji adzan (Dzuhur)", new Runnable() { @Override public void run() { ujiAdzan(1); } }));
        kol.addView(tombolDialog("Uji adzan Subuh", new Runnable() { @Override public void run() { ujiAdzan(0); } }));
        kol.addView(tombolDialog("Uji shalawat tahrim", new Runnable() { @Override public void run() { ujiShalawat(); } }));
        kol.addView(tombolDialog("Hentikan adzan", new Runnable() { @Override public void run() {
            startService(new Intent(MainActivity.this, AdzanService.class).setAction(AdzanService.ACTION_STOP)); } }));
        kol.addView(tombolDialog("Izinkan berjalan di latar belakang", new Runnable() { @Override public void run() { izinBaterai(); } }));
        kol.addView(tombolDialog("Ganti alamat aplikasi", new Runnable() { @Override public void run() { dialogAlamat(false); } }));

        ScrollView sv = new ScrollView(this);
        sv.addView(kol);
        new AlertDialog.Builder(this).setTitle("Adzan & notifikasi").setView(sv).setPositiveButton("Tutup", null).show();
    }

    private Button tombolDialog(String teks, final Runnable aksi) {
        Button b = new Button(this);
        b.setText(teks);
        b.setAllCaps(false);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { aksi.run(); } });
        return b;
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
