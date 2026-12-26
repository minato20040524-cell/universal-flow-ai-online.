package app.nexusstudio.vickith

import android.content.*
import android.graphics.*
import android.media.*
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.File
import kotlin.math.*

class Sumber(val uri: Uri, val video: Boolean, val w: Int, val h: Int, val durasiUs: Long, val fps: Float, val bait: Long, val dariVelkith: Boolean) {
    var contoh: Bitmap? = null; var resep: Resep? = null
    /** Pratinjau: hanya HD, hanya warna, lalu keduanya. */
    var tajam: Bitmap? = null; var berwarna: Bitmap? = null; var lengkap: Bitmap? = null
    fun dasar(hd: Boolean) = (if (hd) tajam else contoh) ?: contoh!!
    fun hasil(hd: Boolean) = (if (hd) lengkap else berwarna) ?: contoh!!
}

enum class Tujuan(val nama: String, val ket: String, val sisi: Int, val batas: Long, val bitrate: (Int, Int, Float) -> Int) {
    PENUH("Kualitas penuh", "Paling tajam yang bisa", 0, 0, { w, h, f -> (w * h * f * .20).toInt().coerceIn(4_000_000, 60_000_000) }),
    WHATSAPP("WhatsApp", "720p, paling besar 16 MB", 720, 16_000_000, { w, h, f -> (w * h * f * .13).toInt().coerceIn(1_500_000, 5_000_000) }),
    FACEBOOK("FB / IG / TikTok", "1080p, siap unggah", 1080, 0, { w, h, f -> (w * h * f * .16).toInt().coerceIn(4_000_000, 18_000_000) }),
    YOUTUBE("YouTube", "Sampai 1440p, bitrate tinggi", 0, 0, { w, h, f -> (w * h * f * .24).toInt().coerceIn(8_000_000, 68_000_000) }),
}

