package app.nexusstudio.vickith

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import app.nexusstudio.vickith.Logo.batu
import app.nexusstudio.vickith.Logo.bilah
import app.nexusstudio.vickith.Logo.nama
import kotlin.math.*

/**
 * Pembuka: dua bilah melesat dan menjadi V (tanda Velkith), permata jatuh ke tengahnya,
 * dua bilah lagi terlempar keluar dan menjadi K, nama muncul, lalu tirai terbelah
 * miring dan logo terbang ke tempatnya di dasbor.
 */
object Pembuka {
    const val BUKA = 2.45f; const val AKHIR = 3.35f
    private fun p(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
    private fun keluar(x: Float) = 1 - (1 - x).pow(4)
    private fun dua(x: Float) = if (x < .5f) 8 * x.pow(4) else 1 - (-2 * x + 2).pow(4) / 2
    private fun pegas(x: Float) = if (x <= 0f) 0f else if (x >= 1f) 1f else 1 - exp(-6.5f * x) * cos(9.5f * x)
    private fun campur(a: Float, b: Float, x: Float) = a + (b - a) * x

    /** [logo] dan [tulisan]: tempat akhir di dasbor, dalam piksel. */
    fun DrawScope.adegan(t: Float, logo: Rect, tulisan: Rect) {
        val W = size.width; val H = size.height; val u = min(W, H * .62f); val buka = dua(p(t, BUKA, AKHIR))
        tirai(t, buka)
        val pindah = dua(p(t, 1.12f, 1.62f)) // V bergeser ke kiri, memberi tempat untuk K
        val terbang = dua(p(t, BUKA, AKHIR - .08f))
        val s0 = campur(u * .40f, u * .56f / Logo.LEBAR, pindah); val s = campur(s0, logo.width / Logo.LEBAR, terbang)
        val lebar = campur(Logo.LEBAR_V, Logo.LEBAR, pindah); val x0 = W / 2 - lebar * s0 / 2; val y0 = H * .44f - Logo.TINGGI * s0 / 2
        val lengkung = sin(PI.toFloat() * terbang) * u * .10f
        val at = Offset(campur(x0, logo.left, terbang) + lengkung, campur(y0, logo.top + .06f * logo.width / Logo.LEBAR, terbang))
        val redup = 1 - terbang

        // Cahaya di balik logo.
        val nyala = p(t, .42f, .75f) * redup
        if (nyala > 0) { val c = Offset(at.x + s * lebar / 2, at.y + s * .4f); drawCircle(Brush.radialGradient(listOf(Logo.mawar.copy(alpha = .20f * nyala), Color.Transparent), c, u * .62f), u * .62f, c) }
        // Kilat saat kedua bilah bertemu, dan saat permata mendarat.
        for ((saat, warna, pusat) in listOf(Triple(.44f, Logo.perak, Offset(.5f, .70f)), Triple(.94f, Logo.mawar, Offset(.5f, .12f)), Triple(1.52f, Logo.perak, Offset(.86f, .445f)))) {
            val f = p(t, saat, saat + .55f); if (f <= 0f || f >= 1f) continue
            val c = at + pusat * s; val r = u * (.04f + .52f * keluar(f))
            drawCircle(warna.copy(alpha = .55f * (1 - f).pow(2)), r, c, style = Stroke(u * .006f * (1 - f) + 1f))
            drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = .9f * (1 - f).pow(3)), Color.Transparent), c, u * .42f), Offset(c.x - u * .5f, c.y - u * .006f), Size(u, u * .012f), blendMode = BlendMode.Plus)
            percik(c, u, f, warna, (saat * 100).toInt())
        }

        // Bilah V dari kiri atas dan kanan atas; bilah K dari sendi keluar ke kanan.
        gerak(at, s, u, p(t, .05f, .46f), Offset(-1.25f, -2.1f), -32f, Logo.vKiri)
        gerak(at, s, u, p(t, .12f, .50f), Offset(1.25f, -2.1f), 32f, Logo.vKanan)
        gerak(at, s, u, p(t, 1.16f, 1.52f), Offset(2.1f, -2.05f), 40f, Logo.kAtas)
        gerak(at, s, u, p(t, 1.24f, 1.60f), Offset(2.0f, 2.1f), -40f, Logo.kBawah)

        // Permata jatuh sambil berputar, lalu memantul pelan.
        val j = p(t, .52f, .94f)
        if (j > 0) {
            val y = -(1 - pegas(p(t, .52f, 1.25f))) * 2.2f; val putar = cos((1 - keluar(p(t, .52f, 1.2f))) * PI.toFloat() * 5); val pusat = Offset(.5f, .12f)
            withTransform({ translate(at.x, at.y + y * s); scale(s, s, Offset.Zero); scale(if (abs(putar) < .06f) .06f else abs(putar), 1f, pusat) }) { batu(p(j, 0f, .2f)) }
            val d = (.55f + .45f * sin(t * 5)) * p(t, .9f, 1.1f) * redup; val c = at + pusat * s
            drawCircle(Brush.radialGradient(listOf(Logo.mawar.copy(alpha = .5f * d), Color.Transparent), c, s * .34f), s * .34f, c, blendMode = BlendMode.Plus)
        }
        // Pantulan cahaya menyapu logo.
        val sapu = p(t, 1.72f, 2.25f)
        if (sapu > 0 && sapu < 1) withTransform({ translate(at.x, at.y); scale(s, s, Offset.Zero) }) {
            val x = -.5f + 2.5f * sapu; val c = Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .85f), Color.Transparent), Offset(x - .16f, 0f), Offset(x + .16f, .12f))
            for (b in listOf(Logo.vKiri, Logo.vKanan, Logo.kAtas, Logo.kBawah, Logo.batuKiri, Logo.batuKanan)) drawPath(Logo.jalur(b.titik), c, blendMode = BlendMode.Plus)
        }
        // Nama.
        val c0 = u * .052f; val cap = campur(c0, tulisan.height, terbang)
        nama(Offset(campur(W / 2 - Logo.LEBAR_NAMA * c0 / 2, tulisan.left, terbang), campur(H * .44f + u * .30f, tulisan.top, terbang)), cap) { keluar(p(t, 1.58f + it * .055f, 1.98f + it * .055f)) }
    }

    private fun DrawScope.gerak(at: Offset, s: Float, u: Float, f: Float, dari: Offset, putar: Float, b: Logo.Bilah) {
        if (f <= 0f) return
        val e = keluar(f); val sisa = 1 - e; val pusat = Offset(b.titik.map { it.x }.average().toFloat(), b.titik.map { it.y }.average().toFloat())
        // Bayangan gerak di belakang bilah.
        for (i in 5 downTo 0) { val g = if (i == 0) sisa else 1 - keluar((f - i * .035f).coerceAtLeast(0f)); if (i > 0 && f >= 1f) continue
            withTransform({ translate(at.x + dari.x * g * s, at.y + dari.y * g * s); scale(s, s, Offset.Zero); rotate(putar * g, pusat) }) { bilah(b, if (i == 0) p(f, 0f, .12f) else .16f * (1 - i / 6f)) } }
    }

    private fun DrawScope.percik(c: Offset, u: Float, f: Float, warna: Color, benih: Int) {
        val r = java.util.Random(benih.toLong())
        repeat(26) { val a = r.nextFloat() * 2 * PI.toFloat(); val j = u * (.10f + .42f * r.nextFloat()) * keluar(f); val z = u * (.0016f + .0034f * r.nextFloat()) * (1 - f)
            drawCircle(lerp(Color.White, warna, r.nextFloat()).copy(alpha = (1 - f) * .9f), z, c + Offset(cos(a) * j, sin(a) * j + u * .10f * f * f)) }
    }

    /** Latar gelap yang terbelah sepanjang garis miring bilah V. */
    private fun DrawScope.tirai(t: Float, buka: Float) {
        if (buka >= 1f) return
        val W = size.width; val H = size.height; val miring = H * .27f; val geser = (W / 2 + miring) * 1.1f * buka
        val dasar = Brush.verticalGradient(0f to Color(0xFF1B1E25), .55f to Color(0xFF0E1014), 1f to Color(0xFF08090B))
        for (k in listOf(-1f, 1f)) {
            val a = Offset(W / 2 + miring + k * geser, 0f); val b = Offset(W / 2 - miring + k * geser, H); val ujung = if (k < 0) -W * 1.6f else W * 2.6f
            drawPath(Logo.jalur(listOf(a, b, Offset(ujung, H), Offset(ujung, 0f))), dasar)
            if (buka > 0f) { drawLine(Brush.verticalGradient(listOf(Color.White, Logo.mawar, Color(0xFF6D7481))), a, b, 3.dp.toPx() * (1 - buka) + 1f, alpha = 1 - buka); drawLine(Logo.mawar.copy(alpha = .10f * (1 - buka)), a, b, 16.dp.toPx()) }
        }
        // Debu cahaya yang melayang.
        val r = java.util.Random(4)
        repeat(34) { val x = r.nextFloat(); val y = r.nextFloat(); val v = .02f + .05f * r.nextFloat(); val q = r.nextFloat(); drawCircle(Logo.perak.copy(alpha = (.05f + .20f * q) * (1 - buka) * p(t, 0f, .5f)), (.6f + 1.4f * q) * density, Offset(x * W, ((y - v * t + 1f) % 1f) * H)) }
    }
}

@Composable
fun PembukaLayar(logo: Rect?, tulisan: Rect?, beku: Float?, terbuka: () -> Unit, selesai: () -> Unit) {
    var t by remember { mutableFloatStateOf(beku ?: 0f) }; var loncat by remember { mutableStateOf(false) }; val siap = logo != null && tulisan != null
    LaunchedEffect(siap) {
        if (!siap || beku != null) return@LaunchedEffect
        var lalu = withFrameNanos { it }; var sudah = false
        while (t < Pembuka.AKHIR) withFrameNanos {
            // Frame yang terlambat tidak membuat animasi melompat.
            t += ((it - lalu) / 1e9f).coerceAtMost(.04f); lalu = it
            if (loncat && t < Pembuka.BUKA) t = Pembuka.BUKA
            if (t >= Pembuka.BUKA && !sudah) { sudah = true; terbuka() }
        }
        selesai()
    }
    Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { loncat = true } }) { if (siap) with(Pembuka) { adegan(t, logo!!, tulisan!!) } else drawRect(Color(0xFF0A0B0E)) }
}
