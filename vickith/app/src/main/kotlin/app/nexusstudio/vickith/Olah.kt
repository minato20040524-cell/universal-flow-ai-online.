package app.nexusstudio.vickith

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.annotation.OptIn
import androidx.media3.common.*
import androidx.media3.common.util.*
import androidx.media3.effect.*
import androidx.media3.transformer.*
import kotlinx.coroutines.*
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.*

class Pilihan(val warna: Boolean, val kuat: Float, val stabil: Boolean, val hd: Boolean, val gerak: Boolean, val tujuan: Tujuan)
class Hasil(val file: File, val video: Boolean, val w: Int, val h: Int, val bait: Long, val catatan: String, val fps: Int = 0)

/** Bentuk video yang akan dibuat: ukuran keluar, ukuran kerja sebelum HD, dan jumlah gambar per detik. */
class Rencana(val w: Int, val h: Int, val kw: Int, val kh: Int, val fps: Int, val gerak: Boolean, val hd: Boolean) {
    val besar get() = w > kw
    companion object {
        private fun genap(x: Float) = (x / 2).roundToInt() * 2
        /** Sisi pendek hasil. HD menaikkan yang di bawah 1080 paling banyak dua kali; YouTube mendapat 1440p karena di sana kompresinya lebih lembut. */
        fun sisi(pendek: Int, hd: Boolean, t: Tujuan): Int {
            val puncak = if (t.sisi > 0) t.sisi else if (t == Tujuan.YOUTUBE) 1440 else 1080
            return if (pendek > puncak) (if (t.sisi > 0) t.sisi else pendek) else if (!hd) pendek else min(puncak, pendek * 2)
        }
        fun buat(s: Sumber, hd: Boolean, gerak: Boolean, t: Tujuan, bisa: (Int, Int, Int) -> Boolean = Penyandi::bisa): Rencana {
            val p = min(s.w, s.h); val asal = max(5, s.fps.roundToInt()); val naik = gerak && s.video && s.fps < 50f; val f = if (naik) 60 else asal
            fun coba(z: Int, f: Int, naik: Boolean): Rencana { val k = z / p.toFloat(); val q = min(1f, k); return Rencana(genap(s.w * k), genap(s.h * k), genap(s.w * q), genap(s.h * q), f, naik, hd) }
            val z = sisi(p, hd, t); val pilihan = listOf(coba(z, f, naik), coba(min(z, max(1080, min(p, z))), f, naik), coba(max(min(z, p), z * 4 / 5), f, naik), coba(max(min(z, p), z * 2 / 3), f, naik), coba(min(z, p), f, naik), coba(min(z, p), asal, false))
            return if (!s.video) pilihan[0] else pilihan.firstOrNull { bisa(it.w, it.h, it.fps) } ?: pilihan.last()
        }
    }
}

/** Kemampuan pembuat video di HP ini. */
object Penyandi {
    private val daftar by lazy { runCatching { android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder && MimeTypes.VIDEO_H264 in it.supportedTypes }.mapNotNull { it.getCapabilitiesForType(MimeTypes.VIDEO_H264).videoCapabilities } }.getOrDefault(emptyList()) }
    fun bisa(w: Int, h: Int, fps: Int) = daftar.isEmpty() || daftar.any { v -> runCatching { v.areSizeAndRateSupported(w, h, fps.toDouble()) }.getOrDefault(false) }
}

@OptIn(UnstableApi::class)
private class EfekWarna(private val resep: Resep, private val kuat: Float, private val lw: Int, private val lh: Int) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = object : BaseGlShaderProgram(useHdr, 1) {
        private val mesin = Mesin(resep, kuat)
        override fun configure(w: Int, h: Int): Size { mesin.siap(w, h); return Size(w, h) }
        override fun drawFrame(tex: Int, us: Long) = try { mesin.gambar(tex, us / 1e6f); Intip.ambil(lw, lh, us) } catch (e: IllegalStateException) { throw VideoFrameProcessingException(e, us) }
        override fun release() { super.release(); mesin.bebas() }
    }
}

