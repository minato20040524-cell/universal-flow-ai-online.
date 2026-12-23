package app.nexusstudio.vickith

import java.util.Random
import kotlin.math.*

/** Gambar abu-abu kecil. */
class Abu(val w: Int, val h: Int, val d: FloatArray) {
    fun separuh(): Abu {
        val a = w / 2; val b = h / 2; val o = FloatArray(a * b)
        for (y in 0 until b) for (x in 0 until a) { val i = 2 * y * w + 2 * x; o[y * a + x] = (d[i] + d[i + 1] + d[i + w] + d[i + w + 1]) * .25f }
        return Abu(a, b, o)
    }
    fun di(x: Float, y: Float): Float {
        val cx = x.coerceIn(0f, w - 1.001f); val cy = y.coerceIn(0f, h - 1.001f); val i = cx.toInt(); val j = cy.toInt(); val u = cx - i; val v = cy - j; val k = j * w + i
        return (d[k] * (1 - u) + d[k + 1] * u) * (1 - v) + (d[k + w] * (1 - u) + d[k + w + 1] * u) * v
    }
}

/** Gerak satu frame terhadap frame sebelumnya, di pusat gambar (piksel gambar kecil). */
class Gerak(val dx: Double, val dy: Double, val putar: Double, val skala: Double, val yakin: Double, val potong: Boolean = false)

/** Koreksi per frame: geser (bagian dari lebar/tinggi), putar (radian), dan pembesaran. */
class Koreksi(val waktu: LongArray, val dx: DoubleArray, val dy: DoubleArray, val putar: DoubleArray, val besar: DoubleArray, val aktif: Boolean, val alasan: String, val zoom: Double) {
    fun di(us: Long): Int {
        var i = waktu.binarySearch(us)
        if (i < 0) { i = -i - 1; if (i >= waktu.size) i = waktu.size - 1 else if (i > 0 && us - waktu[i - 1] < waktu[i] - us) i-- }
        return i
    }
}

/** Mengukur getaran dengan melacak titik, lalu menghitung jalur kamera yang halus. */
class Getar {
    private var lalu: List<Abu>? = null
    private val acak = Random(7)
    val gerak = ArrayList<Gerak>(); val waktu = ArrayList<Long>()
    private var w = 1; private var h = 1

    fun tambah(us: Long, g: Abu) {
        w = g.w; h = g.h
        val p = ArrayList<Abu>().apply { add(g); add(g.separuh()); add(last().separuh()); if (min(g.w, g.h) >= 160) add(last().separuh()) }
        gerak.add(lalu?.let { hitung(it, p) } ?: Gerak(0.0, 0.0, 0.0, 0.0, 1.0)); waktu.add(us); lalu = p
    }

    private fun hitung(a: List<Abu>, b: List<Abu>): Gerak {
        val kA = a[2]; val kB = b[2]; var beda = 0.0
        for (i in kA.d.indices) beda += abs(kA.d[i] - kB.d[i]); beda /= kA.d.size
        if (beda > 30) return Gerak(0.0, 0.0, 0.0, 0.0, 1.0, potong = true)
        val pts = titik(a[0]); val m = ArrayList<FloatArray>()
        for (p in pts) {
            val q = lacak(a, b, p[0], p[1]) ?: continue
            val r = lacak(b, a, q[0], q[1]) ?: continue
            if (hypot(r[0] - p[0], r[1] - p[1]) < .7f) m.add(floatArrayOf(p[0] - w / 2f, p[1] - h / 2f, q[0] - w / 2f, q[1] - h / 2f))
        }
        if (m.size < 15) return Gerak(0.0, 0.0, 0.0, 0.0, 0.0)
        var best = 0; var bm: DoubleArray? = null
        repeat(80) {
            val u = m[acak.nextInt(m.size)]; val v = m[acak.nextInt(m.size)]
            val s = pas(listOf(u, v)); if (s != null) { val n = m.count { salah(s, it) < .8 }; if (n > best) { best = n; bm = s } }
        }
        var s = bm ?: return Gerak(0.0, 0.0, 0.0, 0.0, 0.0)
        repeat(3) { s = pas(m.filter { salah(s, it) < .8 }) ?: s }
        val yakin = m.count { salah(s, it) < .8 } / m.size.toDouble()
        if (yakin < .35) return Gerak(0.0, 0.0, 0.0, 0.0, yakin)
        return Gerak(s[2], s[3], atan2(s[1], s[0]), ln(hypot(s[0], s[1])), yakin)
    }

