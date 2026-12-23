package app.nexusstudio.vickith

import android.content.Context
import android.hardware.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlin.math.*

val Geist = FontFamily(Font(R.font.geist_light, FontWeight.Light), Font(R.font.geist_regular, FontWeight.Normal), Font(R.font.geist_medium, FontWeight.Medium), Font(R.font.geist_semibold, FontWeight.SemiBold))

/** Cahaya bersama semua panel: berjalan pelan dan mengikuti kemiringan HP. */
object Cahaya {
    var fase by mutableFloatStateOf(.18f); @Volatile var miringX = 0f; @Volatile var miringY = 0f
}

/** Tempat kamera memandang lubang hitam. Tiap layar punya sudutnya sendiri dan kamera terbang di antaranya. */
object Langit {
    @Volatile var x = 0f; @Volatile var y = 0f; @Volatile var jauh = 9f; @Volatile var redup = 1f; @Volatile var jam = 0f; @Volatile var gulung = 0f; @Volatile var lebar = 1f
    /** 0 = pembuka, 1 = santai, 2 = HP sedang mengolah video, 3 = istirahat. */
    @Volatile var hemat = 0
    /** Gambar pertama sudah keluar dari GPU (atau GPU-nya tidak bisa); film pembuka baru mulai sesudah itu. */
    @Volatile var siap = false
    var logo = floatArrayOf(-.449f, .975f, .117f); var nama = floatArrayOf(-.296f, .975f, .235f, .038f)
    fun sudut(l: Kerja.Layar) = when (l) {
        is Kerja.Layar.Dasbor -> floatArrayOf(.08f, .42f + gulung / lebar, 25f, .95f)
        is Kerja.Layar.Memuat -> floatArrayOf(0f, .16f, 17f, 1f)
        is Kerja.Layar.Atur -> floatArrayOf(.30f, .92f, 24f, .42f)
        is Kerja.Layar.Proses -> floatArrayOf(0f, .56f, 25f, .9f)
        is Kerja.Layar.Selesai -> floatArrayOf(.12f, .66f, 26f, .60f)
    }
    fun maju(g: Panggung, d: Float, l: Kerja.Layar) {
        val s = sudut(l); lebar = max(1f, g.ukuran.width)
        if (g.aktif) { x = s[0]; y = s[1]; jauh = s[2]; redup = s[3] }
        else { val k = 1 - exp(-d * 3.2f); x += (s[0] - x) * k; y += (s[1] - y) * (if (l is Kerja.Layar.Dasbor && abs(s[1] - y) < .25f) 1 - exp(-d * 18) else k); jauh += (s[2] - jauh) * k; redup += (s[3] - redup) * k }
    }
    /** Seluruh keadaan dunia untuk satu gambar. */
    fun saat(s: Dunia.Saat, g: Panggung) { val t = if (g.aktif) g.t else Panggung.AKHIR; Dunia.isi(s, t, if (g.aktif) g.jam else jam.coerceAtLeast(Panggung.AKHIR), logo, nama, floatArrayOf(x, y, jauh, redup), Panggung.halus(t, 4.95f, 7.6f), Cahaya.miringX, Cahaya.miringY)
    }
}

/** Menjalankan cahaya dan langit. Beristirahat setelah 90 detik tanpa sentuhan supaya baterai awet. */
@Composable
fun Denyut(g: Panggung, diam: Boolean, sentuh: () -> Long) {
    val c = LocalContext.current; val l = Kerja.layar
    DisposableEffect(diam) {
        val sm = c.getSystemService(Context.SENSOR_SERVICE) as? SensorManager; val s = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val d = object : SensorEventListener { override fun onAccuracyChanged(s: Sensor?, a: Int) {}; override fun onSensorChanged(e: SensorEvent) { Cahaya.miringX += (e.values[0] / 9.8f - Cahaya.miringX) * .12f; Cahaya.miringY += (e.values[1] / 9.8f - .7f - Cahaya.miringY) * .12f } }
        if (s != null && !diam) sm.registerListener(d, s, SensorManager.SENSOR_DELAY_UI); onDispose { sm?.unregisterListener(d) }
    }
    LaunchedEffect(l, g, diam) {
        val t0 = System.nanoTime(); var lalu = withFrameNanos { it }; var waktu = Cahaya.fase; var genap = false
        if (diam) { Langit.maju(g, 9f, l); Langit.hemat = 3; return@LaunchedEffect }
        while (true) withFrameNanos {
            val d = ((it - lalu) / 1e9f).coerceIn(0f, .05f); lalu = it; val lelah = l !is Kerja.Layar.Proses && !g.aktif && System.nanoTime() - max(t0, sentuh()) > 90_000_000_000
            Langit.hemat = if (g.aktif) 0 else if (lelah) 3 else if (l is Kerja.Layar.Proses) 2 else 1
            Langit.jam = if (g.aktif) g.jam else Langit.jam + d; Langit.maju(g, d, l)
            if (!lelah) { waktu += d * .055f; genap = !genap; if (genap) Cahaya.fase = waktu }
        }
    }
}

