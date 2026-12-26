package app.nexusstudio.vickith

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.util.Locale
import kotlin.math.*

internal val Teks = Color(0xFFF4F4F6); internal val Redup = Color(0xFFB4B5BA); internal val Mawar = Color(0xFFE3BBC4)

/** Ikon garis tipis buatan sendiri, satu gaya untuk semua panel. */
enum class Ikon { VIDEO, FOTO, KIRIM, BINGKAI, PUTAR, PENUH, CENTANG, HP, TUKAR, UNDUH, LATAR }

@Composable
fun Gambar(i: Ikon, z: Dp = 20.dp, warna: Color = Teks) = Canvas(Modifier.size(z)) { ikon(i, warna) }

fun DrawScope.ikon(i: Ikon, c: Color) {
    val s = size.width / 24f; val k = Stroke(1.7f * s, cap = StrokeCap.Round, join = StrokeJoin.Round); fun o(x: Float, y: Float) = Offset(x * s, y * s)
    fun kotak(x: Float, y: Float, w: Float, h: Float, r: Float) = drawRoundRect(c, o(x, y), Size(w * s, h * s), CornerRadius(r * s), style = k)
    fun garis(vararg q: Float, isi: Boolean = false) = drawPath(Path().apply { moveTo(q[0] * s, q[1] * s); for (n in 2 until q.size step 2) lineTo(q[n] * s, q[n + 1] * s); if (isi) close() }, c, style = if (isi) Fill else k)
    when (i) {
        Ikon.VIDEO -> { kotak(2.5f, 6f, 13f, 12f, 3f); garis(15.5f, 10.8f, 21.5f, 7.5f, 21.5f, 16.5f, 15.5f, 13.2f) }
        Ikon.FOTO -> { kotak(3f, 4f, 18f, 16f, 3.5f); drawCircle(c, 1.8f * s, o(8.5f, 9f), style = k); garis(3.6f, 17.5f, 9f, 13f, 12.5f, 16f, 16f, 12f, 20.6f, 16.5f) }
        Ikon.KIRIM -> { val p = Path().apply { moveTo(4 * s, 20 * s); lineTo(5.3f * s, 15.6f * s); arcTo(Rect(3.5f * s, 3.5f * s, 20.5f * s, 20.5f * s), 155f, 312f, false); close() }; drawPath(p, c, style = k); garis(8.5f, 12f, 11f, 14.4f, 15.6f, 9.6f) }
        Ikon.BINGKAI -> { kotak(6.5f, 2.5f, 11f, 19f, 3f); garis(10.4f, 9.2f, 14.6f, 12f, 10.4f, 14.8f, isi = true) }
        Ikon.PUTAR -> { kotak(2.5f, 5f, 19f, 14f, 4.5f); garis(10.2f, 9f, 15f, 12f, 10.2f, 15f, isi = true) }
        Ikon.PENUH -> { garis(3.5f, 9f, 3.5f, 3.5f, 9f, 3.5f); garis(15f, 3.5f, 20.5f, 3.5f, 20.5f, 9f); garis(20.5f, 15f, 20.5f, 20.5f, 15f, 20.5f); garis(9f, 20.5f, 3.5f, 20.5f, 3.5f, 15f); drawCircle(c, 2.6f * s, o(12f, 12f), style = k) }
        Ikon.CENTANG -> garis(5f, 12.5f, 10f, 17f, 19f, 7.5f)
        Ikon.UNDUH -> { garis(12f, 3.5f, 12f, 15f); garis(7f, 10.5f, 12f, 15.5f, 17f, 10.5f); garis(4.5f, 20f, 19.5f, 20f) }
        Ikon.TUKAR -> { garis(4f, 8.5f, 19.5f, 8.5f); garis(15.5f, 4.5f, 19.5f, 8.5f, 15.5f, 12.5f); garis(20f, 16.5f, 4.5f, 16.5f); garis(8.5f, 12.5f, 4.5f, 16.5f, 8.5f, 20.5f) }
        Ikon.LATAR -> { garis(7f, 4f, 17f, 4f, 21.5f, 9.5f, 12f, 20.5f, 2.5f, 9.5f, isi = false); garis(12f, 20.5f, 8f, 9.5f, 12f, 4f, 16f, 9.5f, 12f, 20.5f); garis(2.5f, 9.5f, 21.5f, 9.5f); garis(2.5f, 9.5f, 7f, 4f) }
        Ikon.HP -> { kotak(6.5f, 2.5f, 11f, 19f, 3f); garis(10.5f, 18.3f, 13.5f, 18.3f) }
    }
}

