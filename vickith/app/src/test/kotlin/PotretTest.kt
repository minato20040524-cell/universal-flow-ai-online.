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
    private fun shadowOf() = repeat(6) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(80)) }

    @Test fun pembuka() {
        assumeTrue(ke.isNotEmpty()); File(ke).mkdirs(); org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16)); Kerja.layar = Kerja.Layar.Dasbor
        for (t in listOf(.16f, .30f, .50f, .72f, 1.0f, 1.30f, 1.45f, 1.66f, 1.98f, 2.75f, 2.95f, 3.36f)) potret("buka_%03d".format((t * 100).toInt()), Intent().putExtra("beku", t))
    }
}
