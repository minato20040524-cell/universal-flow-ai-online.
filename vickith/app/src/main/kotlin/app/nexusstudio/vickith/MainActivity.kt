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
private val Kartu = Color(0xFF15171B); private val Kartu2 = Color(0xFF1E2126)

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Contoh.siapkan()
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        Selera.baca(this); Langit.terlihat = false; Lipat.siap = { Kerja.layar !is Kerja.Layar.Memuat && Langit.siap && Langit.terlihat }
        // Aplikasi selalu lahir dari permata, juga saat dibuka dari ikonnya: bintangnya menyala sebentar, lalu mekar menjadi layar.
        if (b == null && !terima(intent)) Lipat.datang(this, Intent().putExtra(Lipat.TEMU, SystemClock.uptimeMillis() + 420))
        val diam = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        // 60 gambar per detik yang rata lebih mulus daripada 120 yang tersendat.
        window.attributes = window.attributes.apply { preferredRefreshRate = 60f }
        setContent { MaterialTheme(darkColorScheme(primary = Mawar, onPrimary = Color(0xFF2A1A1F), background = Color(0xFF0A0B0E), surface = Kartu, onSurface = Teks, onBackground = Teks), typography = Typography(bodyLarge = TextStyle(fontFamily = Geist, letterSpacing = (-.2).sp), labelLarge = TextStyle(fontFamily = Geist, fontSize = 15.sp, fontWeight = FontWeight.Medium))) { Surface(color = Color.Transparent) { Aplikasi(diam) } } }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); terima(i) }

    private fun dariSaklar(i: Intent?) = i?.action == null && i?.getBooleanExtra("dari_velkith", false) == true
    override fun onStart() { super.onStart(); Kerja.bangun = System.nanoTime() }

    private val sentuhan = android.graphics.PointF()
    override fun dispatchTouchEvent(e: android.view.MotionEvent): Boolean { sentuhan.set(e.x, e.y); return super.dispatchTouchEvent(e) }

    /** Melipat layar dan membuka Velkith. */
    @Suppress("DEPRECATION")
    fun keVelkith(i: Intent) = Lipat.pergi(this, sentuhan) { t ->
        runCatching { startActivity(i.putExtra("dari_vickith", true).putExtra(Lipat.TEMU, t), android.app.ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()); overridePendingTransition(0, 0) }
            .onFailure { Kerja.galat = "Velkith tidak bisa dibuka" }.isSuccess
    }

    @Suppress("DEPRECATION")
    private fun terima(i: Intent?): Boolean {
        // Saklar di Velkith: tanpa video. Pekerjaan yang sedang terbuka dibiarkan apa adanya.
        if (dariSaklar(i)) { Lipat.datang(this, i); return true }
        if (i?.action != Intent.ACTION_SEND) return false
        val u = (if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableExtra(Intent.EXTRA_STREAM)) ?: return false
        // Hanya file yang benar-benar diserahkan aplikasi lain, bukan jalur mentah atau file kami sendiri.
        if (u.scheme != "content" || u.authority?.startsWith(packageName) == true) return false
        // Video dari Velkith: bintangnya menunggu sampai videonya terbaca, lalu mekar langsung menjadi layar pengaturannya.
        val v = i.getBooleanExtra("dari_velkith", false); Kerja.buka(applicationContext, u, v); if (v) Lipat.datang(this, i) else Lipat.buang(); return true
    }
}

/** Halaman Velkith di Play Store; lewat browser bila Play Store tidak ada. */
internal fun toko(c: Context) { if (listOf("market://details?id=$VELKITH", "https://play.google.com/store/apps/details?id=$VELKITH").none { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }.isSuccess }) Kerja.galat = "Play Store tidak ada di HP ini" }

private fun mb(b: Long) = ukuran(b)

