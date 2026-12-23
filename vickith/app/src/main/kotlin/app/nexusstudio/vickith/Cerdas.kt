package app.nexusstudio.vickith

import kotlin.math.*

/** Hasil pengukuran situasi video. */
data class Situasi(
    val hitam: Double, val tengah: Double, val putih: Double, val warna: Double,
    val castA: Double, val castB: Double, val orang: Boolean, val senja: Boolean,
    val kabut: Double, val gelap: Double, val pucat: Double,
    val noise: Double = 1.0,
    /** Terang wajah (OKLab L), atau null bila tidak ada wajah. */
    val wajah: Double? = null,
) {
    fun label(): String = buildList {
        if (senja) add("cahaya senja")
        if (kabut > .35) add("berkabut")
        if (gelap > .35) add("agak gelap")
        if (pucat > .5) add("warna pucat")
        if (orang) add("ada orang")
        if (noise > 2.5) add("berbintik")
    }.ifEmpty { listOf("cahaya seimbang") }.joinToString(", ")
}

/** Warna cerdas: ukur situasi, lalu racik satu tabel warna 33x33x33 di ruang OKLab. */
object Cerdas {
    const val N = 33

    private fun lin(x: Double) = if (x <= .04045) x / 12.92 else ((x + .055) / 1.055).pow(2.4)
    private fun gam(y: Double) = if (y <= .0031308) 12.92 * y else 1.055 * y.pow(1 / 2.4) - .055
    private fun ss(x: Double, a: Double, b: Double): Double { val t = ((x - a) / (b - a)).coerceIn(0.0, 1.0); return t * t * (3 - 2 * t) }

    fun keLab(r: Double, g: Double, b: Double, o: DoubleArray) {
        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        val l = cbrt(.4122214708 * lr + .5363325363 * lg + .0514459929 * lb)
        val m = cbrt(.2119034982 * lr + .6806995451 * lg + .1073969566 * lb)
        val s = cbrt(.0883024619 * lr + .2817188376 * lg + .6299787005 * lb)
        o[0] = .2104542553 * l + .7936177850 * m - .0040720468 * s
        o[1] = 1.9779984951 * l - 2.4285922050 * m + .4505937099 * s
        o[2] = .0259040371 * l + .7827717662 * m - .8086757660 * s
    }

    fun keRgb(L: Double, a: Double, b: Double, o: DoubleArray) {
        val l = (L + .3963377774 * a + .2158037573 * b).pow(3)
        val m = (L - .1055613458 * a - .0638541728 * b).pow(3)
        val s = (L - .0894841775 * a - 1.2914855480 * b).pow(3)
        o[0] = gam(4.0767416621 * l - 3.3077115913 * m + .2309699292 * s)
        o[1] = gam(-1.2684380046 * l + 2.6097574011 * m - .3413193965 * s)
        o[2] = gam(-.0041960863 * l - .7034186147 * m + 1.7076147010 * s)
    }

    private fun persen(v: DoubleArray, p: Double): Double { // v sudah terurut
        val k = p / 100 * (v.size - 1); val i = k.toInt(); val f = k - i
        return if (i + 1 < v.size) v[i] * (1 - f) + v[i + 1] * f else v[i]
    }

    /** [piksel]: ARGB dari cuplikan yang sudah dikecilkan. */
    fun ukur(piksel: IntArray, orang: Boolean, noise: Double, wajah: Double?): Situasi {
        val n = piksel.size; val L = DoubleArray(n); val C = DoubleArray(n); val o = DoubleArray(3)
        var netral = 0; var ca = 0.0; var cb = 0.0; var senja = 0
        for (i in 0 until n) {
            val p = piksel[i]
            keLab((p shr 16 and 255) / 255.0, (p shr 8 and 255) / 255.0, (p and 255) / 255.0, o)
            L[i] = o[0]; val c = hypot(o[1], o[2]); C[i] = c
            if (c < .045 && o[0] > .35 && o[0] < .97) { netral++; ca += o[1]; cb += o[2] }
            val h = (Math.toDegrees(atan2(o[2], o[1])) + 360) % 360
            if (h > 35 && h < 100 && o[0] > .75 && c > .03) senja++
        }
        L.sort(); C.sort()
        val p1 = persen(L, 1.0); val p50 = persen(L, 50.0); val p99 = persen(L, 99.0); val w = persen(C, 75.0)
        val adaCast = netral > .08 * n
        val pucat = ((.125 - w) / .11).coerceIn(0.0, 1.0)
        val kabut = ((.78 - (p99 - p1)) / .35 + max(0.0, p1 - .12) * 2).coerceIn(0.0, 1.0) * (.15 + .85 * min(1.0, pucat * 1.7))
        return Situasi(p1, p50, p99, w, if (adaCast) ca / netral else 0.0, if (adaCast) cb / netral else 0.0, orang,
            senja > .06 * n, kabut, ((.42 - p50) / .2).coerceIn(0.0, 1.0), pucat, noise, wajah)
    }