fun Tujuan.ikon() = when (this) { Tujuan.PENUH -> Ikon.PENUH; Tujuan.WHATSAPP -> Ikon.KIRIM; Tujuan.FACEBOOK -> Ikon.BINGKAI; Tujuan.YOUTUBE -> Ikon.PUTAR }

/** Perkiraan ukuran hasil dari bitrate yang benar-benar dipakai mesin. */
fun Tujuan.kira(s: Sumber, hd: Boolean, gerak: Boolean): Long {
    val r = Rencana.buat(s, hd, gerak, this); val b = ((bitrate(r.w, r.h, r.fps.toFloat()) + 128_000L) * (s.durasiUs / 1e6) / 8).toLong(); return if (batas > 0) min(b, batas) else b
}

fun ukuran(b: Long): String = if (b <= 0) "-" else if (b >= 100_000_000) "${b / 1_000_000} MB" else String.format(Locale.forLanguageTag("id"), "%.1f MB", b / 1e6)
fun lama(us: Long): String { val d = (us / 1_000_000).toInt(); return "%d:%02d".format(d / 60, d % 60) }

/** Satu angka penting dalam kepingan kaca kecil. */
@Composable
fun RowScope.Keping(nama: String, nilai: String, geser: Float = 0f, lebar: Float = 1f) = Column(Modifier.weight(lebar).fillMaxHeight().kaca(16.dp, geser = geser, kuat = .8f).padding(11.dp, 9.dp)) {
    Text(nama, color = Redup, fontSize = 12.sp, maxLines = 1); Text(nilai, color = Teks, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, letterSpacing = (-.3).sp)
}

/** Pengukur mendatar: seberapa kuat suatu keadaan terbaca di video. */
@Composable
fun RowScope.Meteran(nama: String, v: Float) = Column(Modifier.weight(1f)) {
    Text(nama, color = Redup, fontSize = 12.sp, maxLines = 1); Spacer(Modifier.height(5.dp))
    Canvas(Modifier.fillMaxWidth().height(4.dp)) { val r = CornerRadius(size.height / 2); drawRoundRect(Color(0x24FFFFFF), cornerRadius = r); val w = max(size.height, size.width * v.coerceIn(0f, 1f)); drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFA77CCB), Color(0xFFFFC4CC), Color.White), 0f, size.width), size = Size(w, size.height), cornerRadius = r) }
}

/** Sebaran terang dan warna wakil dari gambar asli dan hasilnya. */
class Baca(a: Bitmap, b: Bitmap) {
    val asli = sebar(a); val hasil = sebar(b); val warnaAsli: List<Color>; val warnaHasil: List<Color>
    init {
        val p = Bitmap.createScaledBitmap(a, 24, 14, true); val q = Bitmap.createScaledBitmap(b, 24, 14, true); val h = FloatArray(3)
        val at = List(6) { k -> var ada = 0; var baik = -1f; for (y in 0 until 14) for (x in k * 4 until k * 4 + 4) { android.graphics.Color.colorToHSV(q.getPixel(x, y), h); val n = h[1] * h[2]; if (n > baik) { baik = n; ada = y * 24 + x } }; ada }
        warnaAsli = at.map { Color(p.getPixel(it % 24, it / 24)) }; warnaHasil = at.map { Color(q.getPixel(it % 24, it / 24)) }
    }
    private fun sebar(b: Bitmap): FloatArray {
        val q = Bitmap.createScaledBitmap(b, 128, 96, true); val p = IntArray(128 * 96); q.getPixels(p, 0, 128, 0, 0, 128, 96); val n = FloatArray(48)
        for (c in p) n[((c shr 16 and 255) * 299 + (c shr 8 and 255) * 587 + (c and 255) * 114) / 1000 * 47 / 255]++
        val r = FloatArray(48) { i -> (max(0, i - 2)..min(47, i + 2)).map { n[it] }.average().toFloat() }; val t = r.max(); return FloatArray(48) { sqrt(r[it] / t) }
    }
}

