package app.nexusstudio.vickith

import kotlin.math.*

/**
 * Dunia Vickith: angkasa di tepi lubang hitam, satu ruang 3D dengan satu kamera dan satu cahaya.
 * Di sini hanya hitungannya (tabel cahaya, bentuk logo, gerak); yang menggambar adalah LukisDunia.
 */
object Dunia {
    const val FOKUS = 1.35f
    private const val BC = 2.598076; private const val BM = 22.0; private const val FM = 11.0
    const val TX = 512; const val TY = 512

    /** Lintasan cahaya di sekitar lubang hitam: 1/r untuk tiap parameter tumbukan dan sudut, dan sudut keluarnya. */
    fun tabel(): Pair<FloatArray, FloatArray> {
        val u = FloatArray(TX * TY); val e = FloatArray(TX)
        for (i in 0 until TX) {
            val x = (i + .5) / TX; val q = 2 * x - 1; val b = max(.02, if (q < 0) BC - BC * q * q else BC + (BM - BC) * q * q)
            var w = 0.0; var v = 1 / b; var f = 0.0; var keluar = -1.0; var tamat = 0; val h = FM / TY / 8
            for (j in 0 until TY) { val ke = (j + .5) / TY * FM
                while (f < ke && tamat == 0) { // RK4 untuk u'' = -u + 1.5 u^2
                    fun a(y: Double) = -y + 1.5 * y * y
                    val k1 = v; val l1 = a(w); val k2 = v + h / 2 * l1; val l2 = a(w + h / 2 * k1); val k3 = v + h / 2 * l2; val l3 = a(w + h / 2 * k2); val k4 = v + h * l3; val l4 = a(w + h * k3); val w0 = w
                    w += h / 6 * (k1 + 2 * k2 + 2 * k3 + k4); v += h / 6 * (l1 + 2 * l2 + 2 * l3 + l4); f += h
                    if (w >= 1) tamat = 1 else if (w <= 0) { tamat = 2; keluar = f - h * (-w) / (w0 - w) } }
                u[j * TX + i] = when (tamat) { 1 -> 1f; 2 -> 0f; else -> w.toFloat() } }
            while (tamat == 0) { val k = v + h / 2 * (-w + 1.5 * w * w); v += h * (-(w + h / 2 * v) + 1.5 * (w + h / 2 * v).pow(2)); w += h * k; f += h; if (w >= 1) tamat = 1 else if (w <= 0) { tamat = 2; keluar = f } }
            e[i] = keluar.toFloat()
        }
        for (i in TX - 1 downTo 0) if (e[i] < 0) e[i] = e[min(TX - 1, i + 1)]
        return u to e
    }