    private fun nada(L: Double, m: Situasi, kuat: Double): Double {
        var lo = (m.hitam - .06).coerceIn(0.0, .14) * .7
        var hi = m.putih + (max(.965, m.putih) - m.putih) * .65
        // Kontras video yang sudah sehat hampir tidak disentuh; hanya kabut yang boleh ditarik jauh.
        val ruang = lo + 1 - hi; val boleh = 1 - 1 / (1.025 + .30 * m.kabut)
        if (ruang > boleh) { val f = boleh / ruang; lo *= f; hi = 1 - (1 - hi) * f }
        var x = ((L - lo) / (hi - lo)).coerceIn(0.0, 1.02).pow(1 - .22 * m.gelap)
        val k = kuat * (.016 + .076 * m.kabut) * (1 - .4 * m.gelap)
        val piv = ((m.tengah - lo) / (hi - lo)).coerceIn(.4, .68)
        x += k * if (x < piv) -sin(PI * (x / piv).coerceIn(0.0, 1.0).pow(1.35)) * .42 else sin(PI * ((x - piv) / (1 - piv)).coerceIn(0.0, 1.0)) * .75
        return x.coerceIn(0.0, 1.0)
    }

    /** RGB berurutan; indeks merah paling cepat, lalu hijau, lalu biru. */
    fun racik(m: Situasi, kuat: Double = 1.0): FloatArray {
        val out = FloatArray(N * N * N * 3); val o = DoubleArray(3)
        // Wajah tidak boleh menjadi lebih gelap; wajah gelap dinaikkan sedikit.
        val wl = m.wajah
        val naik = if (wl == null) 0.0 else (wl + .10 * ((.66 - wl) / .3).coerceIn(0.0, 1.0) - nada(wl, m, kuat)).coerceIn(0.0, .075)
        fun hd(h: Double, c: Double, s: Double): Double { val d = ((h - c + 540) % 360 - 180) / s; return exp(-d * d) }
        var k = 0
        for (ib in 0 until N) for (ig in 0 until N) for (ir in 0 until N) {
            keLab(ir / 32.0, ig / 32.0, ib / 32.0, o)
            val L = o[0]; val w = ss(L, .1, .4) * if (m.senja) 0.0 else .45
            val a = o[1] - m.castA * w; val b = o[2] - m.castB * w
            var x = nada(L, m, kuat)
            if (wl != null) { val d = (L - wl) / .17; x = min(1.0, x + naik * exp(-d * d)) }
            val c = hypot(a, b); val h = (Math.toDegrees(atan2(b, a)) + 360) % 360
            val kc = (c - .075) / .05
            val skin = if (m.orang) hd(h, 55.0, 20.0) * exp(-kc * kc) * ss(L, .35, .5) else 0.0
            val s = kuat * (.12 + .50 * m.pucat)
            var up = 1 + s * ss(c, .004, .028) * (1 - c / .23).coerceIn(0.0, 1.0).pow(.8) * (1 - .65 * skin)
            up *= (1 + .16 * kuat * hd(h, 240.0, 38.0) * ss(c, .01, .04) * (1 - ss(c, .13, .2))) * (1 + .12 * kuat * hd(h, 42.0, 22.0) * (1 - skin) * (1 - ss(c, .12, .19)))
            x -= .028 * kuat * hd(h, 240.0, 38.0) * ss(c, .012, .05) * ss(x, .45, .8)
            val ro = Math.toRadians(6 * hd(h, 118.0, 22.0) * ss(c, .03, .08))
            var a2 = (a * cos(ro) - b * sin(ro)) * up; var b2 = (a * sin(ro) + b * cos(ro)) * up
            val sh = ss(x, .03, .18) * (1 - ss(x, .25, .55)); val hl = ss(x, .62, .85) * (1 - ss(x, .9, 1.0)) * ss(c, .012, .04)
            a2 += -.004 * sh * kuat + .002 * hl; b2 += -.013 * sh * kuat + .008 * hl * kuat * if (m.senja) 1.6 else .5
            fun muat(t: Double): Boolean { keRgb(x, a2 * t, b2 * t, o); return o.all { it >= -.002 && it <= 1.002 } } // NaN = tidak muat
            if (!muat(1.0)) { // turunkan kejenuhan sampai masuk layar, tanpa memotong warna
                var l0 = 0.0; var h0 = 1.0
                repeat(14) { val t = (l0 + h0) / 2; if (muat(t)) l0 = t else h0 = t }
                keRgb(x, a2 * l0 * .98, b2 * l0 * .98, o)
            }
            for (j in 0..2) out[k++] = (if (o[j].isNaN()) 0.0 else o[j]).coerceIn(0.0, 1.0).toFloat()
        }
        return out
    }

    /** Derau di area rata, dalam satuan 0..255. */
    fun derau(g: IntArray, w: Int, h: Int): Double {
        val v = ArrayList<Double>(); val lang = max(1, max(w, h) / 480)
        fun hal(x: Int, y: Int): Double { // piksel dikurangi rata-rata halus 5x5
            var s = 0.0; var t = 0.0
            for (j in -2..2) for (i in -2..2) { val k = G[i + 2] * G[j + 2]; s += k * g[(y + j) * w + x + i]; t += k }
            return g[y * w + x] - s / t
        }
        var y = 2
        while (y + 18 < h) { var x = 2
            while (x + 18 < w) { var s = 0.0; for (j in 0 until 16 step 2) for (i in 0 until 16 step 2) { val d = hal(x + i, y + j); s += d * d }; v.add(s / 64); x += 16 * lang }
            y += 16 * lang }
        if (v.isEmpty()) return 1.0
        v.sort(); return sqrt(v[(v.size * .15).toInt()])
    }
    private val G = doubleArrayOf(.249, .707, 1.0, .707, .249)
}
