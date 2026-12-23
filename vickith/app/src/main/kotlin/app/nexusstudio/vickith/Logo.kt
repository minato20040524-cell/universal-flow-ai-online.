package app.nexusstudio.vickith

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Logo Vickith: tanda V milik Velkith, tanpa diubah, ditambah dua bilah yang menjadi K. */
object Logo {
    const val LEBAR = 1.475f; const val TINGGI = .92f; const val LEBAR_V = 1f
    class Bilah(val titik: List<Offset>, val dari: Offset, val ke: Offset, val warna: List<Color>)
    private val T = listOf(Color.White, Color(0xFFDFE3EA), Color(0xFF9AA1AD)); private val D = listOf(Color(0xFFB9BFCA), Color(0xFF6D7481), Color(0xFF4A505B))
    private fun o(vararg v: Double) = v.toList().chunked(2).map { Offset(it[0].toFloat(), it[1].toFloat()) }
    val vKiri = Bilah(o(.0, .0, .24, .0, .5, .5, .5, .92), Offset(0f, 0f), Offset(.42f, .92f), T)
    val vKanan = Bilah(o(1.0, .0, .76, .0, .5, .5, .5, .92), Offset(1f, 0f), Offset(.6f, .92f), D)
    val kAtas = Bilah(o(1.225, .0, 1.475, .0, 1.035, .43, .79, .43), Offset(1.4f, 0f), Offset(.85f, .46f), T)
    val kBawah = Bilah(o(.79, .46, 1.035, .46, 1.475, .92, 1.215, .92), Offset(.8f, .46f), Offset(1.4f, .92f), D)
    val batuKiri = Bilah(o(.5, -.06, .5, .34, .345, .035), Offset(.5f, -.06f), Offset(.5f, .34f), listOf(Color.White, Color(0xFFD9AEB8)))
    val batuKanan = Bilah(o(.5, -.06, .5, .34, .655, .035), Offset(.5f, -.06f), Offset(.5f, .34f), listOf(Color(0xFFD9B9C0), Color(0xFF7D5A64)))
    val mawar = Color(0xFFD9AEB8); val perak = Color(0xFFEAEEF5)

    fun jalur(t: List<Offset>, tutup: Boolean = true) = Path().apply { t.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; if (tutup) close() }
    fun DrawScope.bilah(b: Bilah, alpha: Float = 1f) = drawPath(jalur(b.titik), if (b.warna.size == 3) Brush.linearGradient(0f to b.warna[0], .55f to b.warna[1], 1f to b.warna[2], start = b.dari, end = b.ke) else Brush.linearGradient(b.warna, b.dari, b.ke), alpha.coerceIn(0f, 1f))
    fun DrawScope.batu(alpha: Float = 1f) { bilah(batuKiri, alpha); bilah(batuKanan, alpha) }

    /** Huruf nama, setinggi satu, sama dengan huruf nama Velkith; C digambar dengan aturan yang sama. */
    private val V = .90f to listOf(o(.0, .0, .125, .0, .45, .72, .45, 1.0), o(.9, .0, .775, .0, .45, .72, .45, 1.0))
    private val I = .075f to listOf(o(.0, .0, .075, .0, .075, 1.0, .0, 1.0))
    private val C = .58f to listOf(o(.58, .0, .545, .075, .165, .075, .075, .165, .075, .835, .165, .925, .545, .925, .58, 1.0, .13, 1.0, .0, .87, .0, .13, .13, .0))
    private val K = .585f to listOf(o(.0, .0, .075, .0, .075, 1.0, .0, 1.0), o(.485, .0, .585, .0, .245, .5, .585, 1.0, .485, 1.0, .145, .5))
    private val TE = .60f to listOf(o(.035, .0, .6, .0, .565, .075, .0, .075), o(.2625, .16, .3375, .16, .3375, 1.0, .2625, 1.0))
    private val H = .60f to listOf(o(.0, .0, .075, .0, .075, 1.0, .0, 1.0), o(.525, .0, .6, .0, .6, 1.0, .525, 1.0), o(.16, .4625, .44, .4625, .44, .5375, .16, .5375))
    val huruf = listOf(V, I, C, K, I, TE, H)
    val LEBAR_NAMA = huruf.sumOf { it.first.toDouble() }.toFloat() + .27f * 6
    /** Memecah huruf menjadi segi empat cembung untuk bentuk 3D-nya. C adalah satu pita, K punya satu siku. */
    fun cembung(q: List<Offset>): List<List<Offset>> = when (q.size) {
        4 -> listOf(q)
        12 -> listOf(listOf(0, 1, 2, 11), listOf(11, 2, 3, 10), listOf(10, 3, 4, 9), listOf(9, 4, 5, 8), listOf(8, 5, 6, 7)).map { k -> k.map { q[it] } }
        else -> listOf(listOf(q[0], q[1], q[2], q[5]), listOf(q[5], q[2], q[3], q[4]))
    }
    fun DrawScope.nama(at: Offset, tinggi: Float, muncul: (Int) -> Float = { 1f }) {
        var x = 0f
        huruf.forEachIndexed { i, (l, p) ->
            val f = muncul(i)
            if (f > 0) withTransform({ translate(at.x + x * tinggi, at.y + tinggi * .5f * (1 - f)); scale(tinggi, tinggi, Offset.Zero) }) { p.forEachIndexed { n, q -> drawPath(jalur(q), if (i == 0 && n == 1) Color(0xFFA4ABB8) else Color(0xFFEEF1F6), f) } }
            x += l + .27f
        }
    }
}

@Composable
fun Tanda(lebar: Dp, m: Modifier = Modifier) = Canvas(m.size(lebar, lebar * (.98f / Logo.LEBAR))) {
    val s = size.width / Logo.LEBAR
    withTransform({ translate(0f, .06f * s); scale(s, s, Offset.Zero) }) { with(Logo) { bilah(vKiri); bilah(vKanan); bilah(kAtas); bilah(kBawah); batu() } }
}

@Composable
fun Nama(tinggi: Dp, m: Modifier = Modifier) = Canvas(m.size(tinggi * Logo.LEBAR_NAMA, tinggi)) { with(Logo) { nama(Offset.Zero, size.height) } }