/** Grafik terang: garis abu untuk asli, garis cerah untuk hasil. Bergerak mengikuti kekuatan warna. */
@Composable
fun Sebaran(d: Baca, kuat: Float, m: Modifier) = Canvas(m) {
    val w = size.width; val h = size.height
    fun jalur(f: (Int) -> Float, tutup: Boolean) = Path().apply { for (i in 0 until 48) { val x = w * i / 47f; val y = h - (h - 3 * density) * f(i); if (i == 0) moveTo(x, y) else lineTo(x, y) }; if (tutup) { lineTo(w, h); lineTo(0f, h); close() } }
    for (i in 1..3) drawLine(Color(0x12FFFFFF), Offset(w * i / 4, 0f), Offset(w * i / 4, h), density)
    val n = { i: Int -> d.asli[i] + (d.hasil[i] - d.asli[i]) * kuat }
    drawPath(jalur(n, true), Brush.verticalGradient(listOf(Color(0x66C79AE0), Color(0x08FFC4CC)))); drawPath(jalur({ d.asli[it] }, false), Color(0x66FFFFFF), style = Stroke(1.2f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 * density, 4 * density))))
    drawPath(jalur(n, false), Brush.horizontalGradient(listOf(Color(0xFFB48BE0), Color(0xFFFFC4CC), Color.White)), style = Stroke(1.8f * density, join = StrokeJoin.Round)); drawLine(Color(0x2EFFFFFF), Offset(0f, h), Offset(w, h), density)
}

/** Warna video: bagian atas sebelum, bagian bawah sesudah. */
@Composable
fun Palet(d: Baca, kuat: Float, m: Modifier) = Canvas(m) {
    val c = 4 * density; val w = (size.width - c * 5) / 6
    for (i in 0 until 6) { val x = i * (w + c); val p = Path().apply { addRoundRect(RoundRect(Rect(x, 0f, x + w, size.height), CornerRadius(8 * density))) }
        clipPath(p) { drawRect(d.warnaAsli[i], Offset(x, 0f), Size(w, size.height * .4f)); drawRect(lerp(d.warnaAsli[i], d.warnaHasil[i], kuat), Offset(x, size.height * .4f), Size(w, size.height)) } }
}

/** Tahap kerja, dari kiri ke kanan. */
@Composable
fun Tahapan(nama: List<String>, kini: Int, maju: () -> Float, m: Modifier) = Row(m) {
    nama.forEachIndexed { i, n -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            val p = center; val r = 9 * density; val g = r + 5 * density; val nyala = Brush.horizontalGradient(listOf(Color(0xFFFFC4CC), Color.White))
            if (i > 0) drawLine(if (i <= kini) Color(0xFFFFD9DF) else Color(0x2EFFFFFF), Offset(0f, p.y), Offset(p.x - g, p.y), 1.6f * density); if (i < nama.lastIndex) drawLine(if (i < kini) Color(0xFFFFD9DF) else Color(0x2EFFFFFF), Offset(p.x + g, p.y), Offset(size.width, p.y), 1.6f * density)
            if (i < kini) { drawCircle(Color.White, r, p); inset(p.x - 6 * density, p.y - 6 * density, size.width - p.x - 6 * density, size.height - p.y - 6 * density) { ikon(Ikon.CENTANG, Color(0xFF14161B)) } }
            else if (i == kini) { val d = .5f + .5f * sin(Cahaya.fase / .055f * 3f); drawCircle(Color(0xFFFFC4CC).copy(alpha = .10f + .16f * d), r + 5 * density, p); drawCircle(nyala, r, p, style = Stroke(2 * density)); drawCircle(Color.White, 3.2f * density, p) }
            else drawCircle(Color(0x44FFFFFF), r, p, style = Stroke(1.4f * density))
        }
        Text(n, color = if (i == kini) Teks else Redup, fontSize = 12.sp, fontWeight = if (i == kini) FontWeight.Medium else FontWeight.Normal, maxLines = 1)
    } }
}

/** Hasil yang pernah dibuat Vickith. Android mengizinkan aplikasi membaca filenya sendiri tanpa izin galeri. */
class Karya(val uri: Uri, val gambar: ImageBitmap, val video: Boolean, val ket: String)
object Riwayat {
    suspend fun baca(c: Context): List<Karya> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 29) return@withContext emptyList()
        runCatching {
            val semua = ArrayList<Triple<Uri, Boolean, LongArray>>()
            for (v in listOf(true, false)) { val k = if (v) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                c.contentResolver.query(k, arrayOf("_id", "date_added", "_size", "duration"), "relative_path LIKE ? AND owner_package_name = ?", arrayOf("%/Vickith/%", c.packageName), "date_added DESC")?.use { q -> var n = 0; while (q.moveToNext() && n++ < 8) semua.add(Triple(android.content.ContentUris.withAppendedId(k, q.getLong(0)), v, longArrayOf(q.getLong(1), q.getLong(2), q.getLong(3)))) } }
            semua.sortedByDescending { it.third[0] }.take(8).mapNotNull { (u, v, d) -> runCatching { Karya(u, c.contentResolver.loadThumbnail(u, android.util.Size(360, 360), null).asImageBitmap(), v, if (v) lama(d[2] * 1000) else ukuran(d[1])) }.getOrNull() }
        }.getOrDefault(emptyList())
    }
}
