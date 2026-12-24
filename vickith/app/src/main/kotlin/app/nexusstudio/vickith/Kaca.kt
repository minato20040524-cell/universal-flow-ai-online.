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
    /** Seberapa keras HP baru saja digoyang, 0..1. */
    @Volatile var guncang = 0f
    /** Yang terakhir dibaca sensor. Latar mengejarnya dengan pegas tiap gambar, jadi langkah sensor tidak pernah terlihat. */
    @Volatile var tujuX = 0f; @Volatile var tujuY = 0f; @Volatile var hentak = 0f; @Volatile var dorongX = 0f; @Volatile var dorongY = 0f
}

/**
 * Tubuh latar: kemiringan ditarik pegas tanpa pantulan, goyangan mengayun lalu tenang sendiri.
 * Dihitung dalam langkah kecil yang tetap, jadi geraknya sama di 60, 90, maupun 30 gambar per detik.
 */
class Ayun {
    var x = 0f; private set; var y = 0f; private set; var ayunX = 0f; private set; var ayunY = 0f; private set; var guncang = 0f; private set
    private var vx = 0f; private var vy = 0f; private var ax = 0f; private var ay = 0f; private var sisa = 0f
    fun langkah(d: Float) {
        sisa += d.coerceIn(0f, .1f)
        while (sisa >= LANGKAH) { sisa -= LANGKAH; val t = LANGKAH
            vx += ((Cahaya.tujuX - x) * TARIK * TARIK - 2 * TARIK * vx) * t; x += vx * t; vy += ((Cahaya.tujuY - y) * TARIK * TARIK - 2 * TARIK * vy) * t; y += vy * t
            ax += (Cahaya.dorongX * 62f - ayunX * 95f - 5.4f * ax) * t; ayunX = (ayunX + ax * t).coerceIn(-1f, 1f); ay += (Cahaya.dorongY * 62f - ayunY * 95f - 5.4f * ay) * t; ayunY = (ayunY + ay * t).coerceIn(-1f, 1f)
            Cahaya.dorongX *= 1 - 9f * t; Cahaya.dorongY *= 1 - 9f * t; Cahaya.hentak *= 1 - 1.7f * t; guncang += (Cahaya.hentak - guncang) * 9f * t }
        Cahaya.miringX = x; Cahaya.miringY = y; Cahaya.guncang = guncang
    }
    private companion object { const val LANGKAH = 1 / 480f; const val TARIK = 21f }
}