    private fun salah(s: DoubleArray, m: FloatArray) = hypot(s[0] * m[0] - s[1] * m[1] + s[2] - m[2], s[1] * m[0] + s[0] * m[1] + s[3] - m[3])

    /** Kemiripan (geser, putar, skala) kuadrat terkecil: x' = a x - b y + c, y' = b x + a y + d. */
    private fun pas(m: List<FloatArray>): DoubleArray? {
        val n = m.size; if (n < 2) return null
        var mx = 0.0; var my = 0.0; var nx = 0.0; var ny = 0.0
        for (p in m) { mx += p[0]; my += p[1]; nx += p[2]; ny += p[3] }
        mx /= n; my /= n; nx /= n; ny /= n
        var s = 0.0; var a = 0.0; var b = 0.0
        for (p in m) { val x = p[0] - mx; val y = p[1] - my; val u = p[2] - nx; val v = p[3] - ny; s += x * x + y * y; a += x * u + y * v; b += x * v - y * u }
        if (s < 25) return null
        a /= s; b /= s
        return doubleArrayOf(a, b, nx - a * mx + b * my, ny - b * mx - a * my)
    }

    /** Titik bersudut, merata per petak supaya orang yang bergerak tidak mendominasi. */
    private fun titik(g: Abu): List<FloatArray> {
        val out = ArrayList<FloatArray>(); val nx = 10; val ny = max(6, nx * g.h / g.w).coerceAtMost(16); val pw = (g.w - 20) / nx; val ph = (g.h - 20) / ny
        for (j in 0 until ny) for (i in 0 until nx) {
            val x0 = 10 + i * pw; val y0 = 10 + j * ph; val c = ArrayList<FloatArray>()
            var y = y0; while (y < y0 + ph) { var x = x0; while (x < x0 + pw) {
                var xx = 0f; var yy = 0f; var xy = 0f
                for (v in -2..2) for (u in -2..2) { val k = (y + v) * g.w + x + u; val gx = g.d[k + 1] - g.d[k - 1]; val gy = g.d[k + g.w] - g.d[k - g.w]; xx += gx * gx; yy += gy * gy; xy += gx * gy }
                val e = (xx + yy) / 2 - sqrt((xx - yy) * (xx - yy) / 4 + xy * xy); if (e > 500) c.add(floatArrayOf(x.toFloat(), y.toFloat(), e)); x += 2 }; y += 2 }
            c.sortByDescending { it[2] }; var n = 0; val t = ArrayList<FloatArray>()
            for (p in c) { if (t.none { hypot(it[0] - p[0], it[1] - p[1]) < 6 }) { t.add(p); if (++n == 3) break } }
            out.addAll(t)
        }
        return out
    }

    private val tpl = FloatArray(R2 * R2); private val gxs = FloatArray(R2 * R2); private val gys = FloatArray(R2 * R2)

    /** Lucas-Kanade bertingkat. */
    private fun lacak(a: List<Abu>, b: List<Abu>, x: Float, y: Float): FloatArray? {
        var u = 0f; var v = 0f
        for (t in a.size - 1 downTo 0) {
            val A = a[t]; val B = b[t]; val f = 1f / (1 shl t); val px = (x + .5f) * f - .5f; val py = (y + .5f) * f - .5f; u *= 2; v *= 2
            var xx = 0f; var yy = 0f; var xy = 0f; var k = 0
            for (j in -R..R) for (i in -R..R) {
                val qx = px + i; val qy = py + j; tpl[k] = A.di(qx, qy); val gx = (A.di(qx + 1, qy) - A.di(qx - 1, qy)) / 2; val gy = (A.di(qx, qy + 1) - A.di(qx, qy - 1)) / 2
                gxs[k] = gx; gys[k++] = gy; xx += gx * gx; yy += gy * gy; xy += gx * gy
            }
            val det = xx * yy - xy * xy; if (det < 1f) { if (t == 0) return null; continue }
            for (it in 0 until 12) {
                var bx = 0f; var by = 0f; k = 0
                for (j in -R..R) for (i in -R..R) { val e = tpl[k] - B.di(px + i + u, py + j + v); bx += e * gxs[k]; by += e * gys[k++] }
                val du = (yy * bx - xy * by) / det; val dv = (xx * by - xy * bx) / det; u += du; v += dv
                if (du * du + dv * dv < .0004f) break
            }
        }
        val qx = x + u; val qy = y + v
        return if (qx < 2 || qy < 2 || qx > w - 3 || qy > h - 3 || !qx.isFinite() || !qy.isFinite()) null else floatArrayOf(qx, qy)
    }

