package app.nexusstudio.vickith

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.*
import java.io.File

/** Hanya di versi pengembang: menjalankan mesin pada files/masuk.mp4 lalu mencatat hasilnya. */
class UjiActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val t0 = System.nanoTime(); fun d() = "%.1f dtk".format((System.nanoTime() - t0) / 1e9)
                val s = withContext(Dispatchers.Default) { Media.baca(this@UjiActivity, Uri.fromFile(File(filesDir, "masuk.mp4")), false) }
                Log.i("Uji", "BACA ${d()} ${s.w}x${s.h} ${s.fps}fps ${s.durasiUs}us ${s.resep!!.situasi}")
                val p = withContext(Dispatchers.Default) { Olah.pratinjau(this@UjiActivity, s); s.lengkap ?: s.berwarna!! }; s.tajam?.let { t -> File(filesDir, "tajam.png").outputStream().use { t.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                File(filesDir, "contoh.png").outputStream().use { s.contoh!!.compress(Bitmap.CompressFormat.PNG, 100, it) }; File(filesDir, "pratinjau.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) }; Log.i("Uji", "PRATINJAU ${d()}")
                if (intent.getBooleanExtra("cukup", false)) { Log.i("Uji", "SELESAI pratinjau"); return@launch }
                val h = Olah.jalan(applicationContext, s, Pilihan(intent.getBooleanExtra("warna", true), 1f, intent.getBooleanExtra("stabil", true), intent.getBooleanExtra("hd", true), intent.getBooleanExtra("gerak", true), Tujuan.valueOf(intent.getStringExtra("tujuan") ?: "PENUH"))) { t, m -> Log.i("Uji", "$t ${(m * 100).toInt()}%") }
                h.file.copyTo(File(filesDir, "keluar.mp4"), overwrite = true); Log.i("Uji", "SELESAI ${d()} ${h.w}x${h.h} ${h.fps}fps ${h.bait} ${h.catatan}")
            } catch (e: Throwable) { Log.e("Uji", "GAGAL", e) }
        }
    }
}