/** Kamera yang memandang lukisan latar. Tiap layar punya sudutnya sendiri dan kamera meluncur di antaranya. */
object Langit {
    /** Geser mendatar, geser tegak, zoom, redup. */
    private val kini = floatArrayOf(0f, 0f, 1f, 1f); @Volatile var gulung = 0f; private var lebar = 1f
    /** 1 = santai, 2 = HP sedang mengolah video, 3 = istirahat. */
    @Volatile var hemat = 1
    /** Gambar pertama sudah keluar dari GPU (atau GPU-nya tidak bisa); film perpindahan menunggu ini. */
    @Volatile var siap = false
    /** Isi layar sudah digambar di atas latar yang jadi; baru sekarang film pembuka boleh memotretnya. */
    @Volatile var terlihat = false
    private val tuju = floatArrayOf(0f, 0f, 1f, 1f); @Volatile private var langsung = true; @Volatile private var berdetak = false; private val ayun = Ayun()
    // Jamnya milik utas latar: panel yang sesekali telat tidak ikut menahan latarnya.
    private var nanos = 0L; private var jam = 0f; private var angin = 0f
    /** Permata kerja di layar proses, dan tempatnya di layar (piksel). */
    @Volatile var tungku: Tungku? = null; @Volatile var wadah: Rect = Rect.Zero; @Volatile private var muncul = 0f; @Volatile private var penuh = 0f; @Volatile var maju = 0f
    fun sudut(l: Kerja.Layar) = when (l) {
        is Kerja.Layar.Dasbor -> floatArrayOf(0f, -.02f, 1f, 1f)
        is Kerja.Layar.Memuat -> floatArrayOf(0f, .03f, 1.24f, 1f)
        is Kerja.Layar.Atur -> floatArrayOf(.05f, .10f, 1.16f, .46f)
        is Kerja.Layar.Proses -> floatArrayOf(0f, .30f, 1.10f, .50f)
        is Kerja.Layar.Selesai -> floatArrayOf(-.04f, .12f, 1.12f, .60f)
    }
    fun maju(d: Float, l: Kerja.Layar, lebarLayar: Float) {
        lebar = max(1f, lebarLayar); sudut(l).copyInto(tuju); if (d > 1f) langsung = true
        val p = l is Kerja.Layar.Proses; muncul = (muncul + (if (p) d / .7f else -d / .3f)).coerceIn(0f, 1f); if (!p && muncul == 0f) { tungku = null; penuh = 0f }
        tungku?.let { t -> t.langkah(d, if (p) maju else 1f); Intip.gambar?.let { g -> t.hasil = g }; if (t.terpasang == Tungku.JUMLAH) penuh = min(1f, penuh + d / .4f) }
    }
    fun waktu(jalan: Boolean) { berdetak = jalan }
    /** Seluruh keadaan latar untuk satu gambar. Dihitung untuk detak layar yang sedang digambar, jadi latar dan panel bergerak dalam langkah yang sama. */
    fun saat(s: Saat, ns: Long, w: Int, h: Int) {
        val d = if (nanos == 0L || !berdetak) 0f else ((ns - nanos) / 1e9f).coerceIn(0f, .067f); nanos = ns; ayun.langkah(d); jam += d; angin += d * (1f + 6f * ayun.guncang)
        val k = if (langsung) 1f else 1 - exp(-d * 3.2f); langsung = false; for (i in 0..3) kini[i] += (tuju[i] - kini[i]) * k; val e = muncul * muncul * (3 - 2 * muncul)
        s.bingkai[0] = kini[0] + .006f * sin(jam * .23f); s.bingkai[1] = kini[1] - gulung / lebar * .16f + .008f * sin(jam * .31f); s.bingkai[2] = kini[2] * (1 + .012f * sin(jam * .19f)); s.redup = kini[3]
        s.jam = jam; s.angin = angin; s.guncang = ayun.guncang; s.miring[0] = ayun.x * .085f + ayun.ayunX * .050f; s.miring[1] = ayun.y * .085f + ayun.ayunY * .040f; s.opasitas = Selera.opasitas; s.terang = Selera.cahaya
        s.tungku = tungku; s.muncul = e; s.maju = maju; s.penuh = penuh; val t = tungku ?: return; val r = wadah; if (r.width < 8 || r.height < 8) { s.kotak[2] = 0f; return }
        // Bingkai hasil di bawah, permatanya melayang di depan tepi atasnya.
        val rapat = w / 400f; val z = min(r.width * .36f, r.height * .26f); val rasio = t.asli.width / t.asli.height.toFloat(); val ruang = r.height - z * .92f - 10 * rapat; val lb = min(r.width - 44 * rapat, ruang * rasio); val tg = lb / rasio
        val atas = r.top + z * .92f + (ruang - tg) * .45f; s.kotak[0] = r.center.x - lb / 2; s.kotak[1] = atas + 26 * rapat * (1 - e); s.kotak[2] = lb; s.kotak[3] = tg
        s.permata[0] = r.center.x + (ayun.x * 26 + ayun.ayunX * 22) * rapat; s.permata[1] = atas - z * .20f + sin(jam * 1.1f) * 4 * rapat + (ayun.y * 18 + ayun.ayunY * 16) * rapat; s.permata[2] = z; s.permata[3] = 7 * rapat
    }
}