    /** Jalur halus dan koreksinya. [maks] = bagian gambar terbanyak yang boleh terpotong per sisi. */
    fun koreksi(maks: Double = .075): Koreksi {
        val n = gerak.size; val tw = LongArray(n) { waktu[it] }
        fun mati(s: String) = Koreksi(tw, DoubleArray(n), DoubleArray(n), DoubleArray(n), DoubleArray(n) { 1.0 }, false, s, 1.0)
        if (n < 12) return mati("video terlalu pendek")
        val fps = 1e6 * (n - 1) / max(1L, tw[n - 1] - tw[0])
        val C = Array(4) { DoubleArray(n) }; val batas = ArrayList<Int>().apply { add(0); gerak.forEachIndexed { i, g -> if (g.potong && i > 0) add(i) }; add(n) }
        var getar = 0.0; var cacah = 0
        for ((a, b) in batas.zipWithNext()) {
            val l = b - a; if (l < 4) continue
            for (j in 0..3) {
                val p = DoubleArray(l); var s = 0.0
                for (i in 0 until l) { val g = gerak[a + i]; if (i > 0) s += when (j) { 0 -> g.dx; 1 -> g.dy; 2 -> g.putar; else -> g.skala }; p[i] = s }
                val q = halus(p, fps * .9); for (i in 0 until l) C[j][a + i] = q[i] - p[i]
                if (j < 2) { val c = halus(p, fps * .12); for (i in 0 until l) { val e = (p[i] - c[i]) / min(w, h); getar += e * e; cacah++ } }
            }
        }
        getar = sqrt(getar / max(1, cacah)) * 100 // getaran cepat, persen dari sisi pendek
        val yakin = gerak.map { it.yakin }.sorted()[n / 2]
        if (yakin < .45) return mati("gerakan utamanya bukan dari kamera")
        fun p98(x: DoubleArray) = x.map { abs(it) }.sorted()[(.98 * (n - 1)).toInt()]
        val goyang = max(p98(C[0]) / w, p98(C[1]) / h) * 100
        if (getar < .06 && goyang < .5) return mati("video sudah stabil")
        val perlu = max(p98(C[0]) / w, p98(C[1]) / h) * 2 + p98(C[2]) * max(w / h.toDouble(), h / w.toDouble()) + p98(C[3])
        val z = min(perlu, maks * 2); val k = min(1.0, z / perlu); val Z = 1 / (1 - z)
        // Pojok gambar tidak boleh terlihat kosong: kecilkan koreksi pada frame yang kelewat jauh.
        val f = DoubleArray(n) { i ->
            fun muat(t: Double): Boolean {
                val s = Z * exp(C[3][i] * t); val r = C[2][i] * t; val gx = C[0][i] * t * Z; val gy = C[1][i] * t * Z; val co = cos(r) / s; val si = sin(r) / s
                for (sx in SISI) for (sy in SISI) { val x = sx * w / 2 - gx; val y = sy * h / 2 - gy; if (abs(co * x + si * y) > w / 2.0 + .01 || abs(-si * x + co * y) > h / 2.0 + .01) return false }
                return true
            }
            if (muat(k)) k else { var a = 0.0; var b = k; repeat(12) { val t = (a + b) / 2; if (muat(t)) a = t else b = t }; a }
        }
        return Koreksi(tw, DoubleArray(n) { C[0][it] * f[it] / w * Z }, DoubleArray(n) { C[1][it] * f[it] / h * Z }, DoubleArray(n) { C[2][it] * f[it] }, DoubleArray(n) { Z * exp(C[3][it] * f[it]) }, true, "getaran diredam", Z)
    }

    private fun halus(p: DoubleArray, sg: Double): DoubleArray {
        val n = p.size; val k = max(1, (3 * sg).toInt()); val o = DoubleArray(n)
        val bobot = DoubleArray(k + 1) { exp(-.5 * (it / sg).pow(2)) }
        // Di ujung klip, jalur diteruskan secara cermin titik supaya tidak tertarik.
        fun di(i: Int): Double = if (i < 0) { val j = min(-i, n - 1); 2 * p[0] - p[j] } else if (i >= n) { val j = max(2 * n - 2 - i, 0); 2 * p[n - 1] - p[j] } else p[i]
        for (i in 0 until n) { var s = 0.0; var t = 0.0; for (j in -k..k) { val b = bobot[abs(j)]; s += b * di(i + j); t += b }; o[i] = s / t }
        return o
    }

    private companion object { const val R = 7; const val R2 = 15; val SISI = doubleArrayOf(-1.0, 1.0) }
}
