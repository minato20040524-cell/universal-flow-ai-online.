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
import androidx.compose.ui.text.TextStyle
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
        if (b == null) terima(intent)
        val uji = BuildConfig.DEBUG.let { if (it && intent.hasExtra("beku")) intent.getFloatExtra("beku", 0f) else null }
        val diam = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val bening = BuildConfig.DEBUG && intent.getBooleanExtra("bening", false); if (bening) window.setBackgroundDrawable(null)
        setContent { MaterialTheme(darkColorScheme(primary = Mawar, onPrimary = Color(0xFF2A1A1F), background = Color(0xFF0A0B0E), surface = Kartu, onSurface = Teks, onBackground = Teks), typography = Typography(bodyLarge = TextStyle(fontFamily = Geist, letterSpacing = (-.2).sp), labelLarge = TextStyle(fontFamily = Geist, fontSize = 15.sp, fontWeight = FontWeight.Medium))) { Surface(color = Color.Transparent) { Aplikasi(pembuka = uji != null || (b == null && !diam), beku = uji, bening = bening, diam = diam) } } }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); terima(i) }

    @Suppress("DEPRECATION")
    private fun terima(i: Intent?): Boolean {
        if (i?.action != Intent.ACTION_SEND) return false
        val u = (if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableExtra(Intent.EXTRA_STREAM)) ?: return false
        // Hanya file yang benar-benar diserahkan aplikasi lain, bukan jalur mentah atau file kami sendiri.
        if (u.scheme != "content" || u.authority?.startsWith(packageName) == true) return false
        val v = i.getBooleanExtra("dari_velkith", false); if (v && Kerja.layar !is Kerja.Layar.Proses) Kerja.portal++; Kerja.buka(applicationContext, u, v); return true
    }
}

private fun mb(b: Long) = if (b <= 0) "-" else if (b >= 100_000_000) "${b / 1_000_000} MB" else String.format(Locale("id"), "%.1f MB", b / 1e6)

@Composable
private fun Aplikasi(pembuka: Boolean, beku: Float?, bening: Boolean, diam: Boolean) {
    val c = LocalContext.current; val awal = remember { Kerja.portal }; val g = remember(Kerja.portal) { Panggung(if (Kerja.portal == awal) pembuka else !diam) }; val tirai = g.aktif
    var logo by remember { mutableStateOf<Rect?>(null) }; var nama by remember { mutableStateOf<Rect?>(null) }; val l = Kerja.layar
    BackHandler(l !is Kerja.Layar.Dasbor && l !is Kerja.Layar.Proses) { Kerja.layar = Kerja.Layar.Dasbor }
    g.jumlah = if (l is Kerja.Layar.Atur) 9 else 5
    var sentuh by remember { mutableLongStateOf(0L) }
    Box(Modifier.fillMaxSize().onSizeChanged { g.ukuran = it.toSize() }.pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); sentuh = System.nanoTime() } } }) {
        if (!bening) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0xFF14171D), .4f to Color(0xFF0C0E12), 1f to Color(0xFF08090B))))
        LatarDunia(g); Denyut(g, diam) { sentuh }
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(20.dp, 14.dp).height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                Tanda(46.dp, Modifier.onGloballyPositioned { logo = it.boundsInRoot() }.graphicsLayer { alpha = if (g.aktif) Panggung.p(g.t, Dunia.SAMPAI - .10f, Dunia.SAMPAI + .02f) else 1f })
                Spacer(Modifier.width(14.dp)); Nama(15.dp, Modifier.onGloballyPositioned { nama = it.boundsInRoot() }.graphicsLayer { alpha = if (g.aktif) Panggung.p(g.t, Dunia.SAMPAI - .10f, Dunia.SAMPAI + .02f) else 1f }.semantics { contentDescription = "Vickith" })
                Spacer(Modifier.weight(1f)); if (!tirai && (l is Kerja.Layar.Atur || l is Kerja.Layar.Selesai)) TextButton({ Kerja.layar = Kerja.Layar.Dasbor }) { Text("Tutup", color = Redup) }
            }
            AnimatedContent(l, Modifier.weight(1f), transitionSpec = { (fadeIn(tween(260, 60)) + slideInVertically(tween(380, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) { it / 14 }) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false) }, contentKey = { it::class }, label = "layar") { s ->
                when (s) {
                    Kerja.Layar.Dasbor -> Dasbor(g)
                    Kerja.Layar.Memuat -> if (!tirai) Box(Modifier.fillMaxSize(), Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Spacer(Modifier.height(210.dp)); Text("Mempelajari warna dan cahaya", color = Teks, fontSize = 19.sp, fontWeight = FontWeight.Medium); Spacer(Modifier.height(16.dp)); Berjalan() } }
                    is Kerja.Layar.Atur -> Atur(s.s, g)
                    is Kerja.Layar.Proses -> Proses(s.s)
                    is Kerja.Layar.Selesai -> Selesai(s)
                }
            }
        }
        Kerja.galat?.let { g -> Row(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp).kaca(18.dp, .94f).background(Color(0x553A2226)).clickable { Kerja.galat = null }.padding(18.dp, 14.dp)) { Text(g, color = Color(0xFFFFDDE3)) } }
        if (tirai) SutradaraPanggung(g, logo, nama, beku) { Kerja.layar is Kerja.Layar.Memuat }
    }
    val a = c as? ComponentActivity
    LaunchedEffect(l is Kerja.Layar.Proses) { if (l is Kerja.Layar.Proses) a?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else a?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
}