    // Bentuk. 0..3 bilah logo, 4 permata, 5..11 huruf. Tiap titik: x y z, normal, nomor.
    private const val CX = .7375f; private const val CY = .46f
    val hurufX = FloatArray(7)
    val bentuk: FloatArray; val awalKristal: Int
    init {
        val o = ArrayList<Float>(); fun segitiga(a: FloatArray, b: FloatArray, c: FloatArray, n: Int, luar: FloatArray) {
            val p = floatArrayOf(b[0] - a[0], b[1] - a[1], b[2] - a[2]); val q = floatArrayOf(c[0] - a[0], c[1] - a[1], c[2] - a[2]); val g = floatArrayOf(p[1] * q[2] - p[2] * q[1], p[2] * q[0] - p[0] * q[2], p[0] * q[1] - p[1] * q[0]); val l = sqrt(g[0] * g[0] + g[1] * g[1] + g[2] * g[2]); if (l < 1e-9f) return
            val s = if (g[0] * (a[0] - luar[0]) + g[1] * (a[1] - luar[1]) + g[2] * (a[2] - luar[2]) < 0) -1 else 1
            for (t in if (s > 0) listOf(a, b, c) else listOf(a, c, b)) { o += t[0]; o += t[1]; o += t[2]; for (k in 0..2) o += g[k] / l * s; o += n.toFloat() } }
        fun segi(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, n: Int, luar: FloatArray) { segitiga(a, b, c, n, luar); segitiga(a, c, d, n, luar) }
        /** Balok dari segi empat cembung, dengan tepi miring supaya sisinya menangkap cahaya. */
        fun balok(q: List<FloatArray>, tebal: Float, miring: Float, n: Int) {
            val c = floatArrayOf(q.map { it[0] }.average().toFloat(), q.map { it[1] }.average().toFloat(), 0f); val m = q.size
            // Geser tiap sisi ke dalam sejauh [miring], lalu potongkan.
            val isi = List(m) { i -> val a = q[(i + m - 1) % m]; val b = q[i]; val d = q[(i + 1) % m]; fun garis(s: FloatArray, t: FloatArray): FloatArray { var nx = t[1] - s[1]; var ny = s[0] - t[0]; val l = hypot(nx, ny); nx /= l; ny /= l; if ((c[0] - s[0]) * nx + (c[1] - s[1]) * ny < 0) { nx = -nx; ny = -ny }; return floatArrayOf(nx, ny, nx * s[0] + ny * s[1] + miring) }
                val g = garis(a, b); val h = garis(b, d); val dt = g[0] * h[1] - g[1] * h[0]; if (abs(dt) < 1e-4f) b else floatArrayOf((g[2] * h[1] - g[1] * h[2]) / dt, (g[0] * h[2] - g[2] * h[0]) / dt) }
            fun z(p: FloatArray, z: Float) = floatArrayOf(p[0], p[1], z)
            val zd = tebal / 2 - miring
            for (s in listOf(1f, -1f)) { for (i in 1 until m - 1) segitiga(z(isi[0], s * tebal / 2), z(isi[i], s * tebal / 2), z(isi[i + 1], s * tebal / 2), n, c); for (i in 0 until m) { val j = (i + 1) % m; segi(z(isi[i], s * tebal / 2), z(isi[j], s * tebal / 2), z(q[j], s * zd), z(q[i], s * zd), n, c) } }
            for (i in 0 until m) { val j = (i + 1) % m; segi(z(q[i], zd), z(q[j], zd), z(q[j], -zd), z(q[i], -zd), n, c) }
        }
        listOf(Logo.vKiri, Logo.vKanan, Logo.kAtas, Logo.kBawah).forEachIndexed { i, b -> balok(b.titik.map { floatArrayOf(it.x - CX, CY - it.y) }, .20f, .022f, i) }
        var x = 0f; Logo.huruf.forEachIndexed { i, (l, p) -> hurufX[i] = x + l / 2 - Logo.LEBAR_NAMA / 2
            for (q in p) for (k in Logo.cembung(q)) balok(k.map { floatArrayOf(it.x - l / 2, .5f - it.y) }, .14f, .012f, 5 + i); x += l + .27f }
        awalKristal = o.size / 7
        // Permata: mahkota rendah enam sisi, badan panjang ke bawah.
        val r = .155f; val ring = List(6) { val a = (it + .5f) * PI.toFloat() / 3; floatArrayOf(r * cos(a), .085f, r * sin(a)) }; val atas = List(6) { val a = (it + .5f) * PI.toFloat() / 3; floatArrayOf(r * .48f * cos(a), .165f, r * .48f * sin(a)) }; val bawah = floatArrayOf(0f, -.235f, 0f); val c = floatArrayOf(0f, .05f, 0f)
        for (i in 0..5) { val j = (i + 1) % 6; segitiga(ring[i], ring[j], bawah, 4, c); segi(ring[i], ring[j], atas[j], atas[i], 4, c); if (i in 1..4) segitiga(atas[0], atas[i], atas[i + 1 - (if (i == 5) 6 else 0)], 4, c) }
        bentuk = o.toFloatArray()
    }

    class Saat {
        val kam = FloatArray(3); val basis = FloatArray(9); val pusat = FloatArray(2); var jam = 0f; var terang = 1f; var redup = 1f; var lorong = 0f; var mulut = 0f; var laju = 0f; var silau = 0f; var tampak = 0f; var debu = 1f
        val letak = FloatArray(16 * 12); val nyala = FloatArray(12); val permata = FloatArray(3); var kilat = 1f; val percik = FloatArray(16); val geser = FloatArray(3)
        fun semua() = kam + basis + pusat + floatArrayOf(jam, terang, redup, lorong, mulut, laju, silau, tampak, debu, kilat) + letak + nyala + permata + percik + geser
    }

