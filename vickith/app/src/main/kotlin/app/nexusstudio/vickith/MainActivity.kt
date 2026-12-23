package app.nexusstudio.vickith

import android.Manifest
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.WindowManager
import android.widget.VideoView
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import java.util.Locale
import kotlin.math.*

const val VELKITH = "app.nexusstudio.nexus_studio"
private val Teks = Color(0xFFF4F4F6); private val Redup = Color(0xFFB4B5BA); private val Kartu = Color(0xFF15171B); private val Kartu2 = Color(0xFF1E2126); private val Mawar = Color(0xFFE3BBC4)

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        val masuk = b == null && terima(intent)
        val uji = BuildConfig.DEBUG.let { if (it && intent.hasExtra("beku")) intent.getFloatExtra("beku", 0f) else null }
        val diam = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        setContent { MaterialTheme(darkColorScheme(primary = Mawar, onPrimary = Color(0xFF2A1A1F), background = Color(0xFF0A0B0E), surface = Kartu, onSurface = Teks, onBackground = Teks)) { Surface(color = Color(0xFF0A0B0E)) { Aplikasi(pembuka = uji != null || (b == null && !masuk && !diam), beku = uji) } } }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); terima(i) }

    @Suppress("DEPRECATION")
    private fun terima(i: Intent?): Boolean {
        if (i?.action != Intent.ACTION_SEND) return false
        val u = (if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableExtra(Intent.EXTRA_STREAM)) ?: return false
        // Hanya file yang benar-benar diserahkan aplikasi lain, bukan jalur mentah atau file kami sendiri.
        if (u.scheme != "content" || u.authority?.startsWith(packageName) == true) return false
        Kerja.buka(applicationContext, u, i.getBooleanExtra("dari_velkith", false)); return true
    }
}

private fun mb(b: Long) = if (b <= 0) "-" else if (b >= 100_000_000) "${b / 1_000_000} MB" else String.format(Locale("id"), "%.1f MB", b / 1e6)

@Composable
private fun Aplikasi(pembuka: Boolean, beku: Float?) {
    val c = LocalContext.current; var tirai by remember { mutableStateOf(pembuka) }; var tampil by remember { mutableStateOf(!pembuka || (beku ?: 0f) >= Pembuka.BUKA) }
    var logo by remember { mutableStateOf<Rect?>(null) }; var nama by remember { mutableStateOf<Rect?>(null) }; val l = Kerja.layar
    BackHandler(l !is Kerja.Layar.Dasbor && l !is Kerja.Layar.Proses) { Kerja.layar = Kerja.Layar.Dasbor }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0xFF14171D), .4f to Color(0xFF0C0E12), 1f to Color(0xFF08090B)))) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(20.dp, 14.dp).height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                Tanda(46.dp, Modifier.onGloballyPositioned { logo = it.boundsInRoot() }.alpha(if (tirai) 0f else 1f))
                Spacer(Modifier.width(14.dp)); Nama(15.dp, Modifier.onGloballyPositioned { nama = it.boundsInRoot() }.alpha(if (tirai) 0f else 1f).semantics { contentDescription = "Vickith" })
                Spacer(Modifier.weight(1f)); if (l is Kerja.Layar.Atur || l is Kerja.Layar.Selesai) TextButton({ Kerja.layar = Kerja.Layar.Dasbor }) { Text("Tutup", color = Redup) }
            }
            AnimatedContent(l, Modifier.weight(1f), transitionSpec = { (fadeIn(tween(260, 60)) + slideInVertically(tween(380, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) { it / 14 }) togetherWith fadeOut(tween(120)) }, contentKey = { it::class }, label = "layar") { s ->
                when (s) {
                    Kerja.Layar.Dasbor -> Dasbor(tampil, beku != null)
                    Kerja.Layar.Memuat -> Box(Modifier.fillMaxSize(), Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(color = Mawar); Spacer(Modifier.height(18.dp)); Text("Mempelajari warna dan cahaya…", color = Redup) } }
                    is Kerja.Layar.Atur -> Atur(s.s)
                    is Kerja.Layar.Proses -> Proses(s.s)
                    is Kerja.Layar.Selesai -> Selesai(s)
                }
            }
        }
        Kerja.galat?.let { g -> Row(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF3A2226)).clickable { Kerja.galat = null }.padding(18.dp, 14.dp)) { Text(g, color = Color(0xFFFFDDE3)) } }
        if (tirai) PembukaLayar(logo, nama, beku, { tampil = true }) { tirai = false }
    }
    val a = c as? ComponentActivity
    LaunchedEffect(l is Kerja.Layar.Proses) { if (l is Kerja.Layar.Proses) a?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else a?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
}

