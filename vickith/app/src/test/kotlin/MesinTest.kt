package app.nexusstudio.vickith

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.*

class MesinTest {
    private val m = Situasi(.10, .52, .93, .06, .004, -.006, orang = true, senja = false, kabut = .3, gelap = 0.0, pucat = .59)

    @Test fun lutWajar() {
        val l = Cerdas.racik(m); assertTrue(l.all { it in 0f..1f }); val n = Cerdas.N
        fun abu(i: Int) = l[(i * n * n + i * n + i) * 3 + 1]
        for (i in 1 until n) assertTrue("nada harus terus naik di $i", abu(i) >= abu(i - 1) - 1e-4f)
        File(System.getProperty("java.io.tmpdir"), "vickith_lut.txt").writeText(l.joinToString(" "))
    }

    /** Wajah gelap tidak boleh menjadi lebih gelap setelah diwarnai. */
    @Test fun wajahTidakMenggelap() {
        for (wl in listOf(.30, .38, .45, .55, .65)) for (t in listOf(.35, .5, .65)) {
            val l = Cerdas.racik(m.copy(wajah = wl, tengah = t)); val o = DoubleArray(3); val n = Cerdas.N
            Cerdas.keRgb(wl, .02, .03, o); val i = o.map { (it * 32).roundToInt() }; val a = DoubleArray(3); Cerdas.keLab(i[0] / 32.0, i[1] / 32.0, i[2] / 32.0, a)
            val k = (i[2] * n * n + i[1] * n + i[0]) * 3; val b = DoubleArray(3); Cerdas.keLab(l[k].toDouble(), l[k + 1].toDouble(), l[k + 2].toDouble(), b)
            assertTrue("wajah $wl latar $t: ${a[0]} -> ${b[0]}", b[0] >= a[0] - .012)
        }
    }

    /** Gambar buatan yang digoyang dengan gerakan yang diketahui. */
    private fun dunia(x: Double, y: Double) = (128 + 45 * sin(x * .21) * cos(y * .17) + 30 * sin(x * .07 + y * .11) + 28 * sin(x * .43 - y * .31) * sin(y * .05)).toFloat()
    private fun frame(dx: Double, dy: Double, r: Double) = Abu(234, 416, FloatArray(234 * 416) { val x = it % 234 - 117.0; val y = it / 234 - 208.0; val c = cos(r); val s = sin(r); dunia(c * x + s * y - dx + 500, -s * x + c * y - dy + 500) })
    private fun goyang(i: Int) = Triple(2.2 * sin(i * 1.7) + 1.2 * sin(i * .6), 1.8 * cos(i * 2.1) + sin(i * .5), .004 * sin(i * 1.3))

    @Test fun getaranHilang() {
        val g = Getar(); val n = 90; val asli = (0 until n).map { val (a, b, r) = goyang(it); Triple(a + it * .4, b, r) } // kamera juga bergeser pelan, harus tetap ada
        val t0 = System.nanoTime(); asli.forEachIndexed { i, (a, b, r) -> g.tambah(i * 33_333L, frame(a, b, r)) }; val ms = (System.nanoTime() - t0) / 1e6 / n
        val k = g.koreksi(); assertTrue(k.alasan, k.aktif)
        fun cepat(x: List<Double>) = sqrt((2 until n - 2).sumOf { (x[it] - (x[it - 2] + x[it - 1] + x[it + 1] + x[it + 2]) / 4).pow(2) } / n)
        val sx = cepat(asli.map { it.first }); val sy = cepat(asli.map { it.second }); val hx = cepat(asli.mapIndexed { i, p -> p.first + k.dx[i] * 234 / k.zoom }); val hy = cepat(asli.mapIndexed { i, p -> p.second + k.dy[i] * 416 / k.zoom })
        println("getar x %.2f -> %.2f, y %.2f -> %.2f, zoom %.3f, %.1f ms/frame".format(sx, hx, sy, hy, k.zoom, ms))
        assertTrue(hx < sx * .15 && hy < sy * .15)
    }
    @Test fun videoDiamDibiarkan() { val g = Getar(); repeat(40) { g.tambah(it * 33_333L, frame(0.0, 0.0, 0.0)) }; assertFalse(g.koreksi().aktif) }
    @Test fun geserMulusDibiarkan() { val g = Getar(); repeat(60) { g.tambah(it * 33_333L, frame(it * .8, 0.0, 0.0)) }; assertFalse(g.koreksi().alasan, g.koreksi().aktif) }
}
