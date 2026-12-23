package app.nexusstudio.vickith

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Saklar di Velkith membuka Vickith tanpa video. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SaklarTest {
    private fun kirim(i: Intent, layar: Kerja.Layar): Boolean {
        val a = Robolectric.buildActivity(MainActivity::class.java).get()
        Kerja.layar = layar; Lipat.buang()
        MainActivity::class.java.getDeclaredMethod("terima", Intent::class.java).apply { isAccessible = true }.invoke(a, i)
        assertEquals(layar, Kerja.layar); return Lipat.sibuk.also { Lipat.buang() }
    }

    @Test fun tanpaVelkithKePlayStore() {
        val a = Robolectric.buildActivity(MainActivity::class.java).get(); toko(a)
        assertEquals("market://details?id=app.nexusstudio.nexus_studio", org.robolectric.Shadows.shadowOf(a).nextStartedActivity.dataString)
    }

    @Test fun permataHanyaDariVelkithDanLayarTidakBerubah() {
        val saklar = Intent().putExtra("dari_velkith", true)
        assertEquals(true, kirim(saklar, Kerja.Layar.Dasbor))
        assertEquals(true, kirim(saklar, Kerja.Layar.Memuat))
        assertEquals(false, kirim(Intent(Intent.ACTION_MAIN), Kerja.Layar.Dasbor))
    }
}