/** Kaca gelap dengan tepi perak; kilaunya berjalan di tepi atas dan bawah. [isi] kepekatan kaca. */
fun Modifier.kaca(jari: Dp = 20.dp, isi: Float = .72f, kuat: Float = 1f, baja: Boolean = false, geser: Float = 0f) = clip(RoundedCornerShape(jari)).drawWithContent {
    if (baja) drawRect(Brush.verticalGradient(listOf(Color(0xF0666A72), Color(0xF0484C53), Color(0xF03B3E45))))
    else { drawRect(Color(0xFF0F1116).copy(alpha = isi)); drawRect(Brush.verticalGradient(0f to Color(0x1CFFFFFF), .4f to Color(0x07FFFFFF), 1f to Color.Transparent)) }
    drawContent(); tepiPerak(jari.toPx(), kuat, geser)
}

fun DrawScope.tepiPerak(j: Float, kuat: Float, geser: Float) {
    val g = density * .55f; val at = Offset(g, g); val z = Size(size.width - 2 * g, size.height - 2 * g); val r = CornerRadius(j - g); val w = size.width; val h = size.height
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .26f * kuat), Color.White.copy(alpha = .09f * kuat), Color.White.copy(alpha = .17f * kuat))), at, z, r, style = Stroke(density))
    val f = Cahaya.fase + Cahaya.miringX * .55f + geser
    fun kilau(p: Float, y: Float, besar: Float, k: Float, warna: Color) {
        val x = (p - floor(p)) * 1.3f - .15f; val jr = max(w * besar, 40 * density); val c = Offset(w * x, y); val a = k * kuat
        drawRoundRect(Brush.radialGradient(0f to warna.copy(alpha = min(1f, a)), .35f to warna.copy(alpha = .5f * a), 1f to Color.Transparent, center = c, radius = jr), at, z, r, style = Stroke(density * 1.25f))
        drawRoundRect(Brush.radialGradient(0f to warna.copy(alpha = .16f * a), 1f to Color.Transparent, center = c, radius = jr * .8f), at, z, r, style = Stroke(density * 7))
    }
    kilau(f, 0f, .22f, .95f, Color.White); kilau(f + .46f, 0f, .15f, .6f, Color(0xFFFFD9DF)); kilau(-f + .30f, h, .20f, .85f, Color.White); kilau(-f + .72f, h, .13f, .5f, Color(0xFFFFD9DF))
}

/** Mengecil sedikit di bawah jari, jadi sentuhan langsung terasa. */
@Composable
fun Modifier.tekan(ya: () -> Unit): Modifier {
    val s = remember { MutableInteractionSource() }; val t by s.collectIsPressedAsState(); val z by androidx.compose.animation.core.animateFloatAsState(if (t) .97f else 1f, androidx.compose.animation.core.spring(.6f, 700f), label = "tekan")
    return graphicsLayer { scaleX = z; scaleY = z }.clickable(s, null, onClick = ya)
}

/** Pemandangan kecil untuk contoh: pucat bila [hidup] 0, kaya warna bila 1. */
fun DrawScope.pemandangan(hidup: Boolean, jam: Float) {
    val w = size.width; val h = size.height; fun k(a: Long, b: Long) = Color(if (hidup) a else b)
    drawRect(Brush.verticalGradient(listOf(k(0xFF27305E, 0xFF70747C), k(0xFFB2597A, 0xFF8B8B90), k(0xFFFFB184, 0xFFA3A19F)), 0f, h * .72f))
    val m = Offset(w * .66f, h * .50f); drawCircle(Brush.radialGradient(listOf(k(0xAAFFE3B5, 0x22FFFFFF), Color.Transparent), m, h * .55f), h * .55f, m); drawCircle(k(0xFFFFF0D2, 0xFFBDBBB8), h * .11f, m)
    fun bukit(y: Float, a: Float, f: Float, g: Float, c: Color) { val p = Path().apply { moveTo(0f, h); for (i in 0..24) { val x = i / 24f; lineTo(x * w, h * (y - a * sin(x * f + g) - a * .5f * sin(x * f * 2.3f + g * 1.7f))) }; lineTo(w, h); close() }; drawPath(p, c) }
    bukit(.70f, .11f, 5f, .6f + jam * .05f, k(0xFF7D3F68, 0xFF76777C)); bukit(.82f, .08f, 7f, 2f + jam * .10f, k(0xFF40264F, 0xFF5D5F65)); bukit(.94f, .06f, 9f, 4f + jam * .18f, k(0xFF1A1530, 0xFF46484E))
}