/** Isi muncul berurutan dari bawah. */
@Composable
private fun Muncul(i: Int, tampil: Boolean, langsung: Boolean, isi: @Composable () -> Unit) {
    val f by animateFloatAsState(if (tampil) 1f else 0f, if (langsung) snap() else tween(620, 520 + i * 70, CubicBezierEasing(.16f, 1f, .3f, 1f)), label = "muncul")
    Box(Modifier.graphicsLayer { alpha = f; translationY = (1 - f) * 46 * density }) { isi() }
}

@Composable
private fun Dasbor(tampil: Boolean, langsung: Boolean) {
    val c = LocalContext.current; val pilih = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) Kerja.buka(c.applicationContext, u, false) }
    val velkith = remember { runCatching { c.packageManager.getPackageInfo(VELKITH, 0) }.isSuccess }
    val napas by rememberInfiniteTransition(label = "napas").animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "n")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(4.dp))
        Muncul(0, tampil, langsung) { Text("Buat videomu\ntampil mewah", color = Teks, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold) }
        Muncul(1, tampil, langsung) {
            Box(Modifier.fillMaxWidth().height(268.dp).clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(Color(0xFF2A2E36), Color(0xFF14161B), Color(0xFF1D171B)))).border(1.dp, Brush.linearGradient(listOf(Color(0x80FFFFFF), Color(0x10FFFFFF), Color(0x66D9AEB8))), RoundedCornerShape(30.dp)).clickable { pilih.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }) {
                Canvas(Modifier.matchParentSize()) { // bilah kaca dan permata yang melayang pelan
                    val a = sin(napas * 2 * PI.toFloat()); val s = size.width * .92f; val naik = a * 6.dp.toPx()
                    withTransform({ translate(size.width * .30f, -size.height * .12f + naik); scale(s, s, Offset.Zero) }) { with(Logo) { for (q in listOf(vKiri, vKanan, kAtas, kBawah)) { bilah(q, .055f); drawPath(jalur(q.titik), Color.White.copy(alpha = .10f), style = Stroke(1.2f / s)) } } }
                    val g = Offset(size.width * .76f, size.height * .30f - a * 5.dp.toPx()); drawCircle(Brush.radialGradient(listOf(Logo.mawar.copy(alpha = .30f + .08f * a), Color.Transparent), g, size.width * .34f), size.width * .34f, g)
                    val z = size.width * .30f; withTransform({ translate(g.x - .5f * z, g.y - .13f * z); scale(z, z, Offset.Zero); scale(max(.10f, abs(cos(napas * 2 * PI.toFloat()))), 1f, Offset(.5f, .13f)) }) { with(Logo) { batu() } }
                }
                Column(Modifier.align(Alignment.BottomStart).padding(22.dp)) {
                    Text("Pilih video atau foto", color = Teks, fontSize = 22.sp, fontWeight = FontWeight.SemiBold); Text("Warna, getaran, dan ukuran diatur otomatis", color = Redup, fontSize = 15.sp); Spacer(Modifier.height(16.dp))
                    Text("Buka galeri", Modifier.clip(CircleShape).background(Brush.horizontalGradient(listOf(Color.White, Color(0xFFDFE3EA)))).padding(24.dp, 13.dp), color = Color(0xFF14161B), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                }
            }
        }
        listOf(Triple("Warna Cerdas", "Menyesuaikan cahaya, kabut, senja, dan warna kulit", 0), Triple("Redam Getaran", "Kamera goyang jadi mulus, mati sendiri jika tak perlu", 1), Triple("Perkecil Tanpa Pecah", "Pas untuk WhatsApp, Facebook, TikTok, dan YouTube", 2)).forEachIndexed { i, (a, b, n) ->
            Muncul(2 + i, tampil, langsung) { Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Kartu).border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(22.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Lambang(n); Spacer(Modifier.width(16.dp)); Column { Text(a, color = Teks, fontSize = 17.sp, fontWeight = FontWeight.Medium); Text(b, color = Redup, fontSize = 14.sp, lineHeight = 19.sp) } } }
        }
        Muncul(5, tampil, langsung) { Text(if (velkith) "Terhubung dengan Velkith. Semua diproses di HP ini." else "Semua diproses di HP ini, tanpa internet.", Modifier.fillMaxWidth().padding(4.dp, 6.dp, 4.dp, 24.dp), color = Redup, fontSize = 14.sp) }
    }
}

