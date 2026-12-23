package app.nexusstudio.vickith

import android.content.Intent
import android.graphics.*
import android.os.Looper
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.io.File
import java.time.Duration

/** Memotret layar ke folder di variabel POTRET; dilewati bila variabel itu kosong. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PotretTest {
    private val ke = System.getProperty("potret") ?: ""
    private fun potret(nama: String, i: Intent) {
        val a = Robolectric.buildActivity(MainActivity::class.java, i).setup(); shadowOf(); val v = a.get().window.decorView
        langit(nama); val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)); File(ke, "$nama.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; a.pause().stop().destroy()
    }
    /** Dunia digambar GPU, jadi di sini angkanya yang dicatat; film.js menggambarnya dengan shader yang sama. */
    private val angka = java.util.LinkedHashMap<String, FloatArray>()
    private fun langit(n: String) { val s = Dunia.Saat(); Langit.saat(s, Panggung.kini!!); angka[n] = s.semua() }
    @org.junit.After fun catat() { if (angka.isEmpty()) return; File(ke, "dunia/langit.bin").writeBytes(java.nio.ByteBuffer.allocate(angka.values.sumOf { it.size } * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).also { b -> val f = b.asFloatBuffer(); angka.values.forEach { f.put(it) } }.array()); File(ke, "dunia/langit.txt").writeText(angka.keys.joinToString(",")) }
    private fun shadowOf() = repeat(30) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(80)) }

    @Test fun pembuka() {
        assumeTrue(ke.isNotEmpty()); File(ke).mkdirs(); org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16)); Kerja.layar = Kerja.Layar.Dasbor
        for (t in listOf(5.6f, 6.1f, 6.5f, 6.9f, 7.2f, 7.5f, 7.8f, 8.0f, 8.3f, 8.9f)) potret("buka_%03d".format((t * 100).toInt()), Intent().putExtra("beku", t).putExtra("bening", true))
    }

    @Test fun layar() {
        val a = File(ke, "a.png"); val b = File(ke, "b.png"); assumeTrue(ke.isNotEmpty() && a.exists()); org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val s = Sumber(android.net.Uri.EMPTY, true, 1920, 1080, 3_500_000, 28f, 8_400_000, true).apply { contoh = BitmapFactory.decodeFile(a.path); hasilContoh = BitmapFactory.decodeFile(b.path); resep = Resep(Situasi(.19, .7, .76, .06, 0.0, 0.0, false, false, .77, 0.0, .61), FloatArray(0)) }
        val i = Intent().putExtra("beku", 9f).putExtra("bening", true)
        Kerja.layar = Kerja.Layar.Atur(s); potret("layar_1", i)
        Kerja.maju = .62f; Kerja.tahap = "Mempercantik video"; Kerja.layar = Kerja.Layar.Proses(s); potret("layar_2", i)
        val f = File(RuntimeEnvironment.getApplication().cacheDir, "hasil/x.png").apply { parentFile!!.mkdirs(); b.copyTo(this, true) }
        Kerja.layar = Kerja.Layar.Selesai(s, Hasil(f, false, 1920, 1080, 6_100_000, "Getaran diredam, gambar diperbesar 14%"), android.net.Uri.EMPTY); potret("layar_3", i)
        Kerja.layar = Kerja.Layar.Dasbor; potret("layar_0", i)
    }

    /** Animasi pembuka dengan waktu berjalan sungguhan, 60 gambar per detik. */
    @Test @Config(qualifiers = "w393dp-h851dp-hdpi") fun rekam() {
        assumeTrue(ke.isNotEmpty() && File(ke, "rekam").isDirectory); Kerja.layar = Kerja.Layar.Dasbor
        org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val v = Robolectric.buildActivity(MainActivity::class.java, Intent().putExtra("bening", true)).setup().get().window.decorView; Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)); val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        for (i in 0 until 580) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofNanos(16_666_667)); v.draw(Canvas(b)); langit("%03d".format(i)); File(ke, "rekam/%03d.png".format(i)).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; b.eraseColor(0) }
    }
}