@Composable
private fun Aplikasi(diam: Boolean) {
    val c = LocalContext.current; val l = Kerja.layar; var lebar by remember { mutableFloatStateOf(1f) }; var latar by remember { mutableStateOf(false) }
    BackHandler(l !is Kerja.Layar.Dasbor && l !is Kerja.Layar.Proses) { Kerja.layar = Kerja.Layar.Dasbor }; BackHandler(latar) { latar = false }; if (l !is Kerja.Layar.Dasbor && latar) latar = false
    var sentuh by remember { mutableLongStateOf(0L) }
    Box(Modifier.fillMaxSize().onSizeChanged { lebar = it.width.toFloat() }.pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); sentuh = System.nanoTime() } } }) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0xFF14171D), .4f to Color(0xFF0C0E12), 1f to Color(0xFF08090B))))
        if (Build.FINGERPRINT != "robolectric") AndroidView({ x -> LatarView(x) { s, ns, w, h -> Langit.saat(s, ns, w, h) } }, Modifier.fillMaxSize()); Denyut(diam, { lebar }) { sentuh }
        // Isi menunggu gambar pertama latarnya, supaya layar tidak pernah tampil setengah jadi.
        val pandang = androidx.compose.ui.platform.LocalView.current
        var jadi by remember { mutableStateOf(Build.FINGERPRINT == "robolectric") }
        LaunchedEffect(Unit) { val t = SystemClock.uptimeMillis(); while (!Langit.siap && SystemClock.uptimeMillis() - t < 6000) kotlinx.coroutines.delay(16); jadi = true; repeat(2) { withFrameNanos { } }
            // Android memberi tahu saat gambar itu benar-benar sudah disajikan GPU; menunggu beberapa detak saja bisa meleset di HP lambat.
            val w = pandang.viewTreeObserver; if (Build.VERSION.SDK_INT >= 29 && w.isAlive && pandang.isHardwareAccelerated) { w.registerFrameCommitCallback { Langit.terlihat = true }; pandang.invalidate() } else { repeat(8) { withFrameNanos { } }; Langit.terlihat = true } }
        val nampak by androidx.compose.animation.core.animateFloatAsState(if (jadi) 1f else 0f, if (Lipat.sibuk) androidx.compose.animation.core.snap() else tween(280), label = "isi")
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = nampak }.safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(20.dp, 14.dp).height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                Tanda(46.dp)
                Spacer(Modifier.width(14.dp)); Nama(15.dp, Modifier.semantics { contentDescription = "Vickith" })
                Spacer(Modifier.weight(1f)); if (l is Kerja.Layar.Dasbor) { Box(Modifier.tekan { latar = !latar }.semantics { contentDescription = "Atur latar" }.size(34.dp).kaca(17.dp, geser = .15f, kuat = .8f, baja = latar), Alignment.Center) { Gambar(Ikon.LATAR, 17.dp, if (latar) Color.White else Mawar) }; Spacer(Modifier.width(8.dp)); var v by remember { mutableStateOf(c.packageManager.getLaunchIntentForPackage(VELKITH)) }; androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { v = c.packageManager.getLaunchIntentForPackage(VELKITH); onPauseOrDispose { } }; Row(Modifier.tekan { val i = v; if (i == null) toko(c) else (c as? MainActivity)?.keVelkith(i) }.kaca(18.dp, geser = .5f, kuat = .8f).padding(13.dp, 9.dp), verticalAlignment = Alignment.CenterVertically) { Gambar(if (v != null) Ikon.TUKAR else Ikon.UNDUH, 15.dp, Mawar); Spacer(Modifier.width(7.dp)); Text(if (v != null) "Ke Velkith" else "Pasang Velkith", color = Teks, fontSize = 12.sp, fontWeight = FontWeight.Medium) } }
                if ((l is Kerja.Layar.Atur || l is Kerja.Layar.Selesai)) TextButton({ Kerja.layar = Kerja.Layar.Dasbor }) { Text("Tutup", color = Redup) }
            }
            AnimatedContent(l, Modifier.weight(1f), transitionSpec = { (fadeIn(tween(260, 60)) + slideInVertically(tween(380, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) { it / 14 }) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false) }, contentKey = { it::class }, label = "layar") { s ->
                when (s) {
                    Kerja.Layar.Dasbor -> Dasbor()
                    Kerja.Layar.Memuat -> Box(Modifier.fillMaxSize(), Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Spacer(Modifier.height(210.dp)); Text("Mempelajari warna dan cahaya", color = Teks, fontSize = 19.sp, fontWeight = FontWeight.Medium); Spacer(Modifier.height(16.dp)); Berjalan() } }
                    is Kerja.Layar.Atur -> Atur(s.s)
                    is Kerja.Layar.Proses -> Proses(s.s)
                    is Kerja.Layar.Selesai -> Selesai(s)
                }
            }
        }
        if (latar) Spacer(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { latar = false } })
        AnimatedVisibility(latar, Modifier.align(Alignment.BottomCenter), enter = fadeIn(tween(200)) + slideInVertically(tween(420, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) { it / 2 }, exit = fadeOut(tween(160)) + slideOutVertically(tween(220)) { it / 3 }) { PanelLatar { latar = false } }
        Kerja.galat?.let { g -> Row(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp).kaca(18.dp, .94f).background(Color(0x553A2226)).clickable { Kerja.galat = null }.padding(18.dp, 14.dp)) { Text(g, color = Color(0xFFFFDDE3)) } }
    }
    val a = c as? ComponentActivity
    LaunchedEffect(l is Kerja.Layar.Proses) { if (l is Kerja.Layar.Proses) a?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else a?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
}