/** Selama panggung berjalan, isi tidak boleh terpotong tepi kolom gulir. */
@Composable
private fun Modifier.gulir(g: Panggung, s: ScrollState = rememberScrollState()) = if (g.aktif) wrapContentHeight(Alignment.Top, unbounded = true) else verticalScroll(s)

/** Penggeser: garis tipis bercahaya dengan kenop perak. */
@Composable
private fun Geseran(v: Float, m: Modifier, ubah: (Float) -> Unit) = Canvas(m.height(44.dp).semantics { contentDescription = "Kekuatan warna"; progressBarRangeInfo = ProgressBarRangeInfo(v, 0f..1f); setProgress { ubah(it.coerceIn(0f, 1f)); true } }
    .pointerInput(Unit) { val r = 12.dp.toPx(); detectHorizontalDragGestures { p, _ -> p.consume(); ubah(((p.position.x - r) / (size.width - 2 * r)).coerceIn(0f, 1f)) } }.pointerInput(Unit) { val r = 12.dp.toPx(); detectTapGestures { ubah(((it.x - r) / (size.width - 2 * r)).coerceIn(0f, 1f)) } }) {
    val r = 12.dp.toPx(); val y = size.height / 2; val x = r + (size.width - 2 * r) * v; val t = 4.dp.toPx(); drawLine(Color(0x2EFFFFFF), Offset(r, y), Offset(size.width - r, y), t, StrokeCap.Round)
    if (v > 0) drawLine(Brush.horizontalGradient(listOf(Color(0xFFA77CCB), Color(0xFFFFC4CC), Color.White), r, max(x, r + 1)), Offset(r, y), Offset(x, y), t, StrokeCap.Round)
    drawCircle(Brush.radialGradient(listOf(Color(0x66FFC4CC), Color.Transparent), Offset(x, y), r * 1.8f), r * 1.8f, Offset(x, y)); drawCircle(Brush.verticalGradient(listOf(Color.White, Color(0xFFC3CAD6)), y - r, y + r), r, Offset(x, y))
}

/** Garis cahaya yang mondar-mandir, tanda sedang bekerja. */
@Composable
private fun Berjalan() = Canvas(Modifier.size(150.dp, 3.dp).clip(CircleShape)) { drawRect(Color(0x22FFFFFF)); val x = size.width * (.5f + .62f * sin(Cahaya.fase / .055f * 2.4f)); drawRect(Brush.radialGradient(listOf(Color.White, Color(0x99FFC4CC), Color.Transparent), Offset(x, 1f), size.width * .32f)) }

