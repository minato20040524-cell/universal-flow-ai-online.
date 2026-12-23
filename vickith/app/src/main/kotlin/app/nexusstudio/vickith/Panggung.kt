package app.nexusstudio.vickith

import android.graphics.Matrix
import android.os.Build
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.*

/**
 * Panggung pembuka. Kamera keluar dari portal, logo dirakit, lalu kamera melayang seperti drone
 * mengelilingi layar yang sedang dibangun: panel terbang keluar dari lubang hitam dan terpasang satu
 * per satu, dan panel utama datang terakhir sebagai kepingan yang merakit diri. Panelnya adalah
 * tampilan aslinya, diproyeksikan lewat kamera 3D, jadi di akhir tidak ada pergantian gambar.
 */
class Panggung(aktif: Boolean) {
    var aktif by mutableStateOf(aktif); var t by mutableFloatStateOf(if (aktif) 0f else AKHIR); var jam by mutableFloatStateOf(0f)
    var ukuran by mutableStateOf(Size.Zero); var jumlah = 6
    /** Benar bila waktu film sedang maju, bukan menunggu video dibaca. */
    @Volatile var berjalan = false

    init { kini = this }
    companion object {
        /** Panggung yang sedang dipakai, untuk uji. */
        var kini: Panggung? = null
        const val TUNGGU = 5.0f; const val PANEL = 5.35f; const val UTAMA = 6.75f; const val PASANG = 7.85f; const val AKHIR = 8.80f
        const val UTAMA_KE = -1
        fun p(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
        fun halus(t: Float, a: Float, b: Float): Float { val x = p(t, a, b); return x * x * x * (x * (x * 6 - 15) + 10) }
        fun keluar(x: Float) = 1 - (1 - x).pow(4)
        /** Sampai dengan lentur kecil, tanpa berhenti mendadak. */
        fun duduk(x: Float) = if (x >= 1f) 1f else 1 - (1 - x).pow(3) * cos(x * 4.2f)
        private fun campur(a: Float, b: Float, x: Float) = a + (b - a) * x
        // Jalur drone: waktu, lihat x, lihat y (bagian layar dari tengah), maju, yaw, pitch, roll (derajat).
        private val DRONE = arrayOf(
            floatArrayOf(5.18f, -.30f, .34f, -.40f, -52f, 24f, 13f),
            floatArrayOf(5.78f, -.06f, .24f, -.30f, -30f, 34f, 7f),
            floatArrayOf(6.48f, .16f, .06f, -.20f, 26f, 22f, -8f),
            floatArrayOf(7.18f, .05f, -.10f, .26f, 30f, -16f, -5f),
            floatArrayOf(7.88f, 0f, -.03f, .20f, -9f, -6f, 2f),
            floatArrayOf(8.73f, 0f, 0f, 0f, 0f, 0f, 0f))
    }

    /** Kamera pada saat t: lihat x, y, maju, yaw, pitch, roll; kurva mulus tanpa patahan. */
    private fun kamera(): FloatArray {
        val d = DRONE; val o = FloatArray(6); if (t >= d.last()[0]) return o
        val i = max(0, d.indexOfLast { it[0] <= t }).coerceAtMost(d.size - 2); val a = d[i]; val b = d[i + 1]; val h = b[0] - a[0]; val x = ((t - a[0]) / h).coerceIn(0f, 1f)
        fun lereng(k: Int, j: Int) = if (k == 0 || k == d.size - 1) 0f else (d[k + 1][j] - d[k - 1][j]) / (d[k + 1][0] - d[k - 1][0])
        val x2 = x * x; val x3 = x2 * x
        for (j in 1..6) o[j - 1] = (2 * x3 - 3 * x2 + 1) * a[j] + (x3 - 2 * x2 + x) * h * lereng(i, j) + (-2 * x3 + 3 * x2) * b[j] + (x3 - x2) * h * lereng(i + 1, j)
        return o
    }

    private fun putar(rx: Float, ry: Float, rz: Float): FloatArray {
        val a = Math.toRadians(rx.toDouble()); val b = Math.toRadians(ry.toDouble()); val c = Math.toRadians(rz.toDouble())
        val ca = cos(a).toFloat(); val sa = sin(a).toFloat(); val cb = cos(b).toFloat(); val sb = sin(b).toFloat(); val cc = cos(c).toFloat(); val sc = sin(c).toFloat()
        return floatArrayOf(cb * cc, sa * sb * cc - ca * sc, ca * sb * cc + sa * sc, cb * sc, sa * sb * sc + ca * cc, ca * sb * sc - sa * cc, -sb, sa * cb, ca * cb)
    }
    private fun kali(m: FloatArray, x: Float, y: Float, z: Float) = floatArrayOf(m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z)

    /**
     * Proyeksi bidang ke layar. [kotak] tempat panel di layar, [pusat] titik putar dalam panel, [geser] pergeseran 3D,
     * [r] putaran. Null bila di belakang kamera.
     */
    fun proyeksi(kotak: Rect, pusat: Offset, geser: FloatArray, r: FloatArray, besar: Float, bagian: Rect): Matrix? {
        val W = ukuran.width; val H = ukuran.height; val F = H * 1.05f; val k = kamera(); val R = putar(k[4], k[3], k[5]); val rp = putar(r[0], r[1], r[2])
        val a0 = floatArrayOf(rp[0] * besar, rp[3] * besar, rp[6] * besar); val b0 = floatArrayOf(rp[1] * besar, rp[4] * besar, rp[7] * besar)
        val px = kotak.left + pusat.x - W / 2 + geser[0]; val py = kotak.top + pusat.y - H / 2 + geser[1]
        val ox = px - pusat.x * a0[0] - pusat.y * b0[0] - k[0] * W; val oy = py - pusat.x * a0[1] - pusat.y * b0[1] - k[1] * H; val oz = geser[2] - pusat.x * a0[2] - pusat.y * b0[2]
        val a = kali(R, a0[0], a0[1], a0[2]); val b = kali(R, b0[0], b0[1], b0[2]); val o = kali(R, ox, oy, oz); o[2] += k[2] * F + F; o[0] += k[0] * W * .35f; o[1] += k[1] * H * .35f
        for (q in listOf(bagian.topLeft, bagian.topRight, bagian.bottomLeft, bagian.bottomRight)) if (o[2] + a[2] * q.x + b[2] * q.y < F * .12f) return null
        val cx = W / 2 - kotak.left; val cy = H / 2 - kotak.top
        return Matrix().apply { setValues(floatArrayOf((F * a[0] + cx * a[2]) / F, (F * b[0] + cx * b[2]) / F, (F * o[0] + cx * o[2]) / F, (F * a[1] + cy * a[2]) / F, (F * b[1] + cy * b[2]) / F, (F * o[1] + cy * o[2]) / F, a[2] / F, b[2] / F, o[2] / F)) }
    }

    /** Benar bila panel hampir tepat menyamping: hanya tampak segaris, dan perhitungan tekstur GPU bisa rusak di sana. */
    fun pipih(m: Matrix, z: Size): Boolean {
        val q = floatArrayOf(0f, 0f, z.width, 0f, z.width, z.height, 0f, z.height); m.mapPoints(q); var luas = 0f; var keliling = 0f
        for (i in 0 until 4) { val a = i * 2; val b = (i + 1) % 4 * 2; luas += q[a] * q[b + 1] - q[b] * q[a + 1]; keliling += hypot(q[b] - q[a], q[b + 1] - q[a + 1]) }
        return !luas.isFinite() || !keliling.isFinite() || abs(luas) < .02f * keliling * keliling / 4
    }

    /** Saat panel ke-i mulai terbang. Sebelum panel utama, semua panel lain sudah berangkat. */
    fun mulai(i: Int) = PANEL + i * min(.24f, (UTAMA - .30f - PANEL) / max(1, jumlah - 1))
    /** Gelombang saat panel utama terpasang mendorong panel lain sebentar. */
    fun gelombang(jarak: Float): Float { val x = t - PASANG; if (x <= 0f || x > .9f) return 0f; val d = (jarak / ukuran.height - x * 1.5f) / .13f; return exp(-d * d) * (1 - x / .9f) }
}

private val Mw = Color(0xFFFFC4CC)

/** Retakan panel utama: jala titik yang digeser acak, tiap petak dibelah dua. Tetap sama setiap kali. */
private val pecahan: List<List<Offset>> = run { val nx = 5; val ny = 5; val r = java.util.Random(21)
    val t = List((nx + 1) * (ny + 1)) { val x = it % (nx + 1); val y = it / (nx + 1); Offset(if (x == 0 || x == nx) x / nx.toFloat() else (x + (r.nextFloat() - .5f) * .75f) / nx, if (y == 0 || y == ny) y / ny.toFloat() else (y + (r.nextFloat() - .5f) * .75f) / ny) }
    List(nx * ny) { val a = it / nx * (nx + 1) + it % nx; val b = a + 1; val c = a + nx + 1; val d = c + 1; if (r.nextBoolean()) listOf(listOf(t[a], t[b], t[d]), listOf(t[a], t[d], t[c])) else listOf(listOf(t[a], t[b], t[c]), listOf(t[b], t[d], t[c])) }.flatten() }
private val urutPecahan = pecahan.indices.sortedBy { i -> hypot(pecahan[i].sumOf { it.x.toDouble() } / 3 - .5, pecahan[i].sumOf { it.y.toDouble() } / 3 - .5) }

/** Panel disinari lubang hitam: meredup saat membelakangi, dan kilaunya menyapu selama ia berputar. */
private fun DrawScope.terangi(rx: Float, ry: Float, j: Float, f: Float) {
    val c = cos(Math.toRadians(rx.toDouble())).toFloat() * cos(Math.toRadians(ry.toDouble())).toFloat(); val k = 1 - Panggung.p(f, .75f, 1f); if (k <= 0f) return; val r = CornerRadius(j)
    drawRoundRect(Color(0xFF050308).copy(alpha = (.72f * (1 - abs(c)) * k).coerceIn(0f, 1f)), cornerRadius = r); val x = size.width * (.5f + ry / 70f + rx / 90f)
    // Gradasi di layar bergerak dijaga paling banyak tiga warna: lebih dari itu GPU memakai pencarian tabel, yang rusak di sebagian driver.
    fun sinar(l: Float, w: Color) = drawRoundRect(Brush.linearGradient(listOf(Color.Transparent, w, Color.Transparent), start = Offset(x - size.width * l, size.height * (.25f - .25f * l / .35f)), end = Offset(x + size.width * l, size.height * (.25f + .25f * l / .35f))), cornerRadius = r, alpha = k * .8f, blendMode = BlendMode.Plus)
    sinar(.35f, Color(0x55FFD6D6)); sinar(.045f, Color.White.copy(alpha = .60f))
    drawRoundRect(Color.White.copy(alpha = .35f * k), cornerRadius = r, style = Stroke(density))
}

/** Menjadikan tampilan ini panel di panggung. [i] urutan datang; [Panggung.UTAMA_KE] untuk panel utama. */
fun Modifier.panel(g: Panggung, i: Int): Modifier = if (!g.aktif) this else composed {
    var kotak by remember { mutableStateOf(Rect.Zero) }; val lapis = androidx.compose.ui.graphics.rememberGraphicsLayer()
    // Isi panel dirata-kan ke lapisannya sendiri, baru lapisannya dimiringkan: teks tetap mulus dan GPU tidak menghitung huruf dalam perspektif.
    lapis.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
    val hitung = remember { IntArray(1) }
    onGloballyPositioned { kotak = Rect(it.positionInRoot(), it.size.toSize()) }.drawWithContent {
        if (g.t >= Panggung.AKHIR || !g.aktif) { drawContent(); return@drawWithContent }
        val W = g.ukuran.width; val H = g.ukuran.height; if (W == 0f || kotak.isEmpty) return@drawWithContent
        // Mulut portal: di tengah layar agak ke atas, jauh di belakang.
        val tengah = Offset(kotak.left + size.width / 2, kotak.top + size.height / 2); val keX = W / 2 - tengah.x; val keY = H * .42f - tengah.y
        if (i != Panggung.UTAMA_KE) {
            val m = g.mulai(i); val f = Panggung.p(g.t, m, m + 1.05f); if (f <= 0f) return@drawWithContent
            val e = Panggung.duduk(f); val s = 1 - e; val sisi = if (i % 2 == 0) -1f else 1f; val busur = sin(PI.toFloat() * f) * (1 - f)
            val dorong = g.gelombang(abs(tengah.y - H * .35f))
            val geser = floatArrayOf(keX * s + sisi * W * (if (i == 0) .30f else .75f) * busur, keY * s - H * .10f * busur, H * (2.6f * s * s * sign(s) - .42f * busur) - dorong * H * .045f)
            val r = floatArrayOf(-78f * s + dorong * 7f, sisi * 150f * s, sisi * 48f * s)
            val mat = g.proyeksi(kotak, Offset(size.width / 2, size.height / 2), geser, r, 1f, Rect(Offset.Zero, size)) ?: return@drawWithContent
            if (g.pipih(mat, size)) return@drawWithContent
            if (hitung[0]++ % 4 == 0 || f >= 1f) lapis.record { this@drawWithContent.drawContent() } // isinya cukup disegarkan 15 kali sedetik selama terbang
            drawIntoCanvas { c -> c.save(); c.nativeCanvas.concat(mat); lapis.alpha = Panggung.p(f, 0f, .16f); drawLayer(lapis); if (size.height > 54 * density && i != 0) terangi(r[0], r[1], 22 * density, f)
                val k = Panggung.p(g.t, m + .52f, m + 1.05f) // kilat tepi saat terpasang
                if (k > 0f && k < 1f && size.height > 54 * density && i != 0) { val j = CornerRadius(22 * density); drawRoundRect(Mw.copy(alpha = (1 - k) * .9f), cornerRadius = j, style = Stroke((1.2f + 2.2f * (1 - k)) * density)); drawRoundRect(Mw.copy(alpha = (1 - k) * .16f), cornerRadius = j, style = Stroke(9 * density)) }
                c.restore() }
        } else {
            val tt = g.t - Panggung.UTAMA; if (tt <= 0f) return@drawWithContent
            val jadi = Panggung.p(g.t, Panggung.PASANG - .30f, Panggung.PASANG + .08f)
            // Pecahan kaca berpilin keluar dari lubang hitam, memantulkan cahayanya, dan mengunci dari pinggir ke tengah.
            if (jadi < 1f) for (n in urutPecahan) {
                val q = pecahan[n]; val cx = (q[0].x + q[1].x + q[2].x) / 3; val cy = (q[0].y + q[1].y + q[2].y) / 3; val dx = cx - .5f; val dy = cy - .5f; val r0 = java.util.Random(n * 31L + 5); val acak = r0.nextFloat(); val acak2 = r0.nextFloat()
                val mulai = (.62f - hypot(dx, dy)) * .42f + acak * .12f; val f = Panggung.p(tt, mulai, mulai + .78f); if (f <= 0f) continue
                val e = Panggung.duduk(f); val s = 1 - e; val sudut = atan2(dy, dx) + s * 4.6f; val jr = W * (1.05f * sin(PI.toFloat() * f) * (1 - f) + .04f * s)
                val titik = q.map { Offset(it.x * size.width, it.y * size.height) }; val bagian = Rect(titik.minOf { it.x }, titik.minOf { it.y }, titik.maxOf { it.x }, titik.maxOf { it.y }); val pusat = Offset(cx * size.width, cy * size.height)
                val geser = floatArrayOf((W / 2 - kotak.left - pusat.x) * s + cos(sudut) * jr, (H * .30f - kotak.top - pusat.y) * s + sin(sudut) * jr, H * (2.6f * s * abs(s) - .55f * sin(PI.toFloat() * f) * (1 - f)))
                val rx = (200f + 200f * acak) * s; val ry = (300f * (acak2 - .5f) * 2 + 90f) * s; val mat = g.proyeksi(kotak, pusat, geser, floatArrayOf(rx, ry, 160f * s * (acak - .5f)), 1f, bagian) ?: continue
// Sudut pecahan dihitung di sini, lalu digambar sebagai segitiga biasa: ringan dan aman di semua GPU.
                val sudut3 = FloatArray(6) { a -> if (a % 2 == 0) titik[a / 2].x else titik[a / 2].y }; mat.mapPoints(sudut3); val v = List(3) { Offset(sudut3[it * 2], sudut3[it * 2 + 1]) }
                if (v.any { !it.x.isFinite() || !it.y.isFinite() || abs(it.x) > 4 * W || abs(it.y) > 4 * H } || abs((v[1].x - v[0].x) * (v[2].y - v[0].y) - (v[1].y - v[0].y) * (v[2].x - v[0].x)) < 2f) continue
                val bentuk = Path().apply { moveTo(v[0].x, v[0].y); lineTo(v[1].x, v[1].y); lineTo(v[2].x, v[2].y); close() }; val k = 1 - Panggung.p(f, .60f, 1f); val sisa = 1 - jadi
                val sinar = (.5f + .5f * sin(Math.toRadians((rx + ry * 1.3f).toDouble())).toFloat()).pow(3); val a0 = v[n % 3]; val a1 = (v[(n + 1) % 3] + v[(n + 2) % 3]) / 2f
                drawPath(bentuk, Color(0xFF0F1116), alpha = .62f * sisa)
                drawPath(bentuk, Brush.linearGradient(0f to Color(0x2CC49CF0), .52f to Color(1f, .95f, .96f, .30f + .65f * sinar), 1f to Color(0x14FFC4CC), start = a0, end = a1), alpha = (.10f + .90f * k) * sisa, blendMode = BlendMode.Plus)
                drawPath(bentuk, Brush.linearGradient(listOf(Color.White, Color(0x66FFC4CC), Color(0x33FFFFFF)), a0, a1), alpha = (.16f + .8f * k) * sisa, style = Stroke(1.1f * density, join = StrokeJoin.Bevel))
            }
            if (jadi > 0f) {
                val q = g.t - Panggung.PASANG; val hentak = sin((q * 9f).coerceIn(0f, PI.toFloat())) * exp(-q.coerceAtLeast(0f) * 4f)
                val mat = g.proyeksi(kotak, Offset(size.width / 2, size.height / 2), floatArrayOf(0f, 0f, -H * .07f * hentak), floatArrayOf(0f, 0f, 0f), 1f, Rect(Offset.Zero, size)) ?: return@drawWithContent
                drawIntoCanvas { c -> c.save(); c.nativeCanvas.concat(mat); lapis.record { this@drawWithContent.drawContent() }; lapis.alpha = jadi; drawLayer(lapis)
                    val j = CornerRadius(30 * density); val y = Panggung.p(q, 0f, .75f); val bentuk = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), j)) }
                    if (y < 1f) {
                        // Cahaya menyapu miring, tepi menyala, gelombang meluas.
                        clipPath(bentuk) { val x = size.width * (-.4f + 1.9f * Panggung.keluar(y)); drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .75f * (1 - y)), Color.Transparent), Offset(x - size.width * .22f, 0f), Offset(x + size.width * .10f, size.height * .4f)), blendMode = BlendMode.Plus) }
                        drawRoundRect(Color.White.copy(alpha = (1 - y).pow(1.5f)), cornerRadius = j, style = Stroke((1 + 3 * (1 - y)) * density)); val z = Panggung.keluar(y) * size.width * .55f
                        drawRoundRect(Mw.copy(alpha = .5f * (1 - y).pow(2)), Offset(-z, -z), Size(size.width + 2 * z, size.height + 2 * z), CornerRadius(j.x + z), style = Stroke((1 + 5 * (1 - y)) * density))
                        val r = java.util.Random(9)
                        repeat(40) { val a = r.nextFloat() * 2 * PI.toFloat(); val v = (.5f + .9f * r.nextFloat()) * Panggung.keluar(y); val c0 = Offset(size.width / 2 + cos(a) * size.width * .5f * (1 + v * .5f), size.height / 2 + sin(a) * size.height * .5f * (1 + v)); drawCircle(lerp(Color.White, Mw, r.nextFloat()).copy(alpha = (1 - y)), (.6f + 1.5f * r.nextFloat()) * density * (1 - y * .6f), c0) }
                    }
                    c.restore() }
            }
        }
    }
}

