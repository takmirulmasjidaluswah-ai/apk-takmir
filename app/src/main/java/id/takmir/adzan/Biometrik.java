package id.takmir.adzan;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Login biometrik (sidik jari / wajah). Username dan password disimpan terenkripsi AES-GCM dengan kunci
 * di Android Keystore yang HANYA bisa dipakai setelah autentikasi biometrik (per pemakaian) dan menjadi
 * tidak berlaku bila data biometrik di perangkat berubah. Tanpa pustaka tambahan: API bawaan Android 10+.
 * Hasil dibaca halaman lewat bioHasil() (satu kali baca), tidak dikirim ke bingkai lain.
 */
@android.annotation.TargetApi(29)
public final class Biometrik {
    private Biometrik() {}

    private static final String ALIAS = "takmir_login_bio_v1";
    private static final String PREF = "bio";
    private static volatile String hasil = "";
    private static volatile boolean sibuk = false;

    public static boolean tersedia(Context c) {
        try {
            if (Build.VERSION.SDK_INT < 29) return false;
            BiometricManager bm = c.getSystemService(BiometricManager.class);
            if (bm == null) return false;
            int r = Build.VERSION.SDK_INT >= 30
                    ? bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    : bm.canAuthenticate();
            return r == BiometricManager.BIOMETRIC_SUCCESS;
        } catch (Throwable t) { return false; }
    }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }
    public static boolean aktif(Context c) { return sp(c).contains("ct") && sp(c).contains("iv"); }
    public static String user(Context c) { return sp(c).getString("u", ""); }

    public static void hapus(Context c) {
        sp(c).edit().clear().apply();
        try { KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null); if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS); } catch (Throwable ignored) {}
    }

    // Tombol "Login" di bilah navigasi: halaman login langsung memunculkan sidik jari / wajah (dibaca satu kali).
    private static volatile boolean otomatis = false;
    public static void mintaOtomatis() { otomatis = true; }
    public static boolean ambilOtomatis() { boolean o = otomatis; otomatis = false; return o; }

    /** Dibaca sekali: "" bila belum selesai. */
    public static String ambilHasil() { String h = hasil; if (h != null && h.length() > 0) hasil = ""; return h == null ? "" : h; }

    private static String json(String aksi, boolean ok, String pesan, String u, String p) {
        try { return new JSONObject().put("aksi", aksi).put("ok", ok).put("pesan", pesan == null ? "" : pesan).put("u", u == null ? "" : u).put("p", p == null ? "" : p).toString(); }
        catch (Throwable t) { return "{\"ok\":false,\"pesan\":\"galat\"}"; }
    }

    private static SecretKey kunci() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec.Builder b = new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true);
        if (Build.VERSION.SDK_INT >= 30) b.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        kg.init(b.build());
        return kg.generateKey();
    }

    private interface Selesai { void ok(Cipher c) throws Exception; }

    private static void tanya(final Activity a, final Cipher cipher, final String aksi, final Selesai selesai) {
        BiometricPrompt.Builder pb = new BiometricPrompt.Builder(a)
                .setTitle("aktifkan".equals(aksi) ? "Aktifkan login biometrik" : "Masuk dengan biometrik")
                .setSubtitle("Takmirul Masjid")
                .setNegativeButton("Batal", a.getMainExecutor(), new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) { hasil = json(aksi, false, "Dibatalkan.", "", ""); sibuk = false; }
                });
        if (Build.VERSION.SDK_INT >= 30) pb.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG);
        BiometricPrompt p = pb.build();
        p.authenticate(new BiometricPrompt.CryptoObject(cipher), new CancellationSignal(), a.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationError(int code, CharSequence msg) { hasil = json(aksi, false, String.valueOf(msg), "", ""); sibuk = false; }
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                try { selesai.ok(r.getCryptoObject().getCipher()); }
                catch (Throwable t) { hasil = json(aksi, false, "Gagal memproses biometrik.", "", ""); }
                sibuk = false;
            }
            // Sidik jari tidak cocok: sistem mengizinkan mencoba lagi sendiri, tidak perlu ditangani.
        });
    }

    /** Aktifkan: simpan username + password terenkripsi (perlu sentuhan biometrik). */
    public static void simpan(final Activity a, final String u, final String pw) {
        if (sibuk) return;
        hasil = "";
        if (!tersedia(a)) { hasil = json("aktifkan", false, "Biometrik tidak tersedia di perangkat ini.", "", ""); return; }
        if (u == null || u.length() == 0 || pw == null || pw.length() == 0) { hasil = json("aktifkan", false, "Data login kosong.", "", ""); return; }
        sibuk = true;
        try {
            try { KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null); if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS); } catch (Throwable ignored) {}
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, kunci());
            final String isi = new JSONObject().put("u", u).put("p", pw).toString();
            final Context app = a.getApplicationContext();
            tanya(a, c, "aktifkan", new Selesai() { @Override public void ok(Cipher cc) throws Exception {
                byte[] ct = cc.doFinal(isi.getBytes(StandardCharsets.UTF_8));
                sp(app).edit().putString("iv", Base64.encodeToString(cc.getIV(), Base64.NO_WRAP))
                        .putString("ct", Base64.encodeToString(ct, Base64.NO_WRAP)).putString("u", u).apply();
                hasil = json("aktifkan", true, "Login biometrik diaktifkan.", u, "");
            } });
        } catch (Throwable t) { sibuk = false; hasil = json("aktifkan", false, "Tidak bisa mengaktifkan biometrik.", "", ""); }
    }

    /** Masuk: minta sentuhan biometrik lalu kembalikan username + password untuk diisikan ke form login. */
    public static void masuk(final Activity a) {
        if (sibuk) return;
        hasil = "";
        if (!aktif(a)) { hasil = json("masuk", false, "Login biometrik belum diaktifkan.", "", ""); return; }
        sibuk = true;
        try {
            byte[] iv = Base64.decode(sp(a).getString("iv", ""), Base64.NO_WRAP);
            final byte[] ct = Base64.decode(sp(a).getString("ct", ""), Base64.NO_WRAP);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, kunci(), new GCMParameterSpec(128, iv));
            tanya(a, c, "masuk", new Selesai() { @Override public void ok(Cipher cc) throws Exception {
                JSONObject j = new JSONObject(new String(cc.doFinal(ct), StandardCharsets.UTF_8));
                hasil = json("masuk", true, "", j.optString("u"), j.optString("p"));
            } });
        } catch (KeyPermanentlyInvalidatedException e) {
            sibuk = false; hapus(a);
            hasil = json("masuk", false, "Data biometrik di perangkat berubah. Login dengan password, lalu aktifkan ulang login biometrik.", "", "");
        } catch (Throwable t) {
            sibuk = false; hapus(a);
            hasil = json("masuk", false, "Login biometrik perlu diaktifkan ulang.", "", "");
        }
    }
}
