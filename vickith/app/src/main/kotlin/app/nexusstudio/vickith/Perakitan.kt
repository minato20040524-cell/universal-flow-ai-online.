package app.nexusstudio.vickith

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.unit.*
import kotlin.math.*

/**
 * Layar proses. Gambar asli yang pucat terurai menjadi debu dan tersedot ke lubang hitam, lalu kembali
 * sebagai kepingan yang sudah dipercantik dan terpasang satu per satu. Jumlah kepingan yang terpasang
 * dan garis cahaya di tepi bingkai adalah kemajuan sebenarnya.
 */
@Composable
fun Perakitan(s: Sumber, maju: () -> Float, m: Modifier) {
    val asli = remember(s) { s.contoh!!.asImageBitmap() }; val hasil = remember(s) { (s.hasilContoh ?: s.contoh!!).asImageBitmap() }; val rasio = asli.width / asli.height.toFloat()
    val nx = if (rasio >= 1) 8 else 5; val ny = if (rasio >= 1) 5 else 8; val n = nx * ny
    val urut = remember(s) { (0 until n).sortedBy { hypot((it % nx) - (nx - 1) / 2f, ((it / nx) - (ny - 1) / 2f)) + java.util.Random(it * 7L).nextFloat() * 2.2f } }
    val lepas = remember(s) { FloatArray(n) { -1f } }; val warna = remember(s) { android.graphics.Bitmap.createScaledBitmap(s.contoh!!, 16, 16, true).let { k -> IntArray(256) { k.getPixel(it % 16, it / 16) } } }
    var jam by remember(s) { mutableFloatStateOf(0f) }; var kiri by remember { mutableStateOf(Offset.Zero) }; var akar by remember { mutableStateOf(Size(1f, 1f)) }
    LaunchedEffect(s) {
        var lalu = withFrameNanos { it }; var k = 0; var jeda = 0f; val mula = (maju() * n).toInt()
        while (k < mula) lepas[urut[k++]] = -9f // yang sudah jadi sebelum layar dibuka langsung terpasang
        while (true) withFrameNanos { val d = ((it - lalu) / 1e9f).coerceIn(0f, .05f); lalu = it; jeda -= d; if (k < n && k < maju() * n && jeda <= 0f) { lepas[urut[k++]] = jam; jeda = .07f }; jam += d }
    }
    val abu = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.15f) }) }
    Canvas(m.onGloballyPositioned { kiri = it.positionInRoot(); var a: LayoutCoordinates = it; while (a.parentLayoutCoordinates != null) a = a.parentLayoutCoordinates!!; akar = a.size.toSize() }) {
        val t = jam; val lubang = Offset(akar.width * (.5f + Langit.x) - kiri.x, akar.height * .5f - Langit.y * akar.width - kiri.y); val jr = akar.width * 3.3f / Langit.jauh
        val atas = max(lubang.y + jr * 1.25f, 0f); val ruang = size.height - atas - 14 * density; val lb = min(size.width - 48 * density, ruang * rasio); val tg = lb / rasio
        val o = Offset((size.width - lb) / 2, atas + (ruang - tg) / 2 + sin(t * .8f) * 3 * density); val bingkai = Rect(o, Size(lb, tg)); val r = 18 * density; val bentuk = Path().apply { addRoundRect(RoundRect(bingkai, CornerRadius(r))) }
        val bw = lb / nx; val bh = tg / ny
        clipPath(bentuk) { drawRect(Color(0xCC0B0C10), bingkai.topLeft, bingkai.size); drawImage(asli, dstOffset = IntOffset(o.x.roundToInt(), o.y.roundToInt()), dstSize = IntSize(lb.roundToInt(), tg.roundToInt()), alpha = .30f, colorFilter = abu, filterQuality = FilterQuality.Medium)
            val y = o.y + tg * ((t * .28f) % 1f); drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x40FFD3DA)), y - tg * .25f, y), Offset(o.x, y - tg * .25f), Size(lb, tg * .25f)) }
        // Debu dari bagian yang belum jadi, berpilin masuk ke lubang hitam.
        val sisa = urut.filter { lepas[it] == -1f }
        if (sisa.isNotEmpty()) for (i in 0 until 90) {
            val a = java.util.Random(i * 97L + 3); val v = t * (.20f + .16f * a.nextFloat()) + a.nextFloat(); val f = v - floor(v); val q = java.util.Random(i * 131L + floor(v).toLong() * 17); val kp = sisa[q.nextInt(sisa.size)]
            val dx = (kp % nx + q.nextFloat()) / nx; val dy = (kp / nx + q.nextFloat()) / ny; val dari = Offset(o.x + dx * lb, o.y + dy * tg); val e = f * f * (1.6f - .6f * f); val arah = dari - lubang
            val sd = atan2(arah.y, arah.x) + e * e * 3.6f; val jauh = hypot(arah.x, arah.y) * (1 - e) + jr * .55f * e; val at = lubang + Offset(cos(sd) * jauh, sin(sd) * jauh)
            drawCircle(lerp(Color(warna[(dy * 15).toInt() * 16 + (dx * 15).toInt()]), Color(0xFFFFE2E6), .25f + .6f * e), (1.5f - .8f * e) * density, at, alpha = min(1f, f * 6) * min(1f, (1 - f) * 5) * .9f)
        }
        // Kepingan yang sudah terpasang, lalu yang masih terbang di atasnya.
        fun sumber(i: Int) = IntOffset(i % nx * hasil.width / nx, i / nx * hasil.height / ny)
        val sz = IntSize(hasil.width / nx, hasil.height / ny)
        fun durasi(i: Int) = 1.25f + (i % 5) * .06f
        clipPath(bentuk) { for (i in urut) { val f = if (lepas[i] == -1f) -1f else (t - lepas[i]) / durasi(i); if (f < 1f) continue
            val a = Offset(o.x + i % nx * bw, o.y + i / nx * bh); drawImage(hasil, sumber(i), sz, IntOffset(floor(a.x).toInt(), floor(a.y).toInt()), IntSize(ceil(bw).toInt() + 1, ceil(bh).toInt() + 1), filterQuality = FilterQuality.Medium)
            val k = ((f - 1) * durasi(i) / .55f).coerceIn(0f, 1f); if (k < 1f) { drawRect(Color.White.copy(alpha = .45f * (1 - k) * (1 - k)), a, Size(bw, bh)); drawRect(Color.White.copy(alpha = 1 - k), a, Size(bw, bh), style = Stroke(1.4f * density)) } } }
        for (i in urut) { if (lepas[i] < 0f) continue; val f = (t - lepas[i]) / durasi(i); if (f >= 1f) continue
            val e = 1 - (1 - f).pow(3); val p = Offset(o.x + (i % nx + .5f) * bw, o.y + (i / nx + .5f) * bh); val arah = p - lubang; val sd = atan2(arah.y, arah.x) - (1 - e) * 4.4f; val jauh = hypot(arah.x, arah.y) * e + jr * .5f * (1 - e)
            val at = lubang + Offset(cos(sd) * jauh, sin(sd) * jauh); val z = (.10f + .90f * e) * (1 + .75f * sin(PI.toFloat() * f)); val balik = cos((1 - e) * 7f)
            withTransform({ translate(at.x, at.y); rotate((1 - e) * 210f * (if (i % 2 == 0) 1 else -1), Offset.Zero); scale(z * (if (abs(balik) < .08f) .08f else balik), z, Offset.Zero) }) {
                drawImage(hasil, sumber(i), sz, IntOffset((-bw / 2).toInt(), (-bh / 2).toInt()), IntSize(bw.toInt(), bh.toInt()), alpha = min(1f, f * 5), filterQuality = FilterQuality.Medium); drawRect(Color.White.copy(alpha = .7f * (1 - e) + .15f), Offset(-bw / 2, -bh / 2), Size(bw, bh), style = Stroke(1.2f * density / z)) }
        }
        // Tepi bingkai menyala sejauh kemajuan.
        drawPath(bentuk, Color.White.copy(alpha = .16f), style = Stroke(density)); val u = PathMeasure().apply { setPath(bentuk, false) }; val pj = u.length * maju().coerceIn(0f, 1f)
        if (pj > 1f) { val g = Path(); u.getSegment(0f, pj, g, true); drawPath(g, Color(0x30FFC4CC), style = Stroke(9 * density, cap = StrokeCap.Round)); drawPath(g, Brush.linearGradient(listOf(Color.White, Color(0xFFFFC4CC), Color.White), bingkai.topLeft, bingkai.bottomRight), style = Stroke(2.2f * density, cap = StrokeCap.Round))
            val c = u.getPosition(pj); val d = (11 + 3 * sin(t * 5)) * density; drawCircle(Brush.radialGradient(listOf(Color.White, Color(0x88FFC4CC), Color.Transparent), c, d), d, c) }
    }
}