@Composable
private fun Dasbor(g: Panggung) {
    val c = LocalContext.current; val pilih = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) Kerja.buka(c.applicationContext, u, false) }
    val velkith = remember { runCatching { c.packageManager.getPackageInfo(VELKITH, 0) }.isSuccess }; val gs = rememberScrollState()
    LaunchedEffect(gs) { snapshotFlow { gs.value }.collect { Langit.gulung = it.toFloat() } }; DisposableEffect(Unit) { onDispose { Langit.gulung = 0f } }
    Column(Modifier.fillMaxSize().gulir(g, gs).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.panel(g, 0)) { Text("Buat videomu\ntampil mewah", color = Teks, fontSize = 33.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp) }
        // Jendela ke lubang hitam: kacanya hampir bening, langit di belakangnya hidup.
        Box(Modifier.panel(g, Panggung.UTAMA_KE)) {
            Box(Modifier.tekan { pilih.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }.fillMaxWidth().height(286.dp).kaca(30.dp, .10f, 1.25f)) {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(.40f to Color.Transparent, .78f to Color(0xD90A0B0F), 1f to Color(0xF00A0B0F))))
                Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) { Text("Pilih video atau foto", color = Teks, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.4).sp); Spacer(Modifier.height(3.dp)); Text("Warna, getaran, dan ukuran diatur otomatis", color = Redup, fontSize = 14.sp, lineHeight = 19.sp) }
                    Spacer(Modifier.width(14.dp)); Box(Modifier.size(58.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color.White, Color(0xFFD5DAE3)))), Alignment.Center) { Canvas(Modifier.size(20.dp)) { val w = size.width; val k = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round); drawLine(Color(0xFF14161B), Offset(w / 2, 0f), Offset(w / 2, w), k.width, StrokeCap.Round); drawLine(Color(0xFF14161B), Offset(0f, w / 2), Offset(w, w / 2), k.width, StrokeCap.Round) } }
                }
            }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for ((i, a, b) in listOf(Triple(0, "Warna Cerdas", "Membaca kabut, senja, dan kulit"), Triple(1, "Redam Getaran", "Goyangan tangan jadi mulus"))) Box(Modifier.weight(1f).fillMaxHeight().panel(g, 1 + i)) {
                Column(Modifier.fillMaxSize().kaca(22.dp, geser = .2f + i * .33f).padding(12.dp)) { Peraga(i, Modifier.fillMaxWidth().height(92.dp)); Spacer(Modifier.height(12.dp)); Text(a, Modifier.padding(horizontal = 3.dp), color = Teks, fontSize = 16.sp, fontWeight = FontWeight.SemiBold); Text(b, Modifier.padding(3.dp, 2.dp), color = Redup, fontSize = 13.sp, lineHeight = 17.sp) }
            }
        }
        Box(Modifier.panel(g, 3)) {
            Row(Modifier.fillMaxWidth().kaca(22.dp, geser = .8f).padding(16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Perkecil Tanpa Pecah", color = Teks, fontSize = 16.sp, fontWeight = FontWeight.SemiBold); Text("Pas untuk WhatsApp, Facebook, TikTok, dan YouTube", Modifier.padding(top = 2.dp), color = Redup, fontSize = 13.sp, lineHeight = 17.sp) }
                Spacer(Modifier.width(14.dp)); Peraga(2, Modifier.size(118.dp, 66.dp))
            }
        }
        Box(Modifier.panel(g, 4)) { Text(if (velkith) "Terhubung dengan Velkith. Semua diproses di HP ini." else "Semua diproses di HP ini, tanpa internet.", Modifier.fillMaxWidth().padding(4.dp, 4.dp, 4.dp, 24.dp), color = Redup, fontSize = 13.sp) }
    }
}