/** Menjalankan cahaya, kemiringan, dan latar. Beristirahat setelah 10 menit tanpa sentuhan supaya baterai awet; hitungannya mulai lagi setiap aplikasi tampil. */
@Composable
fun Denyut(diam: Boolean, lebar: () -> Float, sentuh: () -> Long) {
    val c = LocalContext.current; val l = Kerja.layar; val ikut = Selera.ikut
    DisposableEffect(diam, ikut) {
        val sm = c.getSystemService(Context.SENSOR_SERVICE) as? SensorManager; val gyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE); val berat = if (gyro == null) sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null; val goyang = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        // Sensor dibaca di utasnya sendiri, 100 kali per detik, tidak menunggu panel.
        val u = android.os.HandlerThread("sensor").apply { start() }; val h = android.os.Handler(u.looper); val d = Kemudi(); if (!diam && ikut) for (s in setOfNotNull(gyro, berat, goyang)) sm?.registerListener(d, s, 10_000, h); if (!ikut || diam) { Cahaya.tujuX = 0f; Cahaya.tujuY = 0f; Cahaya.hentak = 0f }
        onDispose { sm?.unregisterListener(d); u.quitSafely() }
    }
    LaunchedEffect(l, diam) {
        val t0 = System.nanoTime(); var lalu = withFrameNanos { it }; var waktu = Cahaya.fase
        if (l is Kerja.Layar.Proses && Langit.tungku?.asli !== l.s.contoh) { Langit.maju = 0f; Langit.tungku = Tungku(l.s.contoh!!, l.s.hasil(Kerja.hd)) }
        if (diam) { Langit.maju(9f, l, lebar()); Langit.hemat = 3; return@LaunchedEffect }
        while (true) withFrameNanos {
            val d = ((it - lalu) / 1e9f).coerceIn(0f, .05f); lalu = it
            // Di balik film perpindahan semuanya diam di tempat, lalu lanjut persis dari gambar yang sama.
            if (Lipat.menutup && Langit.siap) { Langit.waktu(false); return@withFrameNanos }
            val lelah = l !is Kerja.Layar.Proses && System.nanoTime() - max(t0, max(sentuh(), Kerja.bangun)) > 600_000_000_000
            Langit.hemat = if (lelah) 3 else if (l is Kerja.Layar.Proses) 2 else 1
            if (!lelah) { waktu += d * .055f; Cahaya.fase = waktu }
            Langit.waktu(!lelah); Langit.maju(d, l, lebar())
        }
    }
}

/** Menerjemahkan gerakan HP menjadi kemiringan (-1..1) yang selalu kembali ke tengah dengan lembut, dan goyangan menjadi [Cahaya.hentak] dan dorongan. */
class Kemudi : SensorEventListener {
    private var x = 0f; private var y = 0f; private var lalu = 0L; private var tx = 0f; private var ty = 0f; private var ada = false; private val pelan = FloatArray(3); private var mula = false; private var beratAda = false
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    override fun onSensorChanged(e: SensorEvent) { when (e.sensor.type) { Sensor.TYPE_GYROSCOPE -> { ada = true; putar(e.values[0], e.values[1], e.timestamp) }; Sensor.TYPE_GRAVITY -> { beratAda = true; berat(e.values[0], e.values[1]) }; Sensor.TYPE_ACCELEROMETER -> { goyang(e.values[0], e.values[1], e.values[2]); if (!ada && !beratAda) berat(pelan[0], pelan[1]) } } }
    /** Kecepatan putar (radian per detik) dari giroskop. */
    fun putar(vx: Float, vy: Float, ns: Long) {
        val d = if (lalu == 0L) 0f else ((ns - lalu) / 1e9f).coerceIn(0f, .05f); lalu = ns; val pegas = exp(-d * .85f)
        x = ((x + vy * d * 2.1f) * pegas).coerceIn(-1f, 1f); y = ((y + vx * d * 2.1f) * pegas).coerceIn(-1f, 1f); kirim()
    }
    /** Tanpa giroskop: arah gravitasi, dengan posisi pegang yang biasa sebagai titik tengahnya. */
    fun berat(gx: Float, gy: Float) { if (!mula) { mula = true; tx = gx; ty = gy }; tx += (gx - tx) * .008f; ty += (gy - ty) * .008f; x = (-(gx - tx) / 4.2f).coerceIn(-1f, 1f); y = (-(gy - ty) / 4.2f).coerceIn(-1f, 1f); kirim() }
    fun goyang(ax: Float, ay: Float, az: Float) {
        val a = floatArrayOf(ax, ay, az); if (pelan.all { it == 0f }) a.copyInto(pelan); var s = 0f; for (i in 0..2) { pelan[i] += (a[i] - pelan[i]) * .10f; s += (a[i] - pelan[i]).pow(2) }
        val k = ((sqrt(s) - 5f) / 13f).coerceIn(0f, 1f); if (k > Cahaya.hentak) Cahaya.hentak = k
        if (s > 2.2f) { Cahaya.dorongX = (Cahaya.dorongX - (a[0] - pelan[0]) * .012f).coerceIn(-1f, 1f); Cahaya.dorongY = (Cahaya.dorongY + (a[1] - pelan[1]) * .012f).coerceIn(-1f, 1f) }
    }
    private fun kirim() { Cahaya.tujuX = x; Cahaya.tujuY = y }
}