@Composable
private fun Lambang(n: Int) = Canvas(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Kartu2)) {
    val g = Brush.linearGradient(listOf(Color.White, Color(0xFF8F96A3))); val w = size.width; val s = Stroke(w * .055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (n) {
        0 -> { val z = w * 1.25f; withTransform({ translate(w / 2 - .5f * z, w * .27f); scale(z, z, Offset.Zero) }) { with(Logo) { batu() } } }
        1 -> { val a = Path(); val b = Path(); for (i in 0..20) { val x = w * (.22f + .56f * i / 20); val y = w * .36f + sin(i * 1.55f) * w * .07f; if (i == 0) a.moveTo(x, y) else a.lineTo(x, y); val v = w * .66f - sin(i / 20f * PI.toFloat()) * w * .08f; if (i == 0) b.moveTo(x, v) else b.lineTo(x, v) }; drawPath(a, Color(0xFF7D828D), style = s); drawPath(b, g, style = s) }
        else -> { drawRoundRect(Color(0xFF7D828D), Offset(w * .22f, w * .22f), Size(w * .56f, w * .56f), CornerRadius(w * .08f), style = Stroke(w * .035f)); drawRoundRect(g, Offset(w * .22f, w * .48f), Size(w * .30f, w * .30f), CornerRadius(w * .06f)) }
    }
}

@Composable
private fun Tombol(t: String, m: Modifier = Modifier, utama: Boolean = true, ya: () -> Unit) = Box(m.fillMaxWidth().height(56.dp).clip(CircleShape).background(if (utama) Brush.horizontalGradient(listOf(Color.White, Color(0xFFDDE1E9))) else SolidColor(Kartu2)).clickable(onClick = ya), Alignment.Center) { Text(t, color = if (utama) Color(0xFF14161B) else Teks, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }

@Composable
private fun Banding(s: Sumber, kuat: Float, m: Modifier) {
    val a = remember(s) { s.contoh!!.asImageBitmap() }; val b = remember(s) { s.hasilContoh!!.asImageBitmap() }; var x by remember(s) { mutableFloatStateOf(.5f) }
    Canvas(m.aspectRatio(a.width / a.height.toFloat(), matchHeightConstraintsFirst = true).clip(RoundedCornerShape(24.dp)).semantics { contentDescription = "Perbandingan sebelum dan sesudah" }
        .pointerInput(s) { detectHorizontalDragGestures { p, _ -> p.consume(); x = (p.position.x / size.width).coerceIn(0f, 1f) } }.pointerInput(s) { detectTapGestures { x = (it.x / size.width).coerceIn(0f, 1f) } }) {
        val z = IntSize(size.width.toInt(), size.height.toInt()); drawImage(a, dstSize = z, filterQuality = FilterQuality.Medium); val g = size.width * x
        clipRect(left = g) { drawImage(b, dstSize = z, alpha = kuat, filterQuality = FilterQuality.Medium) }
        drawLine(Color.White, Offset(g, 0f), Offset(g, size.height), 2.dp.toPx()); drawCircle(Color.White, 15.dp.toPx(), Offset(g, size.height / 2)); val k = 4.dp.toPx()
        for (d in listOf(-1f, 1f)) drawPath(Path().apply { moveTo(g + d * k, size.height / 2 - k); lineTo(g + d * k * 2.1f, size.height / 2); lineTo(g + d * k, size.height / 2 + k) }, Color(0xFF14161B), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Atur(s: Sumber) {
    val c = LocalContext.current; val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { Kerja.mulai(c.applicationContext, s) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(max = 380.dp), Alignment.Center) { Banding(s, if (Kerja.warna) Kerja.kuat else 0f, Modifier) }
            Row(Modifier.fillMaxWidth()) { Text("Sebelum", color = Redup, fontSize = 14.sp); Spacer(Modifier.weight(1f)); Text("Geser untuk membandingkan", color = Redup, fontSize = 14.sp); Spacer(Modifier.weight(1f)); Text("Sesudah", color = Redup, fontSize = 14.sp) }
            Kotak {
                Saklar("Warna Cerdas", "Terbaca: " + s.resep!!.situasi.label(), Kerja.warna) { Kerja.warna = it }
                if (Kerja.warna) Row(verticalAlignment = Alignment.CenterVertically) { Slider(Kerja.kuat, { Kerja.kuat = it }, Modifier.weight(1f).semantics { contentDescription = "Kekuatan warna" }, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Mawar, inactiveTrackColor = Color(0xFF33373F))); Text("${(Kerja.kuat * 100).roundToInt()}%", Modifier.width(56.dp).padding(start = 12.dp), color = Teks, fontSize = 15.sp) }
            }
            if (s.video) Kotak { Saklar("Redam Getaran", "Mati sendiri jika video sudah stabil", Kerja.stabil) { Kerja.stabil = it } }
            Text("Dipakai untuk", color = Teks, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Tujuan.entries.filter { s.video || it != Tujuan.YOUTUBE }.chunked(2).forEach { r -> Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) { r.forEach { t -> val ya = Kerja.tujuan == t
                Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).background(if (ya) Color(0xFF2B2429) else Kartu).border(1.5.dp, if (ya) Mawar else Color(0x14FFFFFF), RoundedCornerShape(20.dp)).selectable(ya) { Kerja.tujuan = t }.padding(16.dp)) { Text(t.nama, color = Teks, fontSize = 16.sp, fontWeight = FontWeight.Medium); Text(if (s.video) t.ket else when (t) { Tujuan.PENUH -> "Detail terjaga"; Tujuan.WHATSAPP -> "1600 piksel"; else -> "2048 piksel" }, color = Redup, fontSize = 13.sp, lineHeight = 18.sp) } }; if (r.size == 1) Spacer(Modifier.weight(1f)) } }
            Text("Asli: ${s.w} x ${s.h}" + (if (s.video) ", ${s.fps.roundToInt()} fps" else "") + ", ${mb(s.bait)}", color = Redup, fontSize = 14.sp); Spacer(Modifier.height(4.dp))
        }
        Tombol(if (s.video) "Proses video" else "Proses foto", Modifier.padding(vertical = 14.dp)) {
            val minta = buildList { if (Build.VERSION.SDK_INT >= 33 && s.video) add(Manifest.permission.POST_NOTIFICATIONS); if (Build.VERSION.SDK_INT <= 28) add(Manifest.permission.WRITE_EXTERNAL_STORAGE) }.filter { c.checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
            if (minta.isEmpty()) Kerja.mulai(c.applicationContext, s) else izin.launch(minta.toTypedArray())
        }
    }
}

@Composable private fun Kotak(isi: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Kartu).border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(22.dp)).padding(16.dp, 12.dp), content = isi)
@Composable private fun Saklar(a: String, b: String, v: Boolean, u: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().toggleable(v, role = Role.Switch, onValueChange = u), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(a, color = Teks, fontSize = 17.sp, fontWeight = FontWeight.Medium); Text(b, color = Redup, fontSize = 14.sp, lineHeight = 19.sp) }; Spacer(Modifier.width(12.dp)); Switch(v, null, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF14161B), checkedTrackColor = Mawar, uncheckedTrackColor = Kartu2, uncheckedBorderColor = Color(0xFF4A4E57))) }