object Media {
    fun baca(c: Context, uri: Uri, dariVelkith: Boolean): Sumber {
        val mime = c.contentResolver.getType(uri) ?: ""
        val bait = c.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else 0L } ?: 0L
        if (mime.startsWith("image/")) {
            val b = foto(c, uri, 1600)
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; c.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o) }
            val tegak = (b.width < b.height) == (o.outWidth < o.outHeight)
            return Sumber(uri, false, if (tegak) o.outWidth else o.outHeight, if (tegak) o.outHeight else o.outWidth, 0, 0f, bait, dariVelkith).apply { contoh = b; resep = racik(listOf(b)) }
        }
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(c, uri)
            fun m(k: Int) = r.extractMetadata(k)
            var w = m(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: error("File ini bukan video yang bisa dibaca"); var h = m(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)!!.toInt()
            if ((m(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0) % 180 != 0) { val t = w; w = h; h = t }
            val us = (m(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000
            val n = if (Build.VERSION.SDK_INT >= 28) m(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull() ?: 0 else 0
            val fps = if (n > 0 && us > 0) (n * 1e6f / us).coerceIn(5f, 240f) else 30f
            val f = (0 until 8).mapNotNull { r.getFrameAtTime(us * (2 * it + 1) / 16, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }.distinctBy { b -> b.getPixel(b.width / 2, b.height / 2) to b.getPixel(b.width / 3, b.height / 3) }
            check(f.isNotEmpty()) { "Gambar video tidak bisa dibaca" }
            val jelas = f.filter { sebar(it) > 14 }.ifEmpty { f }
            val pilih = jelas.maxBy { sebar(it) }; val s = min(1f, 1600f / max(pilih.width, pilih.height))
            return Sumber(uri, true, w, h, us, fps, bait, dariVelkith).apply { resep = racik(jelas); contoh = argb(if (s < 1) Bitmap.createScaledBitmap(pilih, (pilih.width * s).toInt(), (pilih.height * s).toInt(), true) else pilih) }
        } finally { r.release() }
    }

    fun foto(c: Context, uri: Uri, maks: Int): Bitmap {
        val b = if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, i, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE; d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB)); val s = min(1f, maks / max(i.size.width, i.size.height).toFloat()); d.setTargetSize(max(1, (i.size.width * s).toInt()), max(1, (i.size.height * s).toInt()))
        } else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; c.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o) }
            var k = 1; while (max(o.outWidth, o.outHeight) / k > maks) k *= 2
            val m = c.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = k }) } ?: error("Foto tidak bisa dibaca")
            val p = c.contentResolver.openInputStream(uri)!!.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
            val g = when (p) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f }; if (g == 0f) m else Bitmap.createBitmap(m, 0, 0, m.width, m.height, Matrix().apply { postRotate(g) }, true)
        }
        return argb(b)
    }

    private fun argb(b: Bitmap) = if (b.config == Bitmap.Config.ARGB_8888) b else b.copy(Bitmap.Config.ARGB_8888, false)
    private fun kecil(b: Bitmap, s: Int): Bitmap { var q = b; while (max(q.width, q.height) > s * 2) q = Bitmap.createScaledBitmap(q, max(1, q.width / 2), max(1, q.height / 2), true); val k = s / max(q.width, q.height).toFloat(); return if (k < 1) Bitmap.createScaledBitmap(q, max(1, (q.width * k).toInt()), max(1, (q.height * k).toInt()), true) else q }
    private fun abu(p: Int) = ((p shr 16 and 255) * 299 + (p shr 8 and 255) * 587 + (p and 255) * 114) / 1000
    private fun sebar(b: Bitmap): Double { val q = kecil(b, 64); val p = IntArray(q.width * q.height); q.getPixels(p, 0, q.width, 0, 0, q.width, q.height); val r = p.sumOf { abu(it).toDouble() } / p.size; return sqrt(p.sumOf { (abu(it) - r).pow(2) } / p.size) }

    /** Mengukur beberapa cuplikan, lalu membuat resep warna yang cocok untuk situasinya. */
    @Suppress("DEPRECATION")
    fun racik(frames: List<Bitmap>): Resep {
        val semua = ArrayList<Int>(); val derau = ArrayList<Double>(); val wajah = ArrayList<Double>(); val o = DoubleArray(3)
        for (f in frames) {
            val q = argb(kecil(f, 160)); val p = IntArray(q.width * q.height); q.getPixels(p, 0, q.width, 0, 0, q.width, q.height); p.forEach { semua.add(it) }
            val g = argb(f); val a = IntArray(g.width * g.height); g.getPixels(a, 0, g.width, 0, 0, g.width, g.height); for (i in a.indices) a[i] = abu(a[i]); derau.add(Cerdas.derau(a, g.width, g.height))
            // Pencari wajah bawaan Android; lebarnya harus genap.
            var d = kecil(f, 640); d = Bitmap.createScaledBitmap(d, d.width and 1.inv(), d.height, true).copy(Bitmap.Config.RGB_565, false)
            val hasil = arrayOfNulls<FaceDetector.Face>(4); val n = runCatching { FaceDetector(d.width, d.height, 4).findFaces(d, hasil) }.getOrDefault(0)
            for (i in 0 until n) { val w = hasil[i] ?: continue; if (w.confidence() < .5f) continue
                val t = PointF(); w.getMidPoint(t); val e = w.eyesDistance(); if (e < 12) continue; val L = ArrayList<Double>(); var kulit = 0
                for (y in -2..6) for (x in -4..4) { val px = (t.x + x * e * .18f).toInt(); val py = (t.y + y * e * .2f).toInt(); if (px in 0 until d.width && py in 0 until d.height) { val c = d.getPixel(px, py); Cerdas.keLab(Color.red(c) / 255.0, Color.green(c) / 255.0, Color.blue(c) / 255.0, o); L.add(o[0]); val h = Math.toDegrees(atan2(o[2], o[1])); if (h > 15 && h < 95 && hypot(o[1], o[2]) > .015) kulit++ } }
                if (L.size > 20 && kulit > L.size * .6) wajah.add(L.sorted()[L.size / 2]) }
        }
        val w = if (wajah.isEmpty()) null else wajah.sorted()[wajah.size / 2]
        val m = Cerdas.ukur(semua.toIntArray(), w != null, derau.sorted()[derau.size / 2], w)
        return Resep(m, Cerdas.racik(m))
    }

    /** Menyimpan ke galeri, di folder Vickith. */
    fun simpan(c: Context, f: File, video: Boolean): Uri {
        val mime = if (video) "video/mp4" else "image/jpeg"; val dasar = if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val koleksi = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val v = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, f.name); put(MediaStore.MediaColumns.MIME_TYPE, mime) }
        if (Build.VERSION.SDK_INT >= 29) { v.put(MediaStore.MediaColumns.RELATIVE_PATH, "$dasar/Vickith"); v.put(MediaStore.MediaColumns.IS_PENDING, 1) }
        else { val d = File(Environment.getExternalStoragePublicDirectory(dasar), "Vickith").apply { mkdirs() }; @Suppress("DEPRECATION") v.put(MediaStore.MediaColumns.DATA, File(d, f.name).path) }
        val u = c.contentResolver.insert(koleksi, v) ?: error("Galeri menolak file")
        try { c.contentResolver.openOutputStream(u)!!.use { o -> f.inputStream().use { it.copyTo(o, 1 shl 18) } } } catch (e: Exception) { c.contentResolver.delete(u, null, null); throw e }
        if (Build.VERSION.SDK_INT >= 29) c.contentResolver.update(u, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return u
    }

    /** Membaca semua frame dalam ukuran kecil untuk mengukur getaran. */
    fun ukurGetar(c: Context, uri: Uri, durasiUs: Long, batal: () -> Boolean, maju: (Float) -> Unit): Koreksi {
        val x = MediaExtractor(); var k: MediaCodec? = null; val g = Getar()
        try {
            x.setDataSource(c, uri, null); val t = (0 until x.trackCount).first { x.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }; x.selectTrack(t); val f = x.getTrackFormat(t)
            val putar = if (f.containsKey(MediaFormat.KEY_ROTATION)) f.getInteger(MediaFormat.KEY_ROTATION) else 0
            f.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            k = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)!!).apply { configure(f, null, null, 0); start() }
            val info = MediaCodec.BufferInfo(); var habis = false; var diam = 0
            while (!batal()) {
                if (!habis) { val i = k.dequeueInputBuffer(5000); if (i >= 0) { val n = x.readSampleData(k.getInputBuffer(i)!!, 0); if (n < 0) { k.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); habis = true } else { k.queueInputBuffer(i, 0, n, x.sampleTime, 0); x.advance() } } }
                val o = k.dequeueOutputBuffer(info, 5000)
                if (o >= 0) { diam = 0; if (info.size > 0) k.getOutputImage(o)?.use { g.tambah(info.presentationTimeUs, abuDari(it, putar)) }; k.releaseOutputBuffer(o, false); maju((info.presentationTimeUs / max(1f, durasiUs.toFloat())).coerceIn(0f, 1f)); if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break } else if (habis && ++diam > 600) break
            }
        } finally { runCatching { k?.stop() }; k?.release(); x.release() }
        return g.koreksi()
    }

    private fun abuDari(m: Image, putar: Int): Abu {
        val p = m.planes[0]; val b = p.buffer; val rs = p.rowStride; val ps = p.pixelStride; val r = m.cropRect; val W = r.width(); val H = r.height(); val s = max(1f, max(W, H) / 416f); val w = (W / s).toInt(); val h = (H / s).toInt()
        val q = max(1, (s / 3).toInt()); val n = max(1, (s / q).toInt()); val baris = ByteArray(rs); val d = FloatArray(w * h); val dalam = p.pixelStride * 8
        val geser = if (Build.VERSION.SDK_INT >= 29 && m.format == ImageFormat.YCBCR_P010 || dalam > 8 && ps == 2) 1 else 0
        for (y in 0 until h) { val y0 = (y * s).toInt()
            for (j in 0 until n) { b.position((min(H - 1, y0 + j * q) + r.top) * rs); b.get(baris, 0, min(rs, b.remaining())); for (x in 0 until w) { val x0 = (x * s).toInt(); var t = 0; for (i in 0 until n) t += baris[(min(W - 1, x0 + i * q) + r.left) * ps + geser].toInt() and 255; d[y * w + x] += t } }
            for (x in 0 until w) d[y * w + x] /= (n * n).toFloat() }
        return when (putar) { 90 -> Abu(h, w, FloatArray(w * h) { val x = it % h; val y = it / h; d[(h - 1 - x) * w + y] }); 270 -> Abu(h, w, FloatArray(w * h) { val x = it % h; val y = it / h; d[x * w + w - 1 - y] }); 180 -> Abu(w, h, d.reversedArray()); else -> Abu(w, h, d) }
    }
}
