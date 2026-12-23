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
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)); File(ke, "$nama.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; a.pause().stop().destroy()
    }
    private fun shadowOf() = repeat(30) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(80)) }

    @Test fun layar() {
        val a = File(ke, "a.png"); val b = File(ke, "b.png"); assumeTrue(ke.isNotEmpty() && a.exists()); org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val s = Sumber(android.net.Uri.EMPTY, true, 1920, 1080, 3_500_000, 28f, 8_400_000, true).apply { contoh = BitmapFactory.decodeFile(a.path); tajam = contoh; berwarna = BitmapFactory.decodeFile(b.path); lengkap = berwarna; resep = Resep(Situasi(.19, .7, .76, .06, 0.0, 0.0, false, false, .77, 0.0, .61), FloatArray(0)) }
        val i = Intent().putExtra("dari_velkith", true)
        Kerja.layar = Kerja.Layar.Atur(s); potret("layar_1", i)
        Kerja.maju = .62f; Kerja.tahap = "Menajamkan dan melengkapi gerak"; Kerja.layar = Kerja.Layar.Proses(s); potret("layar_2", i)
        val f = File(RuntimeEnvironment.getApplication().cacheDir, "hasil/x.png").apply { parentFile!!.mkdirs(); b.copyTo(this, true) }
        Kerja.layar = Kerja.Layar.Selesai(s, Hasil(f, false, 1920, 1080, 6_100_000, "Getaran diredam, gambar diperbesar 14%", 60), android.net.Uri.EMPTY); potret("layar_3", i)
        Kerja.layar = Kerja.Layar.Dasbor; potret("layar_0", i)
    }
}
