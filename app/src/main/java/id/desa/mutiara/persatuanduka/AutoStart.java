package id.desa.mutiara.persatuanduka;


import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Menjadwalkan ulang pemeriksaan notifikasi setelah HP menyala atau aplikasi diperbarui. */
public class AutoStart extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        PollService.jadwalkan(context);
    }
}