/** Kaca gelap dengan tepi perak; kilaunya berjalan di tepi atas dan bawah. [isi] kepekatan kaca. */
fun Modifier.kaca(jari: Dp = 20.dp, isi: Float = .86f, kuat: Float = 1f, baja: Boolean = false, geser: Float = 0f) = clip(RoundedCornerShape(jari)).drawWithCache {
    val dasar = Color(0xFF0F1116).copy(alpha = isi); val lapis = if (baja) Brush.verticalGradient(listOf(Color(0xF0666A72), Color(0xF0484C53), Color(0xF03B3E45))) else Brush.verticalGradient(0f to Color(0x1CFFFFFF), .4f to Color(0x07FFFFFF), 1f to Color.Transparent)
    val tepi = TepiPerak(size, density, jari.toPx(), kuat, geser)
    onDrawWithContent { if (!baja) drawRect(dasar); drawRect(lapis); drawContent(); with(tepi) { gambar() } }
}
fun Modifier.tepiPerak(jari: Dp, kuat: Float, geser: Float) = drawWithCache { val tepi = TepiPerak(size, density, jari.toPx(), kuat, geser); onDrawWithContent { drawContent(); with(tepi) { gambar() } } }

/** Kuasnya dibuat sekali per ukuran; tiap gambar kanvasnya yang digeser. Membuat kuas baru di setiap gambar membebani semua panel sekaligus. */
private class TepiPerak(size: Size, density: Float, j: Float, private val kuat: Float, private val geser: Float) {
    private val g = density * .55f; private val z = Size(max(0f, size.width - 2 * g), max(0f, size.height - 2 * g)); private val r = CornerRadius(max(0f, j - g)); private val w = size.width; private val h = size.height
    private val garis = Stroke(density); private val tebal = Stroke(density * 1.25f); private val dasar = Brush.verticalGradient(listOf(Color.White.copy(alpha = .26f * kuat), Color.White.copy(alpha = .09f * kuat), Color.White.copy(alpha = .17f * kuat)))
    private inner class Kilau(besar: Float, k: Float, warna: Color, val y: Float) { val jr = max(w * besar, 40 * g / .55f); val a = k * kuat
        // Satu goresan lebar per kilau; goresan kedua hampir tak terlihat tetapi menggandakan kerja GPU.
        val kuas = Brush.radialGradient(0f to warna.copy(alpha = min(1f, a)), .35f to warna.copy(alpha = .5f * a), 1f to Color.Transparent, center = Offset.Zero, radius = jr) }
    private val kilau = arrayOf(Kilau(.22f, .95f, Color.White, 0f), Kilau(.15f, .6f, Color(0xFFFFD9DF), 0f), Kilau(.20f, .85f, Color.White, h), Kilau(.13f, .5f, Color(0xFFFFD9DF), h))
    fun DrawScope.gambar() {
        drawRoundRect(dasar, Offset(g, g), z, r, style = garis); val f = Cahaya.fase + Cahaya.miringX * .55f + geser
        for (i in 0..3) { val n = kilau[i]; val p = when (i) { 0 -> f; 1 -> f + .46f; 2 -> -f + .30f; else -> -f + .72f }; val x = w * ((p - floor(p)) * 1.3f - .15f)
            if (x + n.jr > 0 && x - n.jr < w) translate(x, n.y) { drawRoundRect(n.kuas, Offset(g - x, g - n.y), z, r, style = tebal) } }
    }
}