@Composable
private fun Proses(s: Sumber) = Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
    val m by animateFloatAsState(Kerja.maju, tween(400), label = "maju"); val n by rememberInfiniteTransition(label = "p").animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "p")
    Canvas(Modifier.size(250.dp, 165.dp)) { // logo terisi cahaya sesuai kemajuan
        val z = size.width / Logo.LEBAR; withTransform({ translate(0f, .06f * z); scale(z, z, Offset.Zero) }) { with(Logo) { val semua = listOf(vKiri, vKanan, kAtas, kBawah); for (b in semua) bilah(b, .14f)
            clipRect(-.1f, .92f - .98f * m, 1.6f, 1f) { for (b in semua) bilah(b) }; batu(.55f + .45f * abs(sin(n * PI.toFloat()))) } }
    }
    Spacer(Modifier.height(36.dp)); Text("${(m * 100).toInt()}%", color = Teks, fontSize = 44.sp, fontWeight = FontWeight.SemiBold); Text(Kerja.tahap, color = Redup, fontSize = 17.sp); Spacer(Modifier.height(40.dp))
    if (s.video) Tombol("Batalkan", Modifier.width(200.dp), false) { Kerja.batal() }
}

@Composable
private fun Selesai(l: Kerja.Layar.Selesai) {
    val c = LocalContext.current; val h = l.h; val mime = if (h.video) "video/mp4" else "image/jpeg"; val uri = remember(h) { FileProvider.getUriForFile(c, "app.nexusstudio.vickith.files", h.file) }
    fun kirim(ke: String?) { val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.clipData = ClipData.newRawUri("", uri); runCatching { c.startActivity(if (ke == null) Intent.createChooser(i, "Bagikan") else i.setClassName(ke, "$ke.ShareActivity")) }.onFailure { Kerja.galat = "Aplikasi tujuan tidak bisa dibuka" } }
    val velkith = remember { runCatching { c.packageManager.getPackageInfo(VELKITH, 0) }.isSuccess }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { Box(Modifier.aspectRatio(h.w / h.h.toFloat(), matchHeightConstraintsFirst = h.h > h.w).clip(RoundedCornerShape(24.dp))) {
            if (h.video) AndroidView({ x -> VideoView(x).apply { setVideoPath(h.file.path); setOnPreparedListener { it.isLooping = true; start() }; setOnClickListener { if (isPlaying) pause() else start() } } }, Modifier.fillMaxSize()) else Image(remember(h) { android.graphics.BitmapFactory.decodeFile(h.file.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = max(1, max(h.w, h.h) / 1400) }).asImageBitmap() }, "Hasil", Modifier.fillMaxSize()) } }
        Spacer(Modifier.height(16.dp)); Text(if (l.uri != null) "Tersimpan di galeri" else "Selesai, tetapi gagal masuk galeri", color = Teks, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Text("${h.w} x ${h.h}   ${mb(l.s.bait)} menjadi ${mb(h.bait)}", color = Redup, fontSize = 15.sp); if (h.catatan.isNotEmpty()) Text(h.catatan, Modifier.padding(top = 6.dp), color = Mawar, fontSize = 14.sp); Spacer(Modifier.height(16.dp))
        if (velkith) { Tombol("Kirim ke Velkith") { kirim(VELKITH) }; Spacer(Modifier.height(10.dp)) }
        Tombol("Bagikan", utama = !velkith) { kirim(null) }; Spacer(Modifier.height(14.dp))
    }
}
