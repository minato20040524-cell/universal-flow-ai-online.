package app.nexusstudio.vickith

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.*
import androidx.compose.runtime.*
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.*

/** Keadaan aplikasi. Hidup selama proses hidup, jadi kerja tetap jalan saat layar ditinggal. */
object Kerja {
    sealed interface Layar { data object Dasbor : Layar; data object Memuat : Layar; class Atur(val s: Sumber) : Layar; class Proses(val s: Sumber) : Layar; class Selesai(val s: Sumber, val h: Hasil, val uri: Uri?) : Layar }
    var layar by mutableStateOf<Layar>(Layar.Dasbor); var tahap by mutableStateOf(""); var maju by mutableFloatStateOf(0f); var galat by mutableStateOf<String?>(null)
    var mulaiPada = 0L
    /** Saat aplikasi terakhir tampil di depan. */
    @Volatile var bangun = 0L
    var warna by mutableStateOf(true); var kuat by mutableFloatStateOf(1f); var stabil by mutableStateOf(true); var hd by mutableStateOf(true); var gerak by mutableStateOf(true); var tujuan by mutableStateOf(Tujuan.PENUH)
    private val lingkup = CoroutineScope(SupervisorJob() + Dispatchers.Main); private var tugas: Job? = null

    fun buka(c: Context, uri: Uri, dariVelkith: Boolean) {
        if (layar is Layar.Proses) { galat = "Tunggu proses yang sedang berjalan selesai dulu"; return }
        tugas?.cancel(); galat = null; layar = Layar.Memuat
        tugas = lingkup.launch {
            try {
                val s = withContext(Dispatchers.Default) { Media.baca(c, uri, dariVelkith).also { Olah.pratinjau(c, it) } }
                layar = Layar.Atur(s)
            } catch (e: CancellationException) { throw e } catch (e: Exception) { layar = Layar.Dasbor; galat = "File tidak bisa dibuka: ${e.message ?: "format tidak dikenal"}" }
        }
    }

    fun mulai(c: Context, s: Sumber) {
        val p = Pilihan(warna, kuat, stabil && s.video, hd, gerak && s.video, tujuan); maju = 0f; Intip.mulai(); Intip.nyala = s.video; mulaiPada = System.nanoTime(); tahap = "Menyiapkan"; galat = null; layar = Layar.Proses(s)
        val i = Intent(c, LayananOlah::class.java); runCatching { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i) }
        tugas = lingkup.launch {
            try {
                val h = Olah.jalan(c, s, p) { t, m -> tahap = t; maju = m }
                val u = withContext(Dispatchers.IO) { runCatching { Media.simpan(c, h.file, h.video) }.getOrNull() }
                layar = Layar.Selesai(s, h, u)
            } catch (e: CancellationException) { layar = Layar.Atur(s); throw e } catch (e: Exception) { android.util.Log.e("Vickith", "olah", e); layar = Layar.Atur(s); galat = "Proses gagal: ${e.message ?: e.javaClass.simpleName}" } finally { Intip.nyala = false; c.stopService(i) }
        }
    }
    fun batal() { tugas?.cancel() }
}

/** Menjaga proses tetap hidup selama video dikerjakan. */
class LayananOlah : Service() {
    private var pantau: Job? = null
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("olah", "Proses video", NotificationManager.IMPORTANCE_LOW))
        val buka = PendingIntent.getActivity(this, 0, packageManager.getLaunchIntentForPackage(packageName), PendingIntent.FLAG_IMMUTABLE)
        fun kabar(m: Int, t: String) = NotificationCompat.Builder(this, "olah").setSmallIcon(R.mipmap.ic_launcher_mono).setContentTitle("Vickith bekerja").setContentText(t).setProgress(100, m, m == 0).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(buka).build()
        val jenis = if (Build.VERSION.SDK_INT >= 35) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING else if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        runCatching { ServiceCompat.startForeground(this, 1, kabar(0, Kerja.tahap), jenis) }
        pantau?.cancel(); pantau = CoroutineScope(Dispatchers.Main).launch { while (isActive) { delay(1000); nm.notify(1, kabar((Kerja.maju * 100).toInt(), Kerja.tahap)) } }
        return START_NOT_STICKY
    }
    override fun onTimeout(startId: Int, fgsType: Int) { stopSelf() }
    override fun onDestroy() { pantau?.cancel(); super.onDestroy() }
}