/** Mengecil sedikit di bawah jari, jadi sentuhan langsung terasa. */
@Composable
fun Modifier.tekan(ya: () -> Unit): Modifier {
    val s = remember { MutableInteractionSource() }; val t by s.collectIsPressedAsState(); val z by androidx.compose.animation.core.animateFloatAsState(if (t) .97f else 1f, androidx.compose.animation.core.spring(.6f, 700f), label = "tekan")
    return graphicsLayer { scaleX = z; scaleY = z }.clickable(s, null, onClick = ya)
}

/** Pemandangan kecil untuk contoh. Dilukis sekali ke gambar, jadi menggerakkannya hampir tanpa biaya. */
/** Gambar contoh dilukis sekali di utas belakang; sebelum siap, layar tetap jalan tanpa menunggunya. */
object Contoh {
    var hidup by mutableStateOf<ImageBitmap?>(null); private set
    var pucat by mutableStateOf<ImageBitmap?>(null); private set
    var kasar by mutableStateOf<ImageBitmap?>(null); private set
    private var mulai = false
    fun siapkan() {
        if (mulai) return; mulai = true
        kotlin.concurrent.thread(name = "contoh", priority = Thread.NORM_PRIORITY - 1) { val h = lukis(true); val p = lukis(false); val k = android.graphics.Bitmap.createScaledBitmap(h.asAndroidBitmap(), 64, 36, true).asImageBitmap(); hidup = h; pucat = p; kasar = k }
    }
    private fun lukis(hidup: Boolean): ImageBitmap { val b = ImageBitmap(640, 360); CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(b), Size(640f, 360f)) { lukisPemandangan(hidup) }; return b } }