private val uji = Build.FINGERPRINT == "robolectric"

/** Langit hidup di belakang semua layar: panggung pembuka, lalu lubang hitam yang tetap menggantung di sana. */
@Composable
fun LatarDunia(g: Panggung) {
    if (uji) return
    // Kanvasnya hidup lebih lama daripada satu panggung, jadi ia selalu bertanya panggung mana yang sedang dipakai.
    val kini by rememberUpdatedState(g)
    AndroidView({ c -> DuniaView(c, { s, ns -> Langit.saat(s, kini, ns) }, { s, t -> Langit.saat(s, kini, 0, t) }) }, Modifier.fillMaxSize())
}

/** Menjalankan waktu panggung dan menerima ketukan untuk melewati. */
@Composable
fun SutradaraPanggung(g: Panggung, logo: Rect?, tulisan: Rect?, beku: Float?, tunggu: () -> Boolean) {
    var loncat by remember { mutableStateOf(false) }; val siap = logo != null && tulisan != null && g.ukuran.width > 0
    // Header bisa bergeser sesudah tata letak pertama (bilah status, ukuran jendela), jadi tujuan logo selalu mengikutinya.
    LaunchedEffect(logo, tulisan, g.ukuran) {
        if (!siap) return@LaunchedEffect
        val m = min(g.ukuran.width, g.ukuran.height); val cx = g.ukuran.width / 2; val cy = g.ukuran.height / 2; val s = logo!!.width / Logo.LEBAR
        Langit.logo = floatArrayOf((logo.left - cx) / m, (cy - logo.top - (.06f + Logo.TINGGI / 2) * s) / m, logo.width / m); Langit.nama = floatArrayOf((tulisan!!.left - cx) / m, (cy - tulisan.center.y) / m, tulisan.width / m, tulisan.height / m)
    }
    LaunchedEffect(g, siap) {
        if (!siap) return@LaunchedEffect
        if (beku != null) { g.t = beku; g.jam = beku; return@LaunchedEffect }
        val sejak = System.nanoTime(); while (!Langit.siap && !uji && System.nanoTime() - sejak < 4_000_000_000) withFrameNanos { }
        var lalu = withFrameNanos { it }
        while (g.t < Panggung.AKHIR) withFrameNanos {
            // Frame yang terlambat tidak membuat animasi melompat.
            val d = ((it - lalu) / 1e9f).coerceAtMost(.04f); lalu = it; g.jam += d
            if (loncat && g.t < Panggung.PASANG - .1f && !tunggu()) g.t = Panggung.PASANG - .1f
            // Berhenti sebentar bersama logo sampai videonya selesai dibaca.
            g.berjalan = g.t + d < Panggung.TUNGGU || !tunggu(); if (g.berjalan) g.t += d; Langit.nanos = it
        }
        g.aktif = false
    }
    Spacer(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { loncat = true } })
}
