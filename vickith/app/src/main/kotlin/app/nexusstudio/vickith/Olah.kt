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

class Pilihan(val warna: Boolean, val kuat: Float, val stabil: Boolean, val tujuan: Tujuan)
class Hasil(val file: File, val video: Boolean, val w: Int, val h: Int, val bait: Long, val catatan: String)

@OptIn(UnstableApi::class)
private class EfekWarna(private val resep: Resep, private val kuat: Float) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = object : BaseGlShaderProgram(useHdr, 1) {
        private val mesin = Mesin(resep, kuat)
        override fun configure(w: Int, h: Int): Size { mesin.siap(w, h); return Size(w, h) }
        override fun drawFrame(tex: Int, us: Long) = try { mesin.gambar(tex, us / 1e6f) } catch (e: IllegalStateException) { throw VideoFrameProcessingException(e, us) }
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
            var b = Media.foto(c, s.uri, sisi); if (p.warna) b = Mesin.gambar(b, s.resep!!, p.kuat)
            maju("Menyimpan", .8f); val f = File(dir, "$nama.jpg"); f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, if (p.tujuan.sisi == 0) 96 else 90, it) }
            Hasil(f, false, b.width, b.height, f.length(), "")
        }
        var catatan = ""; val efek = ArrayList<Effect>(); val awal = if (p.stabil) .35f else 0f
        if (p.stabil) {
            val k = withContext(Dispatchers.Default) { Media.ukurGetar(c, s.uri, s.durasiUs, { !isActive }) { maju("Mengukur getaran", it * awal) } }
            catatan = if (k.aktif) "Getaran diredam, gambar diperbesar ${((k.zoom - 1) * 100).roundToInt()}%" else "Peredam tidak dipakai: ${k.alasan}"
            if (k.aktif) efek.add(EfekStabil(k, s.w / s.h.toFloat()))
        }
        val pendek = min(s.w, s.h); val t = p.tujuan; val skala = if (t.sisi in 1 until pendek) t.sisi / pendek.toFloat() else 1f
        val w = (s.w * skala / 2).roundToInt() * 2; val h = (s.h * skala / 2).roundToInt() * 2
        efek.add(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT))
        if (p.warna) efek.add(EfekWarna(s.resep!!, p.kuat))
        var laju = t.bitrate(w, h, s.fps); val detik = s.durasiUs / 1e6
        // Sisakan ruang untuk suara dan pembungkus file.
        if (t.batas > 0 && detik > 0) laju = min(laju, ((t.batas * .90 * 8 / detik) - 200_000).toInt()).coerceAtLeast(300_000)
        val f = File(dir, "$nama.mp4")
        for (ulang in 0..2) {
            ekspor(c, s, efek, laju, f) { maju(if (ulang == 0) "Mempercantik video" else "Merapikan ukuran file", awal + it * (1 - awal)) }
            if (t.batas == 0L || f.length() <= t.batas || laju <= 300_000) break
            laju = (laju * (t.batas * .92 / f.length())).toInt().coerceAtLeast(300_000)
        }
        if (t.batas > 0 && f.length() > t.batas) catatan = listOf(catatan, "Video terlalu panjang untuk 16 MB; potong videonya dulu").filter { it.isNotEmpty() }.joinToString("\n")
        return Hasil(f, true, w, h, f.length(), catatan)
    }

    private suspend fun ekspor(c: Context, s: Sumber, efek: List<Effect>, laju: Int, f: File, maju: (Float) -> Unit) = withContext(Dispatchers.Main) {
        coroutineScope {
            suspendCancellableCoroutine<Unit> { k ->
                val x = Transformer.Builder(c).setVideoMimeType(MimeTypes.VIDEO_H264).setMaxDelayBetweenMuxerSamplesMs(180_000)
                    .setEncoderFactory(DefaultEncoderFactory.Builder(c).setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(laju).build()).build())
                    .setVideoFrameProcessorFactory(DefaultVideoFrameProcessor.Factory.Builder().setSdrWorkingColorSpace(DefaultVideoFrameProcessor.WORKING_COLOR_SPACE_ORIGINAL).build())
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, r: ExportResult) { if (k.isActive) k.resume(Unit) }
                        override fun onError(composition: Composition, r: ExportResult, e: ExportException) { if (k.isActive) k.resumeWithException(e) }
                    }).build()
                val item = EditedMediaItem.Builder(MediaItem.fromUri(s.uri)).setEffects(Effects(emptyList(), efek)).build()
                val komposisi = Composition.Builder(EditedMediaItemSequence.Builder(item).build()).setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL).build()
                x.start(komposisi, f.path)
                val h = ProgressHolder(); val j = launch { while (isActive) { if (x.getProgress(h) == Transformer.PROGRESS_STATE_AVAILABLE) maju(min(h.progress, 99) / 100f); delay(200) } }
                k.invokeOnCancellation { j.cancel(); android.os.Handler(android.os.Looper.getMainLooper()).post { x.cancel() } }
                selesai = j
            }
            selesai?.cancel(); selesai = null
        }
    }
    private var selesai: Job? = null
}