/** Contoh hidup tiap fitur. 0 warna, 1 getaran, 2 ukuran. */
@Composable
fun Peraga(n: Int, m: Modifier) = Canvas(m) {
    val jam = Cahaya.fase / .055f; val w = size.width; val h = size.height; val r = 12.dp.toPx(); val putih = Color(0xFFF2F3F6)
    when (n) {
        0 -> { val x = w * (.5f + .40f * sin(jam * .75f)); clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r))) }) { pemandangan(false, jam); clipRect(right = x) { pemandangan(true, jam) }
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .35f)), x - 26.dp.toPx(), x), Offset(x - 26.dp.toPx(), 0f), Size(26.dp.toPx(), h)); drawLine(Color.White, Offset(x, 0f), Offset(x, h), 1.6f.dp.toPx()) } }
        1 -> { // bingkai yang goyang lalu tenang, dengan jejak geraknya
            val u = (jam * .22f) % 1f; val g = if (u < .45f) 1f else (1 - (u - .45f) / .16f).coerceIn(0f, 1f); fun goyang(q: Float) = (sin(q * 31f) + .7f * sin(q * 47f + 1f)) * g
            val by = goyang(jam) * h * .035f; val bx = goyang(jam + 9f) * w * .02f; val z = Size(w * .74f, h * .60f); val o = Offset((w - z.width) / 2 + bx, h * .04f + by)
            for (i in 3 downTo 1) if (g > .05f) drawRoundRect(putih.copy(alpha = .16f * g / i), Offset(o.x - bx + goyang(jam - i * .05f + 9f) * w * .03f, o.y - by + goyang(jam - i * .05f) * h * .05f), z, CornerRadius(r), style = Stroke(density))
            rotate(goyang(jam + 4f) * 1.8f, Offset(w / 2, h * .34f)) { translate(o.x, o.y) { clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, z), CornerRadius(r))) }) { DrawScopeUkuran(z) { pemandangan(true, jam) } }; drawRoundRect(Color.White.copy(alpha = .5f + .5f * (1 - g)), size = z, cornerRadius = CornerRadius(r), style = Stroke(1.4f * density)) } }
            val p = Path(); for (i in 0..60) { val q = i / 60f; val s = jam - (1 - q) * 2.2f; val v = (s * .22f).let { it - floor(it) }; val gg = if (v < .45f) 1f else (1 - (v - .45f) / .16f).coerceIn(0f, 1f); val y = h * .86f + (sin(s * 31f) + .7f * sin(s * 47f + 1f)) * gg * h * .055f; if (i == 0) p.moveTo(0f, y) else p.lineTo(q * w, y) }
            drawPath(p, Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFC9D1), Color.White)), style = Stroke(1.8f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)); drawCircle(Color.White, 3 * density, Offset(w - 3 * density, h * .86f + by * 1.5f)) }
        else -> { // satu gambar, tiga ukuran, ketajaman tetap
            val u = .5f - .5f * cos(jam * .9f); val e = u * u * (3 - 2 * u); val a = h * 16 / 9f
            for (i in 0..2) { val s = 1f - i * .29f; val z = Size(a * s, h * s); drawRoundRect(Color.White.copy(alpha = .22f), Offset(w - z.width, h - z.height), z, CornerRadius(r * s), style = Stroke(density)) }
            val s = 1f - .58f * e; val z = Size(a * s, h * s); translate(w - z.width, h - z.height) { clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, z), CornerRadius(r * s))) }) { DrawScopeUkuran(z) { pemandangan(true, jam) } }; drawRoundRect(Color.White.copy(alpha = .8f), size = z, cornerRadius = CornerRadius(r * s), style = Stroke(1.3f * density)) } }
    }
}
private inline fun DrawScope.DrawScopeUkuran(z: Size, isi: DrawScope.() -> Unit) = inset(0f, 0f, size.width - z.width, size.height - z.height, isi)
