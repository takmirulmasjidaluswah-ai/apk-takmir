package id.desa.mutiara.persatuanduka;


import android.content.Context;
import android.webkit.JavascriptInterface;

/** Fungsi yang bisa dipanggil aplikasi web dari dalam HP lewat window.AndroidApp. */
class Jembatan {
    private final MainActivity a;

    Jembatan(MainActivity a) {
        this.a = a;
    }

    @JavascriptInterface
    public String versi() {
        return BuildConfig.VERSION_NAME;
    }

    @JavascriptInterface
    public String repo() {
        return BuildConfig.REPO;
    }

    @JavascriptInterface
    public boolean notifAktif() {
        return a.getSharedPreferences("pd", Context.MODE_PRIVATE).getBoolean("notif", true) && a.izinNotif();
    }

    @JavascriptInterface
    public void setNotifAktif(boolean aktif) {
        a.setNotif(aktif);
    }

    @JavascriptInterface
    public void cetakHtml(String html, double lebarMm, double tinggiMm, double marginMm) {
        a.cetak(html, lebarMm, tinggiMm, marginMm);
    }

    @JavascriptInterface
    public void perbarui(String alamat) {
        a.perbarui(alamat);
    }

    @JavascriptInterface
    public void muatUlang() {
        a.muatUlang();
    }

    @JavascriptInterface
    public void siap() {
        a.siap();
    }

    @JavascriptInterface
    public void simpanLaunch(String tema, String nama, String logo) {
        a.simpanLaunch(tema, nama, logo);
    }
}