    // Waktu film, detik.
    const val KELUAR = 1.30f; const val V = 3.05f; const val K = 3.42f; const val PERMATA = 3.86f; const val NAMA = 3.70f; const val TERBANG = 5.05f; const val SAMPAI = 5.95f
    private fun p(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
    private fun halus(t: Float, a: Float, b: Float): Float { val x = p(t, a, b); return x * x * x * (x * (x * 6 - 15) + 10) }
    private fun campur(a: Float, b: Float, x: Float) = a + (b - a) * x

    /** Kamera mengelilingi lubang hitam: jarak, sudut keliling, tinggi (radian), miring. */
    private val JALUR = arrayOf(floatArrayOf(0f, 27f, -.95f, .050f, .34f), floatArrayOf(1.3f, 21f, -.70f, .045f, .26f), floatArrayOf(2.5f, 14.5f, -.15f, .085f, -.10f), floatArrayOf(3.8f, 15.5f, .22f, .16f, -.16f), floatArrayOf(5.2f, 17f, .36f, .19f, -.20f), floatArrayOf(6.6f, 19f, .52f, .21f, -.24f), floatArrayOf(9f, 21f, .66f, .20f, -.26f))
    private fun jalur(t: Float, k: Int): Float {
        val d = JALUR; if (t <= d[0][0]) return d[0][k]; if (t >= d.last()[0]) return d.last()[k]; val i = d.indexOfLast { it[0] <= t }.coerceAtMost(d.size - 2); val h = d[i + 1][0] - d[i][0]; val x = (t - d[i][0]) / h
        fun l(j: Int) = if (j == 0) (d[1][k] - d[0][k]) / (d[1][0] - d[0][0]) else if (j == d.size - 1) 0f else (d[j + 1][k] - d[j - 1][k]) / (d[j + 1][0] - d[j - 1][0])
        return (2 * x * x * x - 3 * x * x + 1) * d[i][k] + (x * x * x - 2 * x * x + x) * h * l(i) + (3 * x * x - 2 * x * x * x) * d[i + 1][k] + (x * x * x - x * x) * h * l(i + 1)
    }

    /**
     * Mengisi [s]. [t] waktu film, [jam] waktu gas, [logo] dan [nama]: tempat akhir di layar (kiri, atas, lebar) dalam satuan sisi pendek dari tengah layar.
     * [tuju]: sudut layar saat ini (x, y, jarak, terang) dan [campurTuju] seberapa jauh kamera sudah menuju ke sana.
     */
    fun isi(s: Saat, t: Float, jam: Float, logo: FloatArray, nama: FloatArray, tuju: FloatArray, campurTuju: Float, condongX: Float, condongY: Float) {
        s.jam = jam; val c = campurTuju; val dj = campur(jalur(t, 1), tuju[2], c); val az = jalur(t, 2) + (jam - t).coerceAtLeast(0f) * .012f + condongX * .22f; val el = campur(jalur(t, 3), .20f, c) + condongY * .10f; val gl = campur(jalur(t, 4), -.26f, c) + condongX * .10f
        val kx = cos(el) * sin(az); val ky = sin(el); val kz = cos(el) * cos(az); s.kam[0] = dj * kx; s.kam[1] = dj * ky; s.kam[2] = dj * kz
        // Basis kamera menghadap lubang hitam, lalu diputar [gl]. Kolom: kanan, atas, belakang.
        val rx = cos(az); val rz = -sin(az); val ux = -ky * sin(az); val uy = cos(el); val uz = -ky * cos(az); val cg = cos(gl); val sg = sin(gl)
        s.basis[0] = rx * cg + ux * sg; s.basis[1] = uy * sg; s.basis[2] = rz * cg + uz * sg; s.basis[3] = ux * cg - rx * sg; s.basis[4] = uy * cg; s.basis[5] = uz * cg - rz * sg; s.basis[6] = kx; s.basis[7] = ky; s.basis[8] = kz
        val naik = halus(t, 1.5f, 3.0f); s.pusat[0] = campur(-.05f * naik, tuju[0], c); s.pusat[1] = campur(.10f + .22f * naik, tuju[1], c)
        s.terang = campur(1f, tuju[3], c); s.redup = 1f; s.laju = .9f * t + 1.25f * t * t; s.lorong = if (t < 1.62f) 1f else 0f
        s.mulut = .035f + .13f * halus(t, 0f, .95f) + 2.6f * p(t, .70f, 1.60f).pow(3.2f); s.silau = halus(t, .55f, 1.2f) * (1 - halus(t, 1.3f, 2.1f))
        s.geser[0] = 0f; s.geser[1] = 0f; s.geser[2] = 0f; val maju = 6f * t - 2.2f * halus(t, 1.5f, 4f) * 4f; for (i in 0..2) s.geser[i] = -s.basis[6 + i] * (if (t < 4) maju else 6f * 4 - 8.8f + (t - 4) * .25f) * .55f
        s.debu = p(t, 1.35f, 1.9f) * (1 - .6f * c)

        // Logo melayang di depan kamera, sedikit berputar, lalu terbang ke pojok layar.
        val z0 = 4.2f; val skala = .62f / Logo.LEBAR / FOKUS * z0; val f = halus(t, TERBANG, SAMPAI); val zz = z0
        val sk = campur(skala, logo[2] / Logo.LEBAR / FOKUS * zz, f); val lx = campur(0f, (logo[0] + logo[2] / 2) / FOKUS * zz, f); val ly = campur(-.02f / FOKUS * zz, logo[1] / FOKUS * zz, f); val busur = sin(PI.toFloat() * f)
        val ayun = (1 - f); val yaw = (.34f * cos((jam - 3f) * .75f) - .10f) * ayun + busur * .9f; val pitch = (.07f * sin(jam * .9f) - .04f) * ayun
        s.tampak = if (t < 1.35f) 0f else 1 - p(t, SAMPAI - .10f, SAMPAI + .04f); s.nyala.fill(0f)
        fun taruh(i: Int, ox: Float, oy: Float, oz: Float, besar: Float, r: FloatArray, induk: Boolean = true) {
            // letak = geser(logo) * putar(yaw,pitch) * skala * geser(o) * r
            val cy = cos(yaw); val sy = sin(yaw); val cp = cos(pitch); val sp = sin(pitch); val q = if (induk) floatArrayOf(cy, sy * sp, sy * cp, 0f, cp, -sp, -sy, cy * sp, cy * cp) else floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
            val m = FloatArray(9); for (a in 0..2) for (b in 0..2) m[a * 3 + b] = (0..2).sumOf { (q[a * 3 + it] * r[it * 3 + b]).toDouble() }.toFloat() * besar
            val k = i * 16; for (a in 0..2) for (b in 0..2) s.letak[k + b * 4 + a] = m[a * 3 + b]; for (a in 0..2) { s.letak[k + a * 4 + 3] = 0f; s.letak[k + 12 + a] = q[a * 3] * ox + q[a * 3 + 1] * oy + q[a * 3 + 2] * oz }
            s.letak[k + 12] += lx + busur * .25f; s.letak[k + 13] += ly; s.letak[k + 14] += -zz + busur * .55f; s.letak[k + 15] = 1f
        }
        // Bilah: pecahan yang mengorbit, menyalip kamera, melambat, lalu mengunci. Titik putarnya pusat bilah itu.
        val tiba = floatArrayOf(V - .06f, V, K, K + .10f); val dari = arrayOf(floatArrayOf(-2.6f, 1.0f, 5.6f), floatArrayOf(2.9f, -.7f, 6.4f), floatArrayOf(3.4f, 2.0f, 5.2f), floatArrayOf(-3.2f, -2.0f, 6.0f)); val sumbu = arrayOf(floatArrayOf(.3f, .8f, .5f), floatArrayOf(-.6f, .7f, .35f), floatArrayOf(.8f, -.3f, .5f), floatArrayOf(.2f, .5f, -.84f))
        val tengah = arrayOf(floatArrayOf(-.43f, .06f), floatArrayOf(-.045f, .06f), floatArrayOf(.39f, .245f), floatArrayOf(.39f, -.23f))
        for (i in 0..3) {
            val a = p(t, tiba[i] - 1.75f + i * .02f, tiba[i]); val e = 1 - (1 - a).pow(3.2f); val g = 1 - e; val lenting = if (a >= 1f) exp(-(t - tiba[i]) * 9f) * sin((t - tiba[i]) * 26f) * .035f else 0f; val putar = g * 5.6f; val spiral = g * 2.4f
            val dx = dari[i][0] * g * cos(spiral) - dari[i][1] * g * sin(spiral); val dy = dari[i][0] * g * sin(spiral) + dari[i][1] * g * cos(spiral); val r = poros(sumbu[i], putar); val m = tengah[i]
            // pusat bilah tetap di tempatnya selama berputar
            val px = m[0] - (r[0] * m[0] + r[1] * m[1]); val py = m[1] - (r[3] * m[0] + r[4] * m[1]); val pz = -(r[6] * m[0] + r[7] * m[1])
            taruh(i, (px + (if (i < 2) -1 else 1) * lenting) * sk + dx, py * sk + dy, pz * sk + dari[i][2] * g * (1 - .25f * sin(PI.toFloat() * a)), sk, r); s.nyala[i] = 1.1f * exp(-max(0f, t - tiba[i]) * 5f) * (if (a >= 1f) 1f else 0f)
        }
        // Permata memimpin sejak keluar dari portal, berputar, lalu duduk di antara bilah V.
        val g0 = halus(t, 2.55f, PERMATA); val m0 = p(t, 1.35f, 2.3f); val putar = (t * 1.5f) * (1 - g0) + g0 * (2 * PI.toFloat() + PI.toFloat() / 6 * 0) + sin(jam * 1.1f) * .25f * g0; val lompat = sin(PI.toFloat() * g0)
        val bx = campur(.55f * sin(t * 1.7f) * (1 - m0 * .4f), (.5f - CX) * sk, g0); val by = campur(.10f + .16f * sin(t * 2.3f), (CY - .13f) * sk, g0) + lompat * .75f; val bz = campur(1.9f - 1.2f * m0, 0f, g0) + lompat * 1.1f
        taruh(4, bx, by, bz, sk * (1.25f - .25f * g0) * p(t, 1.30f, 1.7f), kaliR(poros(floatArrayOf(0f, 1f, 0f), putar), poros(floatArrayOf(.7f, 0f, .7f), (1 - g0) * .45f * sin(t * 1.3f)))); for (i in 0..2) s.permata[i] = s.letak[4 * 16 + 12 + i]
        val duduk = t - PERMATA; s.kilat = (.9f + .12f * sin(jam * 2.4f) + (if (duduk > 0) 3.2f * exp(-duduk * 4.2f) else 0f)) * (1 - .75f * f)
        // Huruf berdiri satu per satu, berputar dari sisi tipisnya.
        val hk = campur(.062f / FOKUS * zz, nama[3] / FOKUS * zz, f); val nx = campur(0f, (nama[0] + nama[2] / 2) / FOKUS * zz, f) - lx - busur * .0f; val ny = campur(-.37f / FOKUS * zz, nama[1] / FOKUS * zz, f) - ly
        for (i in 0..6) { val a = p(t, NAMA + i * .075f, NAMA + .75f + i * .075f); val e = 1 - (1 - a).pow(4); val g = 1 - e; taruh(5 + i, nx + hurufX[i] * hk * (1 + g * .6f), ny - g * .55f, g * 1.6f, hk * max(.0001f, min(1f, a * 4)), poros(floatArrayOf(.25f, 1f, 0f), g * 3.3f)); s.nyala[5 + i] = .9f * a * exp(-max(0f, t - NAMA - .45f - i * .075f) * 4f) }
        // Percikan saat mengunci.
        fun percik(k: Int, saat: Float, x: Float, y: Float) { s.percik[k * 4] = lx + x * sk; s.percik[k * 4 + 1] = ly + y * sk; s.percik[k * 4 + 2] = -zz + .15f; s.percik[k * 4 + 3] = if (t < saat) 0f else (t - saat) / .95f }
        percik(0, V, .5f - CX, -.10f); percik(1, K + .08f, .12f, .02f); percik(2, PERMATA, .5f - CX, .33f); percik(3, PERMATA + .02f, .5f - CX, .33f)
    }
    private fun poros(a: FloatArray, w: Float): FloatArray { val l = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]); val x = a[0] / l; val y = a[1] / l; val z = a[2] / l; val c = cos(w); val s = sin(w); val d = 1 - c
        return floatArrayOf(c + x * x * d, x * y * d - z * s, x * z * d + y * s, y * x * d + z * s, c + y * y * d, y * z * d - x * s, z * x * d - y * s, z * y * d + x * s, c + z * z * d) }
    private fun kaliR(a: FloatArray, b: FloatArray) = FloatArray(9) { i -> (0..2).sumOf { (a[i / 3 * 3 + it] * b[it * 3 + i % 3]).toDouble() }.toFloat() }
}