/** Pengaturan latar. Latarnya sendiri menjadi pratinjau, jadi panelnya hanya menutup bagian bawah. */
@Composable
private fun PanelLatar(tutup: () -> Unit) {
    val c = LocalContext.current; DisposableEffect(Unit) { onDispose { Selera.simpan(c) } }
    Column(Modifier.safeDrawingPadding().padding(14.dp).fillMaxWidth().background(Color(0xF7111318), RoundedCornerShape(28.dp)).kaca(28.dp, .93f, 1.3f).pointerInput(Unit) { detectTapGestures { } }.padding(18.dp, 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Latar kristal", Modifier.weight(1f), color = Teks, fontSize = 19.sp, fontWeight = FontWeight.SemiBold); TextButton(tutup) { Text("Selesai", color = Mawar) } }
        for ((n, v, u) in listOf(Triple("Tampak gambar", Selera.opasitas) { x: Float -> Selera.opasitas = x }, Triple("Gelap \u2013 terang", Selera.terang) { x: Float -> Selera.terang = x })) {
            Row(Modifier.padding(top = 6.dp)) { Text(n, Modifier.weight(1f), color = Redup, fontSize = 14.sp); Text("${(v * 100).roundToInt()}%", color = Teks, fontSize = 14.sp, fontWeight = FontWeight.Medium) }; Geseran(v, Modifier.fillMaxWidth(), n, u)
        }
        Saklar("Ikut gerakan HP", "Miringkan atau goyangkan HP", Selera.ikut) { Selera.ikut = it }
    }
}

/** Penggeser: garis tipis bercahaya dengan kenop perak. */
@Composable
private fun Geseran(v: Float, m: Modifier, nama: String = "Kekuatan warna", ubah: (Float) -> Unit) = Canvas(m.height(44.dp).semantics { contentDescription = nama; progressBarRangeInfo = ProgressBarRangeInfo(v, 0f..1f); setProgress { ubah(it.coerceIn(0f, 1f)); true } }
    .pointerInput(Unit) { val r = 12.dp.toPx(); detectHorizontalDragGestures { p, _ -> p.consume(); ubah(((p.position.x - r) / (size.width - 2 * r)).coerceIn(0f, 1f)) } }.pointerInput(Unit) { val r = 12.dp.toPx(); detectTapGestures { ubah(((it.x - r) / (size.width - 2 * r)).coerceIn(0f, 1f)) } }) {
    val r = 12.dp.toPx(); val y = size.height / 2; val x = r + (size.width - 2 * r) * v; val t = 4.dp.toPx(); drawLine(Color(0x2EFFFFFF), Offset(r, y), Offset(size.width - r, y), t, StrokeCap.Round)
    if (v > 0) drawLine(Brush.horizontalGradient(listOf(Color(0xFFA77CCB), Color(0xFFFFC4CC), Color.White), r, max(x, r + 1)), Offset(r, y), Offset(x, y), t, StrokeCap.Round)
    drawCircle(Brush.radialGradient(listOf(Color(0x66FFC4CC), Color.Transparent), Offset(x, y), r * 1.8f), r * 1.8f, Offset(x, y)); drawCircle(Brush.verticalGradient(listOf(Color.White, Color(0xFFC3CAD6)), y - r, y + r), r, Offset(x, y))
}

/** Garis cahaya yang mondar-mandir, tanda sedang bekerja. */
@Composable
private fun Berjalan() = Canvas(Modifier.size(150.dp, 3.dp).clip(CircleShape)) { drawRect(Color(0x22FFFFFF)); val x = size.width * (.5f + .62f * sin(Cahaya.fase / .055f * 2.4f)); drawRect(Brush.radialGradient(listOf(Color.White, Color(0x99FFC4CC), Color.Transparent), Offset(x, 1f), size.width * .32f)) }

@Composable
private fun Dasbor() {
    val c = LocalContext.current; val pilih = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) Kerja.buka(c.applicationContext, u, false) }; val gs = rememberScrollState()
    val karya by produceState(emptyList<Karya>()) { value = Riwayat.baca(c.applicationContext) }
    fun ambil(j: ActivityResultContracts.PickVisualMedia.VisualMediaType, t: Tujuan = Tujuan.PENUH) { Kerja.tujuan = t; pilih.launch(PickVisualMediaRequest(j)) }
    LaunchedEffect(gs) { snapshotFlow { gs.value }.collect { Langit.gulung = it.toFloat() } }; DisposableEffect(Unit) { onDispose { Langit.gulung = 0f } }
    Column(Modifier.fillMaxSize().verticalScroll(gs).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier) { Text("Buat videomu\ntampil mewah", color = Teks, fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp) }
        // Jendela ke latar: kacanya hampir bening, lukisan di belakangnya hidup.
        Box(Modifier) {
            Box(Modifier.fillMaxWidth().height(292.dp).kaca(30.dp, .10f, 1.25f)) {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x660A0B0F), Color(0xF20A0B0F)))))
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp)) {
                    Text("Mulai dari galeri", Modifier.padding(horizontal = 4.dp), color = Teks, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.4).sp); Text("HD, 60 fps, dan warna diatur otomatis", Modifier.padding(4.dp, 2.dp), color = Redup, fontSize = 14.sp, lineHeight = 19.sp); Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pintu("Video", Ikon.VIDEO, true, Modifier.weight(1.35f)) { ambil(ActivityResultContracts.PickVisualMedia.VideoOnly) }
                        Pintu("Foto", Ikon.FOTO, false, Modifier.weight(1f)) { ambil(ActivityResultContracts.PickVisualMedia.ImageOnly) }
                    }
                }
            }
        }
        // Pintasan: tujuan langsung terpilih, tinggal ambil videonya.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            for ((n, x) in listOf(Triple(Tujuan.WHATSAPP, "WhatsApp", "16 MB"), Triple(Tujuan.FACEBOOK, "Reels", "1080p"), Triple(Tujuan.YOUTUBE, "YouTube", "Tajam"), Triple(Tujuan.PENUH, "Penuh", "Asli")).withIndex()) Column(Modifier.weight(1f).tekan { ambil(ActivityResultContracts.PickVisualMedia.VideoOnly, x.first) }.kaca(20.dp, geser = n * .21f).padding(4.dp, 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0x40FFC4CC), Color(0x1AA77CCB)))), Alignment.Center) { Gambar(x.first.ikon(), 20.dp, Color(0xFFFFE3E7)) }
                Spacer(Modifier.height(8.dp)); Text(x.second, color = Teks, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1); Text(x.third, color = Redup, fontSize = 12.sp, maxLines = 1)
            }
        }
        for (q in listOf(listOf(Triple(3, "HD Tajam", "Serat halus kembali, warna tetap"), Triple(4, "Gerak 60 fps", "Melukis gambar di antara gerak")), listOf(Triple(0, "Warna Cerdas", "Membaca kabut, senja, dan kulit"), Triple(1, "Redam Getaran", "Goyangan tangan jadi mulus")))) Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for ((i, a, b) in q) Box(Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.fillMaxSize().kaca(22.dp, geser = .2f + i * .23f).padding(12.dp)) { Peraga(i, Modifier.fillMaxWidth().height(92.dp)); Spacer(Modifier.height(12.dp)); Text(a, Modifier.padding(horizontal = 3.dp), color = Teks, fontSize = 16.sp, fontWeight = FontWeight.SemiBold); Text(b, Modifier.padding(3.dp, 2.dp), color = Redup, fontSize = 13.sp, lineHeight = 17.sp) }
            }
        }
        Box(Modifier) {
            Row(Modifier.fillMaxWidth().kaca(22.dp, geser = .8f).padding(16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Perkecil Tanpa Pecah", color = Teks, fontSize = 16.sp, fontWeight = FontWeight.SemiBold); Text("Ukuran file turun, gambar tetap tajam", Modifier.padding(top = 2.dp), color = Redup, fontSize = 13.sp, lineHeight = 17.sp) }
                Spacer(Modifier.width(14.dp)); Peraga(2, Modifier.size(118.dp, 66.dp))
            }
        }
        if (karya.isNotEmpty()) Column(Modifier) {
            Text("Hasil terakhir", color = Teks, fontSize = 17.sp, fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (k in karya) Box(Modifier.tekan { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(k.uri, if (k.video) "video/mp4" else "image/jpeg").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }.onFailure { Kerja.galat = "Tidak ada aplikasi untuk membukanya" } }.size(112.dp, 140.dp).clip(RoundedCornerShape(18.dp)).drawWithContent { drawContent(); drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC08090B)), size.height * .55f)); drawRoundRect(Color(0x40FFFFFF), style = Stroke(density), cornerRadius = CornerRadius(18.dp.toPx())) }) {
                    Image(k.gambar, "Hasil", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Row(Modifier.align(Alignment.BottomStart).padding(10.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { Gambar(if (k.video) Ikon.PUTAR else Ikon.FOTO, 14.dp); Spacer(Modifier.width(5.dp)); Text(k.ket, color = Teks, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

/** Tombol masuk dengan ikon. */
@Composable
private fun Pintu(t: String, i: Ikon, terang: Boolean, m: Modifier, ya: () -> Unit) = Row(m.tekan(ya).height(54.dp).then(if (terang) Modifier.clip(CircleShape).background(Brush.verticalGradient(listOf(Color.White, Color(0xFFD3D8E1)))) else Modifier.kaca(27.dp, .55f, 1.3f, geser = .6f)), Arrangement.Center, Alignment.CenterVertically) {
    val k = if (terang) Color(0xFF14161B) else Teks; Gambar(i, 21.dp, k); Spacer(Modifier.width(9.dp)); Text(t, color = k, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Tombol(t: String, m: Modifier = Modifier, utama: Boolean = true, ya: () -> Unit) = Box(m.tekan(ya).fillMaxWidth().height(56.dp).then(if (utama) Modifier.clip(CircleShape).drawWithContent {
    drawRect(Brush.verticalGradient(listOf(Color.White, Color(0xFFD3D8E1)))); val x = size.width * (((Cahaya.fase * 3.2f) % 1f) * 2.4f - .7f); drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White, Color.Transparent), Offset(x - 60.dp.toPx(), 0f), Offset(x + 60.dp.toPx(), size.height * .6f))); drawContent() } else Modifier.kaca(28.dp, baja = true)), Alignment.Center) { Text(t, color = if (utama) Color(0xFF14161B) else Teks, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }

@Composable
private fun Banding(s: Sumber, kuat: Float, hd: Boolean, m: Modifier) {
    val a = remember(s) { s.contoh!!.asImageBitmap() }; val d = remember(s, hd) { s.dasar(hd).asImageBitmap() }; val b = remember(s, hd) { s.hasil(hd).asImageBitmap() }; var x by remember(s) { mutableFloatStateOf(.5f) }
    Canvas(m.aspectRatio(a.width / a.height.toFloat(), matchHeightConstraintsFirst = true).clip(RoundedCornerShape(24.dp)).drawWithContent { drawContent(); tepiPerak(24.dp.toPx(), 1.2f, .1f) }.semantics { contentDescription = "Perbandingan sebelum dan sesudah" }
        .pointerInput(s) { detectHorizontalDragGestures { p, _ -> p.consume(); x = (p.position.x / size.width).coerceIn(0f, 1f) } }.pointerInput(s) { detectTapGestures { x = (it.x / size.width).coerceIn(0f, 1f) } }) {
        val z = IntSize(size.width.toInt(), size.height.toInt()); drawImage(a, dstSize = z, filterQuality = FilterQuality.Medium); val g = size.width * x
        clipRect(left = g) { if (hd) drawImage(d, dstSize = z, filterQuality = FilterQuality.Medium); drawImage(b, dstSize = z, alpha = kuat, filterQuality = FilterQuality.Medium) }
        drawLine(Color.White, Offset(g, 0f), Offset(g, size.height), 2.dp.toPx()); drawCircle(Color.White, 15.dp.toPx(), Offset(g, size.height / 2)); val k = 4.dp.toPx()
        for (d in listOf(-1f, 1f)) drawPath(Path().apply { moveTo(g + d * k, size.height / 2 - k); lineTo(g + d * k * 2.1f, size.height / 2); lineTo(g + d * k, size.height / 2 + k) }, Color(0xFF14161B), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Atur(s: Sumber) {
    val c = LocalContext.current; val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { Kerja.mulai(c.applicationContext, s) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(max = 380.dp), Alignment.Center) { Box { Banding(s, if (Kerja.warna) Kerja.kuat else 0f, Kerja.hd, Modifier); for ((t, a) in listOf("Sebelum" to Alignment.TopStart, "Sesudah" to Alignment.TopEnd)) Text(t, Modifier.align(a).padding(10.dp).clip(CircleShape).background(Color(0x990B0C10)).padding(10.dp, 4.dp), color = Teks, fontSize = 12.sp, fontWeight = FontWeight.Medium) } }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Keping("Resolusi", "${s.w} x ${s.h}", .1f, 1.5f); if (s.video) { Keping("Gerak", "${s.fps.roundToInt()} fps", .4f); Keping("Durasi", lama(s.durasiUs), .6f, .9f) }; Keping("Ukuran", mb(s.bait), .8f, 1.1f)
            }
            Text("Dipakai untuk", Modifier, color = Teks, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Tujuan.entries.filter { s.video || it != Tujuan.YOUTUBE }.chunked(2).forEachIndexed { b, r -> Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) { r.forEachIndexed { j, t -> val ya = Kerja.tujuan == t
                Column(Modifier.weight(1f).fillMaxHeight().kaca(20.dp, kuat = if (ya) 1.6f else .8f, baja = ya, geser = (b * 2 + j) * .27f).selectable(ya) { Kerja.tujuan = t }.padding(14.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Gambar(t.ikon(), 20.dp, if (ya) Color.White else Mawar); Spacer(Modifier.weight(1f)); if (s.video) Text("\u00b1 " + ukuran(t.kira(s, Kerja.hd, Kerja.gerak)), color = Teks, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }; Spacer(Modifier.height(10.dp)); Text(t.nama, color = Teks, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1); Text(if (s.video) t.ket else when (t) { Tujuan.PENUH -> "Detail terjaga"; Tujuan.WHATSAPP -> "1600 piksel"; else -> "2048 piksel" }, color = if (ya) Color(0xFFE2E3E8) else Redup, fontSize = 13.sp, lineHeight = 18.sp) } }; if (r.size == 1) Spacer(Modifier.weight(1f)) } }
            val r = remember(s, Kerja.hd, Kerja.gerak, Kerja.tujuan) { Rencana.buat(s, Kerja.hd, Kerja.gerak, Kerja.tujuan) }
            Kotak {
                Saklar("HD Tajam", if (!Kerja.hd) "Ukuran dan serat seperti aslinya" else if (!s.video) "Serat halus dikembalikan, warna tetap" else if (r.besar) "${s.w} x ${s.h} menjadi ${r.w} x ${r.h}" else "Bintik dibersihkan, serat dipertegas", Kerja.hd) { Kerja.hd = it }
                if (s.video) { Spacer(Modifier.height(14.dp)); Saklar("Gerak 60 fps", if (s.fps >= 50f) "Videonya sudah ${s.fps.roundToInt()} fps" else if (!Kerja.gerak) "Tetap ${s.fps.roundToInt()} fps" else if (r.gerak) "${s.fps.roundToInt()} menjadi 60 fps, frame barunya dilukis" else "HP ini tidak sanggup membuat 60 fps", Kerja.gerak) { Kerja.gerak = it } }
            }
            val baca = remember(s) { Baca(s.contoh!!, s.hasil(false)) }; val kuat by animateFloatAsState(if (Kerja.warna) Kerja.kuat else 0f, tween(260), label = "kuat"); val m = s.resep!!.situasi
            Kotak(Modifier) {
                Saklar("Warna Cerdas", "Terbaca: " + m.label(), Kerja.warna) { Kerja.warna = it }; Spacer(Modifier.height(12.dp))
                Sebaran(baca, kuat, Modifier.fillMaxWidth().height(74.dp)); Spacer(Modifier.height(12.dp)); Palet(baca, kuat, Modifier.fillMaxWidth().height(34.dp))
                AnimatedVisibility(Kerja.warna) { Row(verticalAlignment = Alignment.CenterVertically) { Geseran(Kerja.kuat, Modifier.weight(1f)) { Kerja.kuat = it }; Text("${(Kerja.kuat * 100).roundToInt()}%", Modifier.width(56.dp).padding(start = 12.dp), color = Teks, fontSize = 15.sp) } }
                if (!Kerja.warna) Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Meteran("Kabut", m.kabut.toFloat()); Meteran("Pucat", m.pucat.toFloat()); Meteran("Gelap", m.gelap.toFloat()); Meteran("Bintik", (m.noise / 6).toFloat()) }; Spacer(Modifier.height(4.dp))
            }
            if (s.video) Kotak(Modifier) { Saklar("Redam Getaran", "Mati sendiri jika video sudah stabil", Kerja.stabil) { Kerja.stabil = it }; Spacer(Modifier.height(8.dp)); Tenang(Kerja.stabil) }
            Spacer(Modifier.height(4.dp))
        }
        Tombol(if (s.video) "Proses video" else "Proses foto", Modifier.padding(vertical = 14.dp)) {
            val minta = buildList { if (Build.VERSION.SDK_INT >= 33 && s.video) add(Manifest.permission.POST_NOTIFICATIONS); if (Build.VERSION.SDK_INT <= 28) add(Manifest.permission.WRITE_EXTERNAL_STORAGE) }.filter { c.checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
            if (minta.isEmpty()) Kerja.mulai(c.applicationContext, s) else izin.launch(minta.toTypedArray())
        }
    }
}

/** Jejak gerakan kamera: bergelombang bila peredam mati, rata bila menyala. */
@Composable
private fun Tenang(ya: Boolean) { val g by animateFloatAsState(if (ya) .10f else 1f, tween(700), label = "tenang"); Canvas(Modifier.fillMaxWidth().height(34.dp).semantics { contentDescription = "Jejak getaran" }) {
    val t = Cahaya.fase / .055f; fun jalur(k: Float) = Path().apply { for (i in 0..48) { val q = i / 48f; val x = t * .9f - (1 - q) * 3.2f; val y = size.height / 2 + (sin(x * 7f) + .6f * sin(x * 12.3f + 1f)) * size.height * .27f * k; if (i == 0) moveTo(0f, y) else lineTo(q * size.width, y) } }
    drawPath(jalur(1f), Color(0x3DFFFFFF), style = Stroke(1.2f * density)); drawPath(jalur(g), Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFC4CC), Color.White)), style = Stroke(2f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }

@Composable private fun Kotak(m: Modifier = Modifier, isi: @Composable ColumnScope.() -> Unit) = Column(m.fillMaxWidth().kaca(22.dp, geser = .4f).padding(16.dp, 12.dp), content = isi)
@Composable private fun Saklar(a: String, b: String, v: Boolean, u: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().toggleable(v, role = Role.Switch, onValueChange = u), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(a, color = Teks, fontSize = 17.sp, fontWeight = FontWeight.Medium); Text(b, color = Redup, fontSize = 14.sp, lineHeight = 19.sp) }; Spacer(Modifier.width(12.dp)); Switch(v, null, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF14161B), checkedTrackColor = Mawar, uncheckedTrackColor = Kartu2, uncheckedBorderColor = Color(0xFF4A4E57))) }

@Composable
private fun Proses(s: Sumber) = Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
    val m by animateFloatAsState(Kerja.maju, tween(500), label = "maju")
    Perakitan({ m }, Modifier.weight(1f).fillMaxWidth())
    Row(verticalAlignment = Alignment.Bottom) { Text("${(m * 100).toInt()}", color = Teks, style = TextStyle(fontFamily = Geist, fontWeight = FontWeight.Light, fontSize = 64.sp, lineHeight = 66.sp, letterSpacing = (-4).sp, fontFeatureSettings = "tnum")); Text("%", Modifier.padding(start = 6.dp, bottom = 9.dp), color = Mawar, fontSize = 22.sp) }
    AnimatedContent(Kerja.tahap, transitionSpec = { (fadeIn(tween(300)) + slideInVertically { it / 2 }) togetherWith (fadeOut(tween(200)) + slideOutVertically { -it / 2 }) }, label = "tahap") { Text(it, color = Teks, fontSize = 18.sp, fontWeight = FontWeight.Medium) }
    Text(if (s.video) "Boleh pindah aplikasi, proses tetap berjalan" else "Sebentar lagi selesai", Modifier.padding(top = 4.dp), color = Redup, fontSize = 14.sp); Spacer(Modifier.height(16.dp))
    if (s.video) {
        val t = Kerja.tahap; val getar = Kerja.stabil; val nama = buildList { add("Siapkan"); if (getar) add("Getaran"); add(listOfNotNull(if (Kerja.hd) "HD" else null, if (Kerja.gerak && s.fps < 50f) "60 fps" else null, if (Kerja.warna) "Warna" else null).take(2).joinToString(" \u00b7 ").ifEmpty { "Susun" }); add("Simpan") }
        val ke = when { t.startsWith("Menyiapkan") -> 0; t.startsWith("Mengukur") -> 1; t.startsWith("Menyimpan") || t.startsWith("Merapikan") -> nama.lastIndex; else -> nama.lastIndex - 1 }
        var jalan by remember { mutableLongStateOf(0L) }; LaunchedEffect(Unit) { while (true) { jalan = (System.nanoTime() - Kerja.mulaiPada) / 1000; kotlinx.coroutines.delay(500) } }
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).kaca(22.dp, geser = .3f).padding(12.dp, 14.dp)) {
            Tahapan(nama, ke, { m }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp)); Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Keping("Berjalan", lama(jalan), .2f); Keping("Sisa", if (Kerja.maju > .06f && jalan > 3_000_000) "\u00b1 " + lama((jalan * (1 - Kerja.maju) / Kerja.maju).toLong()) else "Menghitung", .5f, 1.25f); Keping("Tujuan", Kerja.tujuan.nama, .8f, 1.5f) }
        }
        Spacer(Modifier.height(14.dp))
    }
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
        Spacer(Modifier.height(10.dp)); Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) { Keping("Warna", if (Kerja.warna) "${(Kerja.kuat * 100).roundToInt()}%" else "Mati", .2f); if (h.video && h.fps > 0) Keping("Gerak", "${h.fps} fps", .35f, 1f); Keping("Dibuat untuk", Kerja.tujuan.nama, .5f, 1.5f); if (h.video) Keping("Durasi", lama(l.s.durasiUs), .8f, .8f) }
        if (h.catatan.isNotEmpty()) Text(h.catatan, Modifier.padding(top = 6.dp), color = Mawar, fontSize = 14.sp); Spacer(Modifier.height(16.dp))
        if (velkith) { Tombol("Kirim ke Velkith") { kirim(VELKITH) }; Spacer(Modifier.height(10.dp)) }
        Tombol("Bagikan", utama = !velkith) { kirim(null) }; Spacer(Modifier.height(14.dp))
    }
}
