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
    private fun kirim(i: Intent, layar: Kerja.Layar): Int {
        val a = Robolectric.buildActivity(MainActivity::class.java).get()
        Kerja.layar = layar; val awal = Kerja.portal
        MainActivity::class.java.getDeclaredMethod("terima", Intent::class.java).apply { isAccessible = true }.invoke(a, i)
        assertEquals(layar, Kerja.layar); return Kerja.portal - awal
    }

    @Test fun tanpaVelkithKePlayStore() {
        val a = Robolectric.buildActivity(MainActivity::class.java).get(); toko(a)
        assertEquals("market://details?id=app.nexusstudio.nexus_studio", org.robolectric.Shadows.shadowOf(a).nextStartedActivity.dataString)
    }

    @Test fun portalHanyaDariVelkithDanDiDasbor() {
        val saklar = Intent().putExtra("dari_velkith", true)
        assertEquals(1, kirim(saklar, Kerja.Layar.Dasbor))
        assertEquals(0, kirim(saklar, Kerja.Layar.Memuat))
        assertEquals(0, kirim(Intent(Intent.ACTION_MAIN), Kerja.Layar.Dasbor))
    }
}
