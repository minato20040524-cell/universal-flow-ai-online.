package app.nexusstudio.vickith

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Keputusan mesin 60 fps dan HD, tanpa GPU. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GerakTest {
    private fun sumber(w: Int, h: Int, fps: Float, video: Boolean = true) = Sumber(android.net.Uri.EMPTY, video, w, h, 10_000_000, fps, 1, false)
    private val semua = { _: Int, _: Int, _: Int -> true }

    /** Sumber 28 fps dengan sebagian frame kembar tetap keluar tepat 60 gambar per detik, berurutan, tanpa bolong. */
    @Test fun keluarSelaluRata60() {
        val g = IramaGerak(true); val keluar = arrayListOf(0L); g.mulai(0); var a = 0L; var kembar = 0
        for (i in 1..280) { val us = i * 1_000_000L / 28; if (g.kembar(if (i % 4 == 0) .001f else .08f, us - a)) { kembar++; continue }; keluar += g.sampai(us); a = us }
        assertEquals(70, kembar); keluar += g.sampai(10_000_000)
        assertEquals(601, keluar.size); for (i in 1 until keluar.size) assertTrue(keluar[i] - keluar[i - 1] in 16_666L..16_667L)
    }
    @Test fun gambarDiamTidakDitahanTerlaluLama() { val g = IramaGerak(true); g.mulai(0); assertTrue(g.kembar(0f, 33_000)); assertFalse(g.kembar(0f, 150_000)) }
    @Test fun tanpa60SemuaFrameDibiarkan() { val g = IramaGerak(false); g.mulai(0); assertFalse(g.kembar(0f, 33_000)); assertEquals(listOf(33_000L), g.sampai(33_000)) }
    /** Video yang sudah sehat: warna boleh lebih hidup, tetapi kontrasnya tidak boleh terasa berubah. Kabut tetap ditembus. */
    @Test fun kontrasTidakDirusak() {
        fun sebar(m: Situasi): Double { val t = Cerdas.racik(m); fun y(i: Int) = t[(i * 33 * 33 + i * 33 + i) * 3 + 1].toDouble()
            return (y(28) - y(6)) / (22 / 32.0) }
        val sehat = sebar(Situasi(.154, .735, .952, .0586, 0.0, 0.0, true, false, 0.0, 0.0, .6)); assertTrue("$sehat", sehat in .99..1.06)
        val kabut = sebar(Situasi(.35, .6, .8, .03, 0.0, 0.0, false, false, 1.0, 0.0, .9)); assertTrue("$kabut", kabut > 1.10)
    }
    @Test fun gantiAdegan() { val g = IramaGerak(true); assertTrue(g.potong(.18f, .59f)); assertFalse(g.potong(.18f, .20f)); assertFalse(g.potong(.01f, .9f)) }

    @Test fun ukuranHd() {
        fun r(w: Int, h: Int, t: Tujuan, hd: Boolean = true) = Rencana.buat(sumber(w, h, 30f), hd, true, t, semua).let { it.w to it.h }
        assertEquals(1080 to 1920, r(576, 1024, Tujuan.PENUH)); assertEquals(1920 to 1080, r(1280, 720, Tujuan.PENUH)); assertEquals(1080 to 1920, r(1080, 1920, Tujuan.PENUH)); assertEquals(3840 to 2160, r(3840, 2160, Tujuan.PENUH))
        assertEquals(720 to 1280, r(576, 1024, Tujuan.WHATSAPP)); assertEquals(1440 to 2560, r(1080, 1920, Tujuan.YOUTUBE)); assertEquals(640 to 480, r(320, 240, Tujuan.PENUH)); assertEquals(576 to 1024, r(576, 1024, Tujuan.PENUH, false))
    }
    /** HP yang tidak sanggup mendapat pilihan yang lebih ringan, bukan kegagalan. */
    @Test fun turunBilaHpTidakSanggup() {
        val s = sumber(1080, 1920, 30f); val a = Rencana.buat(s, true, true, Tujuan.YOUTUBE) { w, _, _ -> w <= 1080 }; assertEquals(1080, a.w); assertEquals(60, a.fps)
        // Klip kecil di HP lemah: 1080p60 tidak bisa, tetapi masih tetap diperbesar semampunya.
        val k = Rencana.buat(sumber(576, 768, 30f), true, true, Tujuan.PENUH) { w, _, _ -> w <= 900 }; assertEquals(864 to 1152, k.w to k.h); assertEquals(60, k.fps)
        val b = Rencana.buat(s, true, true, Tujuan.PENUH) { _, _, f -> f <= 30 }; assertEquals(30, b.fps); assertFalse(b.gerak)
        val c = Rencana.buat(sumber(1920, 1080, 60f), true, true, Tujuan.PENUH, semua); assertEquals(60, c.fps); assertFalse(c.gerak)
    }

    /** Jumlah serpih yang terkunci selalu mengikuti kemajuan, tidak pernah mendahului, dan penuh di akhir. */
    @Test fun permataMengikutiKemajuan() {
        val b = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888); val t = Tungku(b, b); var m = 0f; var lalu = 0
        while (m < 1f) { m = minOf(1f, m + .0015f); t.langkah(1 / 60f, m); val n = t.terpasang; assertTrue(n >= lalu); assertTrue(n <= m * Tungku.JUMLAH); lalu = n }
        repeat(200) { t.langkah(1 / 60f, 1f) }; assertEquals(Tungku.JUMLAH, t.terpasang)
    }
    /** Latar bergeser saat HP diputar, lalu kembali ke tengah. */
    @Test fun giroskopKembaliKeTengah() {
        Cahaya.miringX = 0f; Cahaya.guncang = 0f; val k = Kemudi(); var ns = 1L; repeat(30) { ns += 16_000_000; k.putar(0f, 1.2f, ns) }; assertTrue(Cahaya.miringX > .3f); repeat(600) { ns += 16_000_000; k.putar(0f, 0f, ns) }; assertEquals(0f, Cahaya.miringX, .01f)
        repeat(20) { k.goyang(0f, 9.8f, 0f) }; assertEquals(0f, Cahaya.guncang, .01f); repeat(6) { k.goyang(if (it % 2 == 0) 22f else -22f, 9.8f, 0f) }; assertTrue(Cahaya.guncang > .5f); Cahaya.guncang = 0f
    }
}