@Composable
private fun Tombol(t: String, m: Modifier = Modifier, utama: Boolean = true, ya: () -> Unit) = Box(m.tekan(ya).fillMaxWidth().height(56.dp).then(if (utama) Modifier.clip(CircleShape).drawWithContent {
    drawRect(Brush.verticalGradient(listOf(Color.White, Color(0xFFD3D8E1)))); val x = size.width * (((Cahaya.fase * 3.2f) % 1f) * 2.4f - .7f); drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White, Color.Transparent), Offset(x - 60.dp.toPx(), 0f), Offset(x + 60.dp.toPx(), size.height * .6f))); drawContent() } else Modifier.kaca(28.dp, baja = true)), Alignment.Center) { Text(t, color = if (utama) Color(0xFF14161B) else Teks, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }

@Composable
private fun Banding(s: Sumber, kuat: Float, m: Modifier) {
    val a = remember(s) { s.contoh!!.asImageBitmap() }; val b = remember(s) { s.hasilContoh!!.asImageBitmap() }; var x by remember(s) { mutableFloatStateOf(.5f) }
    Canvas(m.aspectRatio(a.width / a.height.toFloat(), matchHeightConstraintsFirst = true).clip(RoundedCornerShape(24.dp)).drawWithContent { drawContent(); tepiPerak(24.dp.toPx(), 1.2f, .1f) }.semantics { contentDescription = "Perbandingan sebelum dan sesudah" }
        .pointerInput(s) { detectHorizontalDragGestures { p, _ -> p.consume(); x = (p.position.x / size.width).coerceIn(0f, 1f) } }.pointerInput(s) { detectTapGestures { x = (it.x / size.width).coerceIn(0f, 1f) } }) {
        val z = IntSize(size.width.toInt(), size.height.toInt()); drawImage(a, dstSize = z, filterQuality = FilterQuality.Medium); val g = size.width * x
        clipRect(left = g) { drawImage(b, dstSize = z, alpha = kuat, filterQuality = FilterQuality.Medium) }
        drawLine(Color.White, Offset(g, 0f), Offset(g, size.height), 2.dp.toPx()); drawCircle(Color.White, 15.dp.toPx(), Offset(g, size.height / 2)); val k = 4.dp.toPx()
        for (d in listOf(-1f, 1f)) drawPath(Path().apply { moveTo(g + d * k, size.height / 2 - k); lineTo(g + d * k * 2.1f, size.height / 2); lineTo(g + d * k, size.height / 2 + k) }, Color(0xFF14161B), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Atur(s: Sumber, g: Panggung) {
    val c = LocalContext.current; val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { Kerja.mulai(c.applicationContext, s) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).gulir(g), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(max = 380.dp).panel(g, Panggung.UTAMA_KE), Alignment.Center) { Banding(s, if (Kerja.warna) Kerja.kuat else 0f, Modifier) }
            Row(Modifier.fillMaxWidth().panel(g, 8)) { Text("Sebelum", color = Redup, fontSize = 14.sp); Spacer(Modifier.weight(1f)); Text("Geser untuk membandingkan", color = Redup, fontSize = 14.sp); Spacer(Modifier.weight(1f)); Text("Sesudah", color = Redup, fontSize = 14.sp) }
            Kotak(Modifier.panel(g, 0)) {
                Saklar("Warna Cerdas", "Terbaca: " + s.resep!!.situasi.label(), Kerja.warna) { Kerja.warna = it }
                if (Kerja.warna) Row(verticalAlignment = Alignment.CenterVertically) { Geseran(Kerja.kuat, Modifier.weight(1f)) { Kerja.kuat = it }; Text("${(Kerja.kuat * 100).roundToInt()}%", Modifier.width(56.dp).padding(start = 12.dp), color = Teks, fontSize = 15.sp) }
            }
            if (s.video) Kotak(Modifier.panel(g, 1)) { Saklar("Redam Getaran", "Mati sendiri jika video sudah stabil", Kerja.stabil) { Kerja.stabil = it } }
            Text("Dipakai untuk", Modifier.panel(g, 2), color = Teks, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Tujuan.entries.filter { s.video || it != Tujuan.YOUTUBE }.chunked(2).forEachIndexed { b, r -> Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) { r.forEachIndexed { j, t -> val ya = Kerja.tujuan == t
                Column(Modifier.weight(1f).fillMaxHeight().panel(g, 3 + b * 2 + j).kaca(20.dp, kuat = if (ya) 1.6f else .8f, baja = ya, geser = (b * 2 + j) * .27f).selectable(ya) { Kerja.tujuan = t }.padding(16.dp)) { Text(t.nama, color = Teks, fontSize = 16.sp, fontWeight = FontWeight.Medium); Text(if (s.video) t.ket else when (t) { Tujuan.PENUH -> "Detail terjaga"; Tujuan.WHATSAPP -> "1600 piksel"; else -> "2048 piksel" }, color = if (ya) Color(0xFFE2E3E8) else Redup, fontSize = 13.sp, lineHeight = 18.sp) } }; if (r.size == 1) Spacer(Modifier.weight(1f)) } }
            Text("Asli: ${s.w} x ${s.h}" + (if (s.video) ", ${s.fps.roundToInt()} fps" else "") + ", ${mb(s.bait)}", Modifier.panel(g, 7), color = Redup, fontSize = 14.sp); Spacer(Modifier.height(4.dp))
        }
        Tombol(if (s.video) "Proses video" else "Proses foto", Modifier.padding(vertical = 14.dp).panel(g, 7)) {
            val minta = buildList { if (Build.VERSION.SDK_INT >= 33 && s.video) add(Manifest.permission.POST_NOTIFICATIONS); if (Build.VERSION.SDK_INT <= 28) add(Manifest.permission.WRITE_EXTERNAL_STORAGE) }.filter { c.checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
            if (minta.isEmpty()) Kerja.mulai(c.applicationContext, s) else izin.launch(minta.toTypedArray())
        }
    }
}

@Composable private fun Kotak(m: Modifier = Modifier, isi: @Composable ColumnScope.() -> Unit) = Column(m.fillMaxWidth().kaca(22.dp, geser = .4f).padding(16.dp, 12.dp), content = isi)
@Composable private fun Saklar(a: String, b: String, v: Boolean, u: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().toggleable(v, role = Role.Switch, onValueChange = u), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(a, color = Teks, fontSize = 17.sp, fontWeight = FontWeight.Medium); Text(b, color = Redup, fontSize = 14.sp, lineHeight = 19.sp) }; Spacer(Modifier.width(12.dp)); Switch(v, null, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF14161B), checkedTrackColor = Mawar, uncheckedTrackColor = Kartu2, uncheckedBorderColor = Color(0xFF4A4E57))) }