@OptIn(UnstableApi::class)
private class EfekStabil(private val k: Koreksi, private val rasio: Float) : MatrixTransformation {
    override fun getMatrix(us: Long): Matrix {
        val i = k.di(us); val t = k.besar[i]; val c = (t * cos(k.putar[i])).toFloat(); val s = (t * sin(k.putar[i])).toFloat()
        // Koordinat layar -1..1 dengan sumbu y ke atas.
        return Matrix().apply { setValues(floatArrayOf(c, s / rasio, (2 * k.dx[i]).toFloat(), -s * rasio, c, (-2 * k.dy[i]).toFloat(), 0f, 0f, 1f)) }
    }
}

@OptIn(UnstableApi::class)
object Olah {
    suspend fun jalan(c: Context, s: Sumber, p: Pilihan, maju: (String, Float) -> Unit): Hasil {
        val dir = File(c.cacheDir, "hasil").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val nama = "Vickith_" + java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
        if (!s.video) return withContext(Dispatchers.Default) {
            maju("Mempercantik foto", .2f)
            val sisi = if (p.tujuan.sisi == 0) 4096 else if (p.tujuan == Tujuan.WHATSAPP) 1600 else 2048
            var b = Media.foto(c, s.uri, sisi); if (p.hd) b = tajamkan(c, b, if (max(b.width, b.height) * 2 <= sisi && min(b.width, b.height) < 1400) 2f else 1f, s.resep!!); if (p.warna) b = Mesin.gambar(b, s.resep!!, p.kuat)
            maju("Menyimpan", .8f); val f = File(dir, "$nama.jpg"); f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, if (p.tujuan.sisi == 0) 96 else 90, it) }
            Hasil(f, false, b.width, b.height, f.length(), "")
        }
        var catatan = ""; val efek = ArrayList<Effect>(); val awal = if (p.stabil) .35f else 0f
        if (p.stabil) {
            val k = withContext(Dispatchers.Default) { Media.ukurGetar(c, s.uri, s.durasiUs, { !isActive }) { maju("Mengukur getaran", it * awal) } }
            catatan = if (k.aktif) "Getaran diredam, gambar diperbesar ${((k.zoom - 1) * 100).roundToInt()}%" else "Peredam tidak dipakai: ${k.alasan}"
            if (k.aktif) efek.add(EfekStabil(k, s.w / s.h.toFloat()))
        }
        val t = p.tujuan; val r = Rencana.buat(s, p.hd, p.gerak, t); val w = r.w; val h = r.h; val derau = s.resep!!.situasi.noise
        // Dibersihkan dan dilengkapi geraknya di ukuran asli, baru diperbesar: cepat, dan jaring HD menerima gambar yang bersih.
        efek.add(Presentation.createForWidthAndHeight(r.kw, r.kh, Presentation.LAYOUT_SCALE_TO_FIT))
        if (r.gerak || p.hd) efek.add(EfekGerak(r.gerak, p.hd, derau, !p.hd && !p.warna)); if (p.hd) efek.add(EfekHD(w, h, derau, !p.warna)); if (p.warna) efek.add(EfekWarna(s.resep!!, p.kuat, w, h))
        var laju = t.bitrate(w, h, r.fps.toFloat()); val detik = s.durasiUs / 1e6
        // Sisakan ruang untuk suara dan pembungkus file.
        if (t.batas > 0 && detik > 0) laju = min(laju, ((t.batas * .90 * 8 / detik) - 200_000).toInt()).coerceAtLeast(300_000)
        val f = File(dir, "$nama.mp4")
        for (ulang in 0..2) {
            ekspor(c, s, efek, laju, r.fps, f) { maju(if (ulang == 0) namaKerja(p.hd, r.gerak, p.warna) else "Merapikan ukuran file", awal + it * (1 - awal)) }
            if (t.batas == 0L || f.length() <= t.batas || laju <= 300_000) break
            laju = (laju * (t.batas * .92 / f.length())).toInt().coerceAtLeast(300_000)
        }
        if (t.batas > 0 && f.length() > t.batas) catatan = listOf(catatan, "Video terlalu panjang untuk 16 MB; potong videonya dulu").filter { it.isNotEmpty() }.joinToString("\n")
        return Hasil(f, true, w, h, f.length(), catatan, r.fps)
    }

    private fun namaKerja(hd: Boolean, gerak: Boolean, warna: Boolean) = when { hd && gerak -> "Menajamkan dan melengkapi gerak"; hd -> "Menajamkan gambar"; gerak -> "Melukis frame di antara gerak"; warna -> "Mempercantik warna"; else -> "Menyusun video" }

    /** HD untuk satu gambar. */
    fun tajamkan(c: Context, b: Bitmap, kali: Float, r: Resep): Bitmap { val w = (b.width * kali).roundToInt(); val h = (b.height * kali).roundToInt(); return Alat.potret(b, w, h) { t -> val a = Alat(c); Tajam(a, b.width, b.height, w, h, r.situasi.noise, 1f).gambar(t); a.bebas() } }

    /** Pratinjau jujur: gambar contoh melewati mesin yang sama dengan videonya. */
    fun pratinjau(c: Context, s: Sumber) {
        val b = s.contoh!!; val r = s.resep!!; val k = (Rencana.sisi(min(s.w, s.h), true, Tujuan.PENUH) / min(b.width, b.height).toFloat()).coerceIn(1f, 2f)
        s.tajam = runCatching { tajamkan(c, b, k, r) }.getOrNull(); s.berwarna = Mesin.gambar(b, r, 1f); s.lengkap = s.tajam?.let { Mesin.gambar(it, r, 1f) }
    }

    /** Media3 mengira hasilnya punya laju yang sama dengan sumber; pembuat video perlu tahu angka yang sebenarnya supaya bitratenya pas. */
    private class PabrikLaju(private val asal: Codec.EncoderFactory, private val fps: Int) : Codec.EncoderFactory {
        override fun createForAudioEncoding(format: Format, log: android.media.metrics.LogSessionId?): Codec = asal.createForAudioEncoding(format, log)
        override fun audioNeedsEncoding() = asal.audioNeedsEncoding()
        override fun videoNeedsEncoding() = true
        override fun createForVideoEncoding(format: Format, log: android.media.metrics.LogSessionId?): Codec = asal.createForVideoEncoding(format.buildUpon().setFrameRate(fps.toFloat()).build(), log)
    }

    private suspend fun ekspor(c: Context, s: Sumber, efek: List<Effect>, laju: Int, fps: Int, f: File, maju: (Float) -> Unit) = withContext(Dispatchers.Main) {
        Intip.konteksBaru()
        coroutineScope {
            suspendCancellableCoroutine<Unit> { k ->
                val x = Transformer.Builder(c).setVideoMimeType(MimeTypes.VIDEO_H264).setMaxDelayBetweenMuxerSamplesMs(180_000)
                    .setEncoderFactory(PabrikLaju(DefaultEncoderFactory.Builder(c).setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(laju).build()).build(), fps))
                    .setVideoFrameProcessorFactory(DefaultVideoFrameProcessor.Factory.Builder().setSdrWorkingColorSpace(DefaultVideoFrameProcessor.WORKING_COLOR_SPACE_ORIGINAL).build())
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, r: ExportResult) { if (k.isActive) k.resume(Unit) }
                        override fun onError(composition: Composition, r: ExportResult, e: ExportException) { if (k.isActive) k.resumeWithException(e) }
                    }).build()
                val item = EditedMediaItem.Builder(MediaItem.fromUri(s.uri)).setEffects(Effects(emptyList(), efek)).build()
                val komposisi = Composition.Builder(EditedMediaItemSequence.Builder(item).build()).setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL).build()
                x.start(komposisi, f.path)
                val h = ProgressHolder(); val j = launch { while (isActive) { val dilukis = efek.any { it is EfekGerak || it is EfekHD || it is EfekWarna }
                    if (dilukis) { if (Intip.sampaiUs >= 0) maju((Intip.sampaiUs / max(1f, s.durasiUs.toFloat())).coerceIn(0f, .99f)) } else if (x.getProgress(h) == Transformer.PROGRESS_STATE_AVAILABLE) maju(min(h.progress, 99) / 100f); delay(120) } }
                k.invokeOnCancellation { j.cancel(); android.os.Handler(android.os.Looper.getMainLooper()).post { x.cancel() } }
                selesai = j
            }
            selesai?.cancel(); selesai = null
        }
    }
    private var selesai: Job? = null
}
