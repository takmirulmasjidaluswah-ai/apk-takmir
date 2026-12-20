package id.desa.mutiara.persatuanduka;


import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;

/** Cangkang aplikasi: menampilkan aplikasi web (/exec) layar penuh tanpa spanduk, lengkap dengan notifikasi, cetak, dan pembaruan. */
public class MainActivity extends Activity {
    private static final int REQ_BERKAS = 11;
    private static final int REQ_NOTIF = 12;

    private FrameLayout root;
    private WebView web;
    private WebView lch;
    private long lchT0;
    private boolean lchSelesai;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final String DAUN = "<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.6\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><path d=\"M11 20A7 7 0 0 1 9.8 6.1C15.5 5 17 4.48 19 2c1 2 2 4.18 2 8 0 5.5-4.78 10-10 10Z\"/><path d=\"M2 21c0-3 1.85-5.36 5.08-6C9.5 14.52 12 13 13 12\"/></svg>";
    private ProgressBar bar;
    private ValueCallback<Uri[]> pilihCb;
    private Uri fotoUri;
    private File fotoFile;
    private long backAt;
    private WebView cetakWeb;
    private long unduhId = -1;
    private BroadcastReceiver unduhRcv;
    private boolean pasangTertunda;

    private static final String JS_SPANDUK =
            "(function(){"
            + "function fix(){"
            + "var fr=document.querySelectorAll('iframe'),best=null,area=0,i;"
            + "for(i=0;i<fr.length;i++){var r=fr[i].getBoundingClientRect(),a=r.width*r.height;if(a>area){area=a;best=fr[i];}}"
            + "if(!best)return false;"
            + "var n=best;"
            + "while(n&&n!==document.body){var p=n.parentNode;if(!p)break;"
            + "for(var c=p.firstElementChild;c;c=c.nextElementSibling){"
            + "if(c!==n&&c.tagName!=='SCRIPT'&&c.tagName!=='STYLE'&&c.tagName!=='LINK'){c.style.setProperty('display','none','important');}}"
            + "n=p;}"
            + "var s=best.style;"
            + "s.setProperty('position','fixed','important');s.setProperty('top','0','important');s.setProperty('left','0','important');"
            + "s.setProperty('width','100vw','important');s.setProperty('height','100vh','important');"
            + "s.setProperty('max-width','none','important');s.setProperty('max-height','none','important');"
            + "s.setProperty('border','0','important');s.setProperty('z-index','2147483647','important');"
            + "document.body.style.setProperty('margin','0','important');"
            + "document.documentElement.style.setProperty('overflow','hidden','important');"
            + "return true;}"
            + "var t=0,iv=setInterval(function(){fix();if(++t>40)clearInterval(iv);},250);"
            + "try{new MutationObserver(fix).observe(document.documentElement,{childList:true,subtree:true});}catch(e){}"
            + "})();";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#1F4E54"));
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        root.addView(bar, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, (int) (3 * getResources().getDisplayMetrics().density), Gravity.TOP));
        setContentView(root);
        tampilLauncher();
        siapkanWeb();
        web.loadUrl(BuildConfig.APP_URL);

        PollService.jadwalkan(this);
        SharedPreferences sp = getSharedPreferences("pd", MODE_PRIVATE);
        if (!sp.getBoolean("tanyaIzin", false)) {
            sp.edit().putBoolean("tanyaIzin", true).apply();
            mintaIzin();
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    PollService.periksa(getApplicationContext());
                } catch (Throwable ignore) {
                    // pemeriksaan berkala akan mencoba lagi
                }
            }
        }).start();
    }

    private void siapkanWeb() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setBuiltInZoomControls(false);
        s.setSupportZoom(false);
        s.setTextZoom(100);
        s.setUserAgentString(s.getUserAgentString() + " PersatuanDukaApp/" + BuildConfig.VERSION_NAME);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.addJavascriptInterface(new Jembatan(this), "AndroidApp");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !r.isForMainFrame() ? false : tangani(r.getUrl());
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                if (url != null && url.startsWith("https://script.google.com/")) {
                    v.evaluateJavascript(JS_SPANDUK, null);
                }
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) tampilOffline();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                bar.setProgress(p);
                bar.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                return pilihBerkas(cb);
            }

            @Override
            public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, Message msg) {
                WebView t = new WebView(MainActivity.this);
                t.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView x, WebResourceRequest r) {
                        String u = String.valueOf(r.getUrl());
                        if (u.startsWith("about:")) return false;
                        bukaLuar(r.getUrl());
                        x.destroy();
                        return true;
                    }
                });
                WebView.WebViewTransport tr = (WebView.WebViewTransport) msg.obj;
                tr.setWebView(t);
                msg.sendToTarget();
                return true;
            }
        });
    }

    /** true = ditangani di luar WebView (dibuka aplikasi lain), false = dimuat di dalam aplikasi. */
    private boolean tangani(Uri u) {
        String skema = u.getScheme();
        String host = u.getHost();
        if ("about".equals(skema) || "data".equals(skema)) return false;
        if ("https".equals(skema) && host != null
                && (host.equals("google.com") || host.endsWith(".google.com") || host.endsWith(".googleusercontent.com"))) {
            return false;
        }
        bukaLuar(u);
        return true;
    }

    void bukaLuar(Uri u) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (Exception e) {
            Toast.makeText(this, "Tidak ada aplikasi untuk membuka tautan ini", Toast.LENGTH_SHORT).show();
        }
    }

    private void tampilOffline() {
        String h = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head>"
                + "<body style='font-family:sans-serif;text-align:center;padding:48px 20px;color:#14262a;background:#eef2f1'>"
                + "<h2>Tidak dapat terhubung</h2><p>Periksa sambungan internet Anda, lalu coba lagi.</p>"
                + "<button onclick='AndroidApp.muatUlang()' style='padding:12px 26px;font-size:16px;border:0;border-radius:10px;background:#1F4E54;color:#fff'>Coba lagi</button>"
                + "</body></html>";
        web.loadDataWithBaseURL("about:blank", h, "text/html", "utf-8", null);
        lchT0 = 0L;
        tutupLauncher();
    }

    void muatUlang() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                web.loadUrl(BuildConfig.APP_URL);
            }
        });
    }

    // ---------- launcher animasi (tampilan sama dengan versi web) ----------
    private byte[] bacaAsset(String nama) {
        try {
            InputStream in = getAssets().open(nama);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return out.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private String htmlLauncher() throws Exception {
        SharedPreferences sp = getSharedPreferences("pd", MODE_PRIVATE);
        String tema = sp.getString("lch_tema", "");
        String nama = sp.getString("lch_nama", getString(R.string.app_name));
        String logo = sp.getString("lch_logo", "");
        byte[] tpl = bacaAsset("launcher.html");
        if (tpl == null) return "";
        if (!logo.startsWith("data:image/")) {
            byte[] png = bacaAsset("logo.png");
            logo = png == null ? "" : "data:image/png;base64," + Base64.encodeToString(png, Base64.NO_WRAP);
        }
        String gambar = logo.length() > 0 ? "<img alt=\"\" src=\"" + logo + "\">" : DAUN;
        String h = new String(tpl, "UTF-8");
        return h.replace("__TEMA__", tema.matches("[a-z]{3,10}") ? tema : "")
                .replace("__NAMA__", esc(nama))
                .replace("<!--LCHLOGO-->", gambar);
    }

    private void tampilLauncher() {
        try {
            String h = htmlLauncher();
            if (h.length() == 0) return;
            lch = new WebView(this);
            lch.setBackgroundColor(Color.parseColor("#0C2A2E"));
            lch.setClickable(true);
            lch.setVerticalScrollBarEnabled(false);
            lch.setHorizontalScrollBarEnabled(false);
            lch.getSettings().setJavaScriptEnabled(false);
            lch.getSettings().setAllowFileAccess(false);
            root.addView(lch, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            lchT0 = System.currentTimeMillis();
            lch.loadDataWithBaseURL("https://localhost/", h, "text/html", "utf-8", null);
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    tutupLauncher();     // batas aman: launcher tidak boleh menutupi aplikasi selamanya
                }
            }, 25000L);
        } catch (Throwable t) {
            lch = null;
        }
    }

    /** Dipanggil aplikasi web saat data siap. Launcher tampil minimal 1,8 detik lalu memudar sambil membesar. */
    void siap() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                long tunggu = Math.max(0L, 1800L - (System.currentTimeMillis() - lchT0));
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        tutupLauncher();
                    }
                }, tunggu);
            }
        });
    }

    private void tutupLauncher() {
        if (lch == null || lchSelesai) return;
        lchSelesai = true;
        final WebView v = lch;
        v.animate().alpha(0f).scaleX(1.18f).scaleY(1.18f).setDuration(700L).withEndAction(new Runnable() {
            @Override
            public void run() {
                root.removeView(v);
                v.destroy();
                lch = null;
            }
        }).start();
    }

    /** Menyimpan tema, nama, dan logo agar peluncuran berikutnya langsung memakai tampilan terbaru. */
    void simpanLaunch(String tema, String nama, String logo) {
        SharedPreferences.Editor ed = getSharedPreferences("pd", MODE_PRIVATE).edit();
        if (tema != null && tema.matches("[a-z]{0,10}")) ed.putString("lch_tema", tema);
        if (nama != null && nama.length() > 0 && nama.length() <= 60) ed.putString("lch_nama", nama);
        if (logo != null && logo.startsWith("data:image/") && logo.length() < 200000
                && logo.indexOf('"') < 0 && logo.indexOf('<') < 0 && logo.indexOf('\'') < 0) {
            ed.putString("lch_logo", logo);
        }
        ed.apply();
    }

    // ---------- pilih foto / kamera ----------
    private boolean pilihBerkas(ValueCallback<Uri[]> cb) {
        if (pilihCb != null) pilihCb.onReceiveValue(null);
        pilihCb = cb;
        Intent galeri = new Intent(Intent.ACTION_GET_CONTENT);
        galeri.addCategory(Intent.CATEGORY_OPENABLE);
        galeri.setType("image/*");
        Intent kamera = null;
        try {
            File dir = new File(getCacheDir(), "foto");
            dir.mkdirs();
            fotoFile = new File(dir, "foto_" + System.currentTimeMillis() + ".jpg");
            fotoUri = Uri.parse("content://" + BuildConfig.APPLICATION_ID + ".berkas/foto/" + fotoFile.getName());
            kamera = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            kamera.putExtra(MediaStore.EXTRA_OUTPUT, fotoUri);
            kamera.setClipData(ClipData.newRawUri("foto", fotoUri));
            kamera.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception e) {
            kamera = null;
            fotoFile = null;
        }
        Intent pilih = Intent.createChooser(galeri, "Pilih atau ambil foto");
        if (kamera != null) pilih.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{kamera});
        try {
            startActivityForResult(pilih, REQ_BERKAS);
        } catch (Exception e) {
            pilihCb = null;
            cb.onReceiveValue(null);
            return false;
        }
        return true;
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_BERKAS) return;
        Uri[] hasil = null;
        if (res == RESULT_OK) {
            if (data != null && data.getData() != null) {
                hasil = new Uri[]{data.getData()};
            } else if (fotoFile != null && fotoFile.length() > 0) {
                hasil = new Uri[]{fotoUri};
            }
        }
        if (pilihCb != null) {
            pilihCb.onReceiveValue(hasil);
            pilihCb = null;
        }
    }

    // ---------- notifikasi ----------
    boolean izinNotif() {
        return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void mintaIzin() {
        if (Build.VERSION.SDK_INT >= 33 && !izinNotif()) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
    }

    void setNotif(final boolean aktif) {
        getSharedPreferences("pd", MODE_PRIVATE).edit().putBoolean("notif", aktif).apply();
        if (aktif) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    mintaIzin();
                }
            });
        }
    }

    // ---------- cetak lewat layanan cetak Android (bisa simpan sebagai PDF) ----------
    void cetak(final String html, final double lebar, final double tinggi, final double margin) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                cetakWeb = new WebView(MainActivity.this);
                cetakWeb.setWebViewClient(new WebViewClient() {
                    @Override
                    public void onPageFinished(WebView v, String url) {
                        siapCetak(v, lebar, tinggi, margin);
                    }
                });
                cetakWeb.loadDataWithBaseURL("https://localhost/", html, "text/html", "utf-8", null);
            }
        });
    }

    private void siapCetak(WebView v, double lebar, double tinggi, double margin) {
        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (pm == null) return;
        PrintDocumentAdapter adapter = v.createPrintDocumentAdapter("Dokumen Persatuan Duka");
        int wm = (int) Math.round(lebar / 25.4 * 1000);
        int hm = (int) Math.round(tinggi / 25.4 * 1000);
        int mm = (int) Math.round(margin / 25.4 * 1000);
        PrintAttributes.MediaSize ukuran = new PrintAttributes.MediaSize("khusus", "Ukuran dokumen", Math.min(wm, hm), Math.max(wm, hm));
        if (wm > hm) ukuran = ukuran.asLandscape();
        PrintAttributes at = new PrintAttributes.Builder()
                .setMediaSize(ukuran)
                .setMinMargins(new PrintAttributes.Margins(mm, mm, mm, mm))
                .build();
        pm.print("Dokumen Persatuan Duka", adapter, at);
    }

    // ---------- pembaruan aplikasi: unduh APK terbaru dari GitHub lalu pasang menimpa yang lama ----------
    void perbarui(final String alamat) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (alamat == null || !alamat.matches("^https://github\\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/releases/(latest/)?download/[^?#\\s]+\\.apk$")) {
                    Toast.makeText(MainActivity.this, "Alamat pembaruan tidak valid", Toast.LENGTH_LONG).show();
                    return;
                }
                try {
                    File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    File lama = new File(dir, "update.apk");
                    if (lama.exists()) lama.delete();
                    DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    DownloadManager.Request r = new DownloadManager.Request(Uri.parse(alamat));
                    r.setTitle("Pembaruan " + getString(R.string.app_name));
                    r.setDescription("Mengunduh versi terbaru");
                    r.setMimeType("application/vnd.android.package-archive");
                    r.setDestinationInExternalFilesDir(MainActivity.this, Environment.DIRECTORY_DOWNLOADS, "update.apk");
                    r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    unduhId = dm.enqueue(r);
                    if (unduhRcv == null) {
                        unduhRcv = new BroadcastReceiver() {
                            @Override
                            public void onReceive(Context c, Intent i) {
                                long id = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
                                if (id == unduhId) selesaiUnduh();
                            }
                        };
                        IntentFilter f = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
                        if (Build.VERSION.SDK_INT >= 33) {
                            registerReceiver(unduhRcv, f, Context.RECEIVER_EXPORTED);
                        } else {
                            registerReceiver(unduhRcv, f);
                        }
                    }
                    Toast.makeText(MainActivity.this, "Mengunduh pembaruan…", Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    bukaLuar(Uri.parse(alamat));
                }
            }
        });
    }

    private void selesaiUnduh() {
        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        Cursor cur = dm.query(new DownloadManager.Query().setFilterById(unduhId));
        boolean ok = false;
        if (cur != null) {
            if (cur.moveToFirst()) {
                ok = cur.getInt(cur.getColumnIndex(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL;
            }
            cur.close();
        }
        if (ok) {
            pasang();
        } else {
            Toast.makeText(this, "Unduhan pembaruan gagal. Coba lagi.", Toast.LENGTH_LONG).show();
        }
    }

    private void pasang() {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            pasangTertunda = true;
            Toast.makeText(this, "Izinkan aplikasi ini memasang pembaruan, lalu kembali ke aplikasi.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            return;
        }
        pasangTertunda = false;
        Uri uri = Uri.parse("content://" + BuildConfig.APPLICATION_ID + ".berkas/apk/update.apk");
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Tidak dapat membuka pemasang aplikasi", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        if (pasangTertunda && (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls())) pasang();
    }

    @Override
    protected void onPause() {
        CookieManager.getInstance().flush();
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (unduhRcv != null) {
            try {
                unregisterReceiver(unduhRcv);
            } catch (Exception ignore) {
                // sudah dilepas
            }
            unduhRcv = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
            return;
        }
        long kini = System.currentTimeMillis();
        if (kini - backAt < 2000) {
            super.onBackPressed();
        } else {
            backAt = kini;
            Toast.makeText(this, "Tekan sekali lagi untuk keluar", Toast.LENGTH_SHORT).show();
        }
    }
}