fun DrawScope.pemandangan(hidup: Boolean) {
    val r = size.width / size.height; val w = if (r > 640 / 360f) 640 else (360 * r).toInt(); val h = if (r > 640 / 360f) (640 / r).toInt() else 360
    drawImage((if (hidup) Contoh.hidup else Contoh.pucat) ?: return, IntOffset((640 - w) / 2, (360 - h) / 2), IntSize(w, h), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
}
private fun DrawScope.lukisPemandangan(hidup: Boolean) {
    val w = size.width; val h = size.height; val air = h * .70f
    fun k(a: Long, b: Long) = Color(if (hidup) a else b)
    drawRect(Brush.verticalGradient(0f to k(0xFF1E2A5C, 0xFF6C7078), .38f to k(0xFF7A4A86, 0xFF7F8086), .72f to k(0xFFE8847F, 0xFF989796), 1f to k(0xFFFFC58C, 0xFFA8A6A3), startY = 0f, endY = air))
    val m = Offset(w * .62f, h * .50f); drawCircle(Brush.radialGradient(listOf(k(0xCCFFE3B5, 0x26FFFFFF), k(0x33FFB98C, 0x08FFFFFF), Color.Transparent), m, h * .62f), h * .62f, m); drawCircle(k(0xFFFFF3DC, 0xFFC0BEBA), h * .085f, m)
    val r = java.util.Random(5); if (hidup) repeat(26) { drawCircle(Color.White.copy(alpha = .15f + .5f * r.nextFloat()), .5f + r.nextFloat(), Offset(r.nextFloat() * w, r.nextFloat() * h * .28f)) }
    fun awan(y: Float, x0: Float, p: Float, c: Color) { for (i in 0..5) drawOval(c, Offset(w * (x0 + p * i / 6), h * (y - .012f * sin(i * 1.7f))), Size(w * p * .42f, h * .022f)) }
    awan(.24f, .08f, .30f, k(0x66FFB4A2, 0x22FFFFFF)); awan(.31f, .52f, .38f, k(0x59FFC9A8, 0x1CFFFFFF)); awan(.17f, .66f, .22f, k(0x40F39BA5, 0x18FFFFFF))
    fun gunung(dasar: Float, a: Float, f: Float, g: Float, c: Color, d: Color) { val p = Path().apply { moveTo(0f, air); for (i in 0..80) { val x = i / 80f; lineTo(x * w, h * (dasar - a * (.55f * abs(sin(x * f + g)) + .28f * abs(sin(x * f * 2.7f + g * 2)) + .10f * sin(x * f * 9f + g)))) }; lineTo(w, air); close() }; drawPath(p, Brush.verticalGradient(listOf(c, d), h * (dasar - a), air)) }
    gunung(.66f, .26f, 3.1f, .4f, k(0xFF8E5C93, 0xFF83858B), k(0xFFE59A92, 0xFF97979A)); gunung(.69f, .20f, 4.3f, 1.9f, k(0xFF5B3A73, 0xFF6F7177), k(0xFFB26A86, 0xFF85868B)); gunung(.71f, .13f, 5.6f, 3.4f, k(0xFF33244F, 0xFF595B61), k(0xFF5F3A66, 0xFF6A6B71))
    drawRect(Brush.verticalGradient(listOf(k(0xFFE79A86, 0xFF96959A), k(0xFF7C4A7A, 0xFF74757B), k(0xFF241C40, 0xFF505258)), air, h), Offset(0f, air), Size(w, h - air))
    for (i in 0 until 26) { val y = air + (h - air) * (i / 26f).pow(1.3f); val l = w * (.05f + .16f * i / 26f) * (.5f + r.nextFloat()); drawLine(k(0xFFFFE0B4, 0xFFB4B2B0).copy(alpha = .60f * (1 - i / 30f)), Offset(m.x - l / 2 + (r.nextFloat() - .5f) * 14, y), Offset(m.x + l / 2, y), 1.6f + i * .06f, StrokeCap.Round) }
    val t = Path().apply { moveTo(0f, h); lineTo(0f, h * .80f); quadraticTo(w * .12f, h * .80f, w * .26f, h * .90f); quadraticTo(w * .36f, h * .97f, w * .46f, h); close() }; drawPath(t, k(0xFF120E24, 0xFF3F4147))
    for ((x, s) in listOf(.035f to 1f, .085f to 1.35f, .135f to .9f, .18f to .7f)) { val y = h * (.82f + x * .35f); val z = h * .20f * s; for (n in 0..3) drawPath(Path().apply { val a = y - z + z * n * .22f; val b = z * (.10f + .055f * n); moveTo(w * x, a); lineTo(w * x + b, a + z * .34f); lineTo(w * x - b, a + z * .34f); close() }, k(0xFF0E0B1D, 0xFF3A3C42)) }
}

/** Contoh hidup tiap fitur. 0 warna, 1 getaran, 2 ukuran, 3 HD, 4 gerak 60 fps. */
@Composable
fun Peraga(n: Int, m: Modifier) = Canvas(m) {
    val jam = Cahaya.fase / .055f; val w = size.width; val h = size.height; val r = 12.dp.toPx(); val putih = Color(0xFFF2F3F6)
    when (n) {
        0 -> { val x = w * (.5f + .40f * sin(jam * .75f)); clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r))) }) { pemandangan(false); clipRect(right = x) { pemandangan(true) }
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .35f)), x - 26.dp.toPx(), x), Offset(x - 26.dp.toPx(), 0f), Size(26.dp.toPx(), h)); drawLine(Color.White, Offset(x, 0f), Offset(x, h), 1.6f.dp.toPx()) } }
        1 -> { // bingkai yang goyang lalu tenang, dengan jejak geraknya
            val u = (jam * .22f) % 1f; val g = if (u < .45f) 1f else (1 - (u - .45f) / .16f).coerceIn(0f, 1f); fun goyang(q: Float) = (sin(q * 31f) + .7f * sin(q * 47f + 1f)) * g
            val by = goyang(jam) * h * .035f; val bx = goyang(jam + 9f) * w * .02f; val z = Size(w * .74f, h * .60f); val o = Offset((w - z.width) / 2 + bx, h * .04f + by)
            for (i in 3 downTo 1) if (g > .05f) drawRoundRect(putih.copy(alpha = .16f * g / i), Offset(o.x - bx + goyang(jam - i * .05f + 9f) * w * .03f, o.y - by + goyang(jam - i * .05f) * h * .05f), z, CornerRadius(r), style = Stroke(density))
            rotate(goyang(jam + 4f) * 1.8f, Offset(w / 2, h * .34f)) { translate(o.x, o.y) { clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, z), CornerRadius(r))) }) { DrawScopeUkuran(z) { pemandangan(true) } }; drawRoundRect(Color.White.copy(alpha = .5f + .5f * (1 - g)), size = z, cornerRadius = CornerRadius(r), style = Stroke(1.4f * density)) } }
            val p = Path(); for (i in 0..60) { val q = i / 60f; val s = jam - (1 - q) * 2.2f; val v = (s * .22f).let { it - floor(it) }; val gg = if (v < .45f) 1f else (1 - (v - .45f) / .16f).coerceIn(0f, 1f); val y = h * .86f + (sin(s * 31f) + .7f * sin(s * 47f + 1f)) * gg * h * .055f; if (i == 0) p.moveTo(0f, y) else p.lineTo(q * w, y) }
            drawPath(p, Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFC9D1), Color.White)), style = Stroke(1.8f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)); drawCircle(Color.White, 3 * density, Offset(w - 3 * density, h * .86f + by * 1.5f)) }
        3 -> { // kiri kasar, kanan tajam, dengan lensa yang menyapu
            val bulat = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r))) }; val p = Offset(w * (.5f + .30f * sin(jam * .8f)), h * (.50f + .16f * sin(jam * 1.27f))); val j = h * .36f
            clipPath(bulat) { Contoh.kasar?.let { drawImage(it, dstSize = IntSize(w.roundToInt(), h.roundToInt()), filterQuality = FilterQuality.Low) }; clipPath(Path().apply { addOval(Rect(p, j)) }) { withTransform({ scale(1.35f, 1.35f, p) }) { pemandangan(true) } } }
            drawCircle(Brush.sweepGradient(listOf(Color.White, Color(0xFFFFC4CC), Color(0x88FFFFFF), Color.White), p), j, p, style = Stroke(1.8f * density)); drawCircle(Color(0x2EFFC4CC), j + 3 * density, p, style = Stroke(4 * density)) }
        4 -> { // benda yang sama: sedikit gambar di atas, banyak gambar di bawah
            fun jalur(y: Float, n: Int, k: Color, tebal: Float) { val f = jam * .42f; val q = floor(f * n) / n; fun x(v: Float) = w * (.5f + .40f * sin(v * 2 * PI.toFloat()))
                val z = h * .15f; drawLine(Color(0x24FFFFFF), Offset(w * .06f, y), Offset(w * .94f, y), density)
                for (i in 5 downTo 1) drawCircle(k.copy(alpha = .30f * (1 - i / 6f) * tebal), z, Offset(x(q - i / n.toFloat()), y)); val p = Offset(x(q), y); drawCircle(Brush.radialGradient(listOf(Color.White, k), p - Offset(z * .3f, z * .3f), z * 1.4f), z, p) }
            jalur(h * .27f, 9, Color(0xFF8D919B), .8f); jalur(h * .73f, 72, Color(0xFFFFC4CC), 1f) }
        else -> { // satu gambar, tiga ukuran, ketajaman tetap
            val u = .5f - .5f * cos(jam * .9f); val e = u * u * (3 - 2 * u); val a = h * 16 / 9f
            for (i in 0..2) { val s = 1f - i * .29f; val z = Size(a * s, h * s); drawRoundRect(Color.White.copy(alpha = .22f), Offset(w - z.width, h - z.height), z, CornerRadius(r * s), style = Stroke(density)) }
            val s = 1f - .58f * e; val z = Size(a * s, h * s); translate(w - z.width, h - z.height) { clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, z), CornerRadius(r * s))) }) { DrawScopeUkuran(z) { pemandangan(true) } }; drawRoundRect(Color.White.copy(alpha = .8f), size = z, cornerRadius = CornerRadius(r * s), style = Stroke(1.3f * density)) } }
    }
}
private inline fun DrawScope.DrawScopeUkuran(z: Size, isi: DrawScope.() -> Unit) = inset(0f, 0f, size.width - z.width, size.height - z.height, isi)
