package app.nexusstudio.vickith

import kotlin.math.abs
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
    private fun tenang() { Cahaya.tujuX = 0f; Cahaya.tujuY = 0f; Cahaya.hentak = 0f; Cahaya.dorongX = 0f; Cahaya.dorongY = 0f }
    /** Latar bergeser saat HP diputar, lalu kembali ke tengah. */
    @Test fun giroskopKembaliKeTengah() {
        tenang(); val k = Kemudi(); val a = Ayun(); var ns = 1L; fun putar(n: Int, v: Float) = repeat(n) { ns += 16_000_000; k.putar(0f, v, ns); a.langkah(.016f) }
        putar(30, 1.2f); assertTrue(a.x > .3f); putar(600, 0f); assertEquals(0f, a.x, .01f)
        repeat(20) { k.goyang(0f, 9.8f, 0f) }; assertEquals(0f, Cahaya.hentak, .01f); repeat(6) { k.goyang(if (it % 2 == 0) 22f else -22f, 9.8f, 0f) }; repeat(16) { a.langkah(.016f) }; assertTrue(a.guncang > .5f)
        repeat(500) { a.langkah(.016f) }; assertEquals(0f, a.guncang, .01f); assertEquals(0f, a.ayunX, .01f); tenang()
    }
    /** Sensor 50 kali per detik, layar 60: langkah tiap gambar harus rata, tidak berhenti lalu melompat. */
    @Test fun langkahSensorTidakTerlihat() {
        tenang(); val k = Kemudi(); val a = Ayun(); var sensor = 0L; val gerak = arrayListOf<Float>(); var lalu = 0f
        for (i in 1..60) { val kini = i * 16_666_667L; while (sensor + 20_000_000 <= kini) { sensor += 20_000_000; k.putar(0f, .5f, sensor) }; a.langkah(1 / 60f); if (i > 25) gerak.add(a.x - lalu); lalu = a.x }
        val g = gerak.drop(1); for ((p, q) in g.zipWithNext()) assertTrue("$p ke $q", abs(q - p) < .12f * g.max()); assertTrue(g.min() > 0f); tenang()
    }
    /** Goyangan tidak pernah melompat, dan geraknya sama di 60 maupun 30 gambar per detik. */
    @Test fun goyanganHalusDiSemuaLaju() {
        fun main(fps: Int): List<Float> { tenang(); val a = Ayun(); Cahaya.hentak = 1f; Cahaya.dorongX = .8f; return (1..fps).map { a.langkah(1f / fps); a.ayunX } + a.guncang }
        val a = main(60); val b = main(30); for (i in 0 until 30) assertEquals(a[i * 2 + 1], b[i], .02f); assertEquals(a.last(), b.last(), .02f)
        for (i in 1 until 60) assertTrue(abs(a[i] - a[i - 1]) < .12f); assertTrue(a.dropLast(1).max() > .15f); tenang()
    }
    /** Satu-dua gambar lambat karena berebut GPU tidak membuat latar buram; GPU yang memang lemah menurunkannya. */
    @Test fun latarTetapTajam() {
        val r = Irama(); repeat(64) { r.catat(if (it % 2 == 0) 22f else 4f) }; assertEquals(1f, r.skala, 0f)
        val l = Irama(); repeat(200) { l.catat(20f) }; assertEquals(Irama.BAWAH, l.skala, 0f); assertEquals(2, l.lompat(1))
    }
}