@Composable
private fun Proses(s: Sumber) = Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
    val m by animateFloatAsState(Kerja.maju, tween(500), label = "maju")
    Perakitan(s, { m }, Modifier.weight(1f).fillMaxWidth())
    Row(verticalAlignment = Alignment.Bottom) { Text("${(m * 100).toInt()}", color = Teks, style = TextStyle(fontFamily = Geist, fontWeight = FontWeight.Light, fontSize = 76.sp, lineHeight = 78.sp, letterSpacing = (-4).sp, fontFeatureSettings = "tnum")); Text("%", Modifier.padding(start = 6.dp, bottom = 12.dp), color = Mawar, fontSize = 24.sp) }
    AnimatedContent(Kerja.tahap, transitionSpec = { (fadeIn(tween(300)) + slideInVertically { it / 2 }) togetherWith (fadeOut(tween(200)) + slideOutVertically { -it / 2 }) }, label = "tahap") { Text(it, color = Teks, fontSize = 18.sp, fontWeight = FontWeight.Medium) }
    Text(if (s.video) "Boleh pindah aplikasi, proses tetap berjalan" else "Sebentar lagi selesai", Modifier.padding(top = 4.dp), color = Redup, fontSize = 14.sp); Spacer(Modifier.height(20.dp))
    if (s.video) Tombol("Batalkan", Modifier.width(180.dp), false) { Kerja.batal() }; Spacer(Modifier.height(18.dp))
}

@Composable
private fun Selesai(l: Kerja.Layar.Selesai) {
    val c = LocalContext.current; val h = l.h; val mime = if (h.video) "video/mp4" else "image/jpeg"; val uri = remember(h) { FileProvider.getUriForFile(c, "app.nexusstudio.vickith.files", h.file) }
    fun kirim(ke: String?) { val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.clipData = ClipData.newRawUri("", uri); runCatching { c.startActivity(if (ke == null) Intent.createChooser(i, "Bagikan") else i.setClassName(ke, "$ke.ShareActivity")) }.onFailure { Kerja.galat = "Aplikasi tujuan tidak bisa dibuka" } }
    val velkith = remember { runCatching { c.packageManager.getPackageInfo(VELKITH, 0) }.isSuccess }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { Box(Modifier.aspectRatio(h.w / h.h.toFloat(), matchHeightConstraintsFirst = h.h > h.w).clip(RoundedCornerShape(24.dp)).drawWithContent { drawContent(); tepiPerak(24.dp.toPx(), 1.4f, .1f) }) {
            if (h.video) AndroidView({ x -> VideoView(x).apply { setVideoPath(h.file.path); setOnPreparedListener { it.isLooping = true; start() }; setOnClickListener { if (isPlaying) pause() else start() } } }, Modifier.fillMaxSize()) else Image(remember(h) { android.graphics.BitmapFactory.decodeFile(h.file.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = max(1, max(h.w, h.h) / 1400) }).asImageBitmap() }, "Hasil", Modifier.fillMaxSize()) } }
        Spacer(Modifier.height(16.dp)); Text(if (l.uri != null) "Tersimpan di galeri" else "Selesai, tetapi gagal masuk galeri", color = Teks, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp)); Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Resolusi" to "${h.w} x ${h.h}", "Sebelum" to mb(l.s.bait), "Sesudah" to mb(h.bait)).forEachIndexed { i, (a, b) -> Column(Modifier.weight(if (i == 0) 1.35f else 1f).fillMaxHeight().kaca(18.dp, geser = i * .3f).padding(14.dp, 11.dp)) { Text(a, color = Redup, fontSize = 12.sp); Text(b, color = Teks, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) } } }
         if (h.catatan.isNotEmpty()) Text(h.catatan, Modifier.padding(top = 6.dp), color = Mawar, fontSize = 14.sp); Spacer(Modifier.height(16.dp))
        if (velkith) { Tombol("Kirim ke Velkith") { kirim(VELKITH) }; Spacer(Modifier.height(10.dp)) }
        Tombol("Bagikan", utama = !velkith) { kirim(null) }; Spacer(Modifier.height(14.dp))
    }
}
