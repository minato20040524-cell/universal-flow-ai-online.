package app.nexusstudio.vickith

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES30.*
import androidx.annotation.OptIn
import androidx.media3.common.*
import androidx.media3.common.util.*
import androidx.media3.effect.*
import java.nio.ByteBuffer
import java.util.concurrent.Executor
import kotlin.math.*

private fun f(vararg v: Float) = v

/** Mengintip hasil yang sedang dikerjakan untuk layar proses, beberapa kali per detik. */
object Intip {
    /** Gambar kecil terbaru, baris bawah lebih dulu dibalik sehingga tegak. */
    @Volatile var gambar: Bitmap? = null; @Volatile var nyala = false
    /** Waktu frame terakhir yang selesai dilukis: inilah kemajuan yang sebenarnya. Media3 menghitung bagian yang baru dibaca, jadi angkanya melompat jauh di depan. */
    @Volatile var sampaiUs = -1L
    private var lalu = 0L; private var fbo = 0; private var tex = 0
    fun mulai() { gambar = null; konteksBaru() }
    /** Tiap ekspor punya konteks GPU sendiri, jadi kanvas yang lama tidak berlaku lagi. */
    fun konteksBaru() { sampaiUs = -1; lalu = 0; fbo = 0; tex = 0 }
    /** Dipanggil saat hasil akhir baru saja digambar ke kanvas aktif berukuran [w] x [h]. */
    fun ambil(w: Int, h: Int, us: Long) {
        sampaiUs = max(sampaiUs, us)
        val kini = System.nanoTime(); if (!nyala || kini - lalu < 450_000_000) return; lalu = kini
        val s = min(1f, 720f / max(w, h)); val a = max(2, (w * s).roundToInt()); val b = max(2, (h * s).roundToInt()); val dari = IntArray(1); glGetIntegerv(GL_FRAMEBUFFER_BINDING, dari, 0)
        // Diperkecil bertahap lewat mipmap akan butuh kanvas penuh; satu lompatan linear cukup untuk gambar sekecil ini.
        val id = IntArray(1); if (fbo == 0) { tex = Mesin.tekstur(a, b); glGenFramebuffers(1, id, 0); fbo = id[0]; glBindFramebuffer(GL_FRAMEBUFFER, fbo); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0) }
        glBindFramebuffer(GL_READ_FRAMEBUFFER, dari[0]); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, fbo); glBlitFramebuffer(0, 0, w, h, 0, 0, a, b, GL_COLOR_BUFFER_BIT, GL_LINEAR)
        val buf = ByteBuffer.allocateDirect(a * b * 4); glBindFramebuffer(GL_FRAMEBUFFER, fbo); glReadPixels(0, 0, a, b, GL_RGBA, GL_UNSIGNED_BYTE, buf); glBindFramebuffer(GL_FRAMEBUFFER, dari[0]); glBindTexture(GL_TEXTURE_2D, 0); while (glGetError() != 0) { /* gambar intip boleh gagal, videonya tidak */ }
        val m = Bitmap.createBitmap(a, b, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(buf) }
        gambar = Bitmap.createBitmap(m, 0, 0, a, b, android.graphics.Matrix().apply { setScale(1f, -1f) }, false)
    }
}

/**
 * HD: jaring kecil yang dilatih khusus mengembalikan serat halus sambil memperbesar dua kali, lalu penajam yang
 * hanya menyentuh terang. Warna dan kontras keseluruhan tidak berubah.
 */
class Tajam(private val a: Alat, private val w: Int, private val h: Int, private val lw: Int, private val lh: Int, derau: Double, private val kuat: Float) {
    private val besar = lw > w * 1.02f && a.pecahan
    private val f0 = if (besar) a.kanvas(w, h, apung = true, dua = true) else null; private val f1 = if (besar) a.kanvas(w, h, apung = true, dua = true) else null; private val sisa = if (besar) a.kanvas(w, h, apung = true) else null
    private val tengah = a.kanvas(lw, lh); private val n = (max(1.2, derau * 1.5) / 255).toFloat()
    /** Menggambar [tex] ke kanvas aktif. */
    fun gambar(tex: Int) = a.rapi {
        if (besar) {
            var x = f0!!; var y = f1!!; a.lewat("jaring0", x, listOf("t" to tex))
            for (i in 1..LAPIS) { a.lewat("jaring$i", y, listOf("t" to x.t, "t2" to x.t2)); val z = x; x = y; y = z }
            a.lewat("jaring${LAPIS + 1}", sisa, listOf("t" to x.t, "t2" to x.t2)); a.lewat("rakit", tengah, listOf("t" to tex, "sisa" to sisa!!.t), "kuat" to f(kuat))
        } else a.lewat("salin", tengah, listOf("t" to tex))
        val s = if (besar) lw / w.toFloat() else 1f
        a.lewat("tajam", null, listOf("t" to tengah.t), "px" to f(1f / lw, 1f / lh), "jari" to f(max(1f, .75f * s)), "kuat" to f((if (besar) .30f else .55f) * kuat), "n" to f(n))
    }
    companion object { const val LAPIS = 4 }
}

@OptIn(UnstableApi::class)
class EfekHD(private val lw: Int, private val lh: Int, private val derau: Double, private val akhir: Boolean) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = object : BaseGlShaderProgram(useHdr, 1) {
        private val a = Alat(context); private var t: Tajam? = null
        override fun configure(w: Int, h: Int): Size { a.bebas(); t = Tajam(a, w, h, lw, lh, derau, 1f); return Size(lw, lh) }
        override fun drawFrame(tex: Int, us: Long) = try { t!!.gambar(tex); Mesin.periksa("hd"); if (akhir) Intip.ambil(lw, lh, us) else Unit } catch (e: IllegalStateException) { throw VideoFrameProcessingException(e, us) }
        override fun release() { super.release(); a.bebas() }
    }
}

/** Mesin gerak: melacak ke mana tiap bagian gambar berpindah, lalu melukis frame yang tidak pernah terekam di antaranya. */
class PelacakGerak(private val a: Alat, val w: Int, val h: Int) {
    class Bingkai(val warna: Kanvas, val abu: List<Kanvas>, val lereng: List<Kanvas>) { var us = 0L }
    private val ukuran = ArrayList<Pair<Int, Int>>().apply { val z = min(1f, 512f / max(w, h)); var x = max(16, (w * z).roundToInt()); var y = max(16, (h * z).roundToInt()); while (min(x, y) >= 9 && size < 6) { add(x to y); x = (x + 1) / 2; y = (y + 1) / 2 } }
    private val ukA = f(ukuran[0].first.toFloat(), ukuran[0].second.toFloat()); private val px = f(1f / w, 1f / h); private val px0 = f(1 / ukA[0], 1 / ukA[1])
    fun bingkai() = Bingkai(a.kanvas(w, h), ukuran.map { a.kanvas(it.first, it.second, true) }, ukuran.map { a.kanvas(it.first, it.second, true) })
    private fun lapis() = ukuran.map { (x, y) -> a.kanvas(x, y, true) }
    private val m1 = lapis(); private val m2 = lapis(); private val r1 = lapis(); private val r2 = lapis(); private val peta = a.kanvas(ukuran[0].first, ukuran[0].second, true); private val peta2 = a.kanvas(ukuran[0].first, ukuran[0].second, true); private val tutup = a.kanvas(ukuran[0].first, ukuran[0].second, true)
    private val kotak = a.kanvas(16, 16); private val baca = ByteBuffer.allocateDirect(16 * 16 * 4); private val bersih = a.kanvas(w, h)
    private val maju get() = m1[0]; private val mundur get() = r1[0]

    fun isi(b: Bingkai, tex: Int, us: Long) {
        b.us = us; a.lewat("salin", b.warna, listOf("t" to tex))
        for (i in ukuran.indices) { val p = f(1f / ukuran[i].first, 1f / ukuran[i].second); a.lewat("abu", b.abu[i], listOf("t" to if (i == 0) b.warna.t else b.abu[i - 1].t), "px" to p); a.lewat("lereng", b.lereng[i], listOf("t" to b.abu[i].t), "px" to p) }
    }
    private fun lacak(x: Bingkai, y: Bingkai, k1: List<Kanvas>, k2: List<Kanvas>) {
        for (l in ukuran.indices.reversed()) {
            val s = f(1f / (1 shl l)); val uk = f(ukuran[l].first.toFloat(), ukuran[l].second.toFloat()); val g = min(l + 1, ukuran.lastIndex); val p = f(1 / uk[0], 1 / uk[1]); val puncak = l == ukuran.lastIndex
            a.lewat("lacak", k1[l], listOf("A" to x.lereng[l].t, "B" to y.lereng[l].t, "kasar" to if (puncak) x.lereng[l].t else k1[l + 1].t), "uk" to uk, "ukKasar" to f(ukuran[g].first.toFloat(), ukuran[g].second.toFloat()), "s" to s, "awal" to f(if (puncak) 1f else 0f))
            a.lewat("rukun", k2[l], listOf("t" to k1[l].t, "A" to x.lereng[l].t), "px" to p, "s" to s); a.lewat("rukun", k1[l], listOf("t" to k2[l].t, "A" to x.lereng[l].t), "px" to p, "s" to s)
        }
    }
    /** Gerak dari [x] ke [y] dan sebaliknya. */
    fun alir(x: Bingkai, y: Bingkai) { lacak(x, y, m1, m2); lacak(y, x, r1, r2) }

    /** Selisih [x] dan [y]: rata-rata seluruh gambar, lalu petak yang paling berbeda (0..1). */
    fun beda(x: Bingkai, y: Bingkai): Pair<Float, Float> { a.lewat("beda", kotak, listOf("a" to x.abu[0].t, "b" to y.abu[0].t)); val v = angka(); return v.average().toFloat() to v.max() }
    private fun angka(): FloatArray { glBindFramebuffer(GL_FRAMEBUFFER, kotak.f); baca.clear(); glReadPixels(0, 0, 16, 16, GL_RGBA, GL_UNSIGNED_BYTE, baca); return FloatArray(256) { ((baca.get(it * 4).toInt() and 255) + (baca.get(it * 4 + 1).toInt() and 255) / 255f) / 255f } }

    /** Membersihkan bintik [y] dengan bantuan frame sebelumnya. */
    fun bersihkan(x: Bingkai, y: Bingkai, kuat: Float, n: Float) {
        a.lewat("bersih", bersih, listOf("f1" to y.warna.t, "lalu" to x.warna.t, "mundur" to mundur.t, "maju" to maju.t), "ukA" to ukA, "px" to px, "kuat" to f(kuat), "n" to f(n)); a.lewat("salin", y.warna, listOf("t" to bersih.t))
    }
    fun salin(x: Bingkai, ke: Kanvas) = a.lewat("salin", ke, listOf("t" to x.warna.t))
    /** Frame pada saat [T] di antara [x] (0) dan [y] (1). */
    fun sela(x: Bingkai, y: Bingkai, T: Float, ke: Kanvas) { petakan(x, y, T); a.lewat("sela", ke, listOf("f0" to x.warna.t, "f1" to y.warna.t, "peta" to peta2.t, "tutup" to tutup.t), "ukA" to ukA, "px" to px, "T" to f(T)) }
    private fun petakan(x: Bingkai, y: Bingkai, T: Float) {
        a.lewat("pilih", peta, listOf("maju" to maju.t, "mundur" to mundur.t, "a0" to x.lereng[0].t, "a1" to y.lereng[0].t), "ukA" to ukA, "T" to f(T))
        a.lewat("rukun", peta2, listOf("t" to peta.t, "A" to peta.t), "px" to px0, "s" to f(1f)); a.lewat("tutup", tutup, listOf("maju" to maju.t, "mundur" to mundur.t, "peta" to peta2.t), "ukA" to ukA, "T" to f(T))
    }
    /** Seberapa banyak bagian gambar yang geraknya tidak masuk akal (0..1). */
    fun ragu(x: Bingkai, y: Bingkai): Float { petakan(x, y, .5f); a.lewat("ragu", kotak, listOf("t" to tutup.t)); return angka().average().toFloat() }
}

/** Keputusan mesin gerak, terpisah dari GPU supaya bisa diuji. */
class IramaGerak(private val penuh: Boolean) {
    private var awal = -1L; private var ke = 0L; private var gerak = 0f
    /** Waktu keluar berikutnya. */
    private fun waktu(k: Long) = awal + k * 1_000_000 / 60
    fun mulai(us: Long) { awal = us; ke = 1 }
    /** Frame kembar: rekaman lama atau hasil unduhan sering mengulang gambar yang sama, dan itu yang membuat gerak patah. */
    fun kembar(petak: Float, jeda: Long): Boolean {
        val k = penuh && jeda < 145_000 && petak < min(.024f, max(.0022f, gerak * .25f)); if (!k) gerak = if (gerak == 0f) petak else gerak + (petak - gerak) * .25f; return k
    }
    /** Ganti adegan: gambarnya berbeda dan geraknya tidak bisa dilacak. */
    fun potong(rata: Float, ragu: Float) = rata > .05f && ragu > .40f
    /** Semua waktu keluar sampai [us]. */
    fun sampai(us: Long): List<Long> { if (!penuh) return listOf(us); val r = ArrayList<Long>(); while (waktu(ke) <= us + 500) r.add(waktu(ke++)); return r }
}

/** Menaikkan video ke 60 frame per detik dan membersihkan bintiknya. Satu frame masuk bisa menghasilkan beberapa frame keluar. */
@OptIn(UnstableApi::class)
class EfekGerak(private val penuh: Boolean, private val bersih: Boolean, private val derau: Double, private val akhir: Boolean) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = Program(context)
    private inner class Program(c: Context) : GlShaderProgram {
        private val alat = Alat(c); private var masuk = object : GlShaderProgram.InputListener {} as GlShaderProgram.InputListener; private var keluar = object : GlShaderProgram.OutputListener {} as GlShaderProgram.OutputListener
        private var galat: Pair<Executor, GlShaderProgram.ErrorListener>? = null
        private var p: PelacakGerak? = null; private lateinit var a: PelacakGerak.Bingkai; private lateinit var b: PelacakGerak.Bingkai; private var ada = false; private var irama = IramaGerak(penuh)
        private val kolam = ArrayList<Pair<GlTextureInfo, Kanvas>>(); private val kosong = ArrayDeque<Pair<GlTextureInfo, Kanvas>>()
        private val antre = ArrayDeque<Long>(); private var tukar = false; private var loncat = false; private var kembarUs = 0L; private var tamat = false; private var tunggu = false; private var sibuk = false

        override fun setInputListener(l: GlShaderProgram.InputListener) { masuk = l; l.onReadyToAcceptInputFrame() }
        override fun setOutputListener(l: GlShaderProgram.OutputListener) { keluar = l }
        override fun setErrorListener(e: Executor, l: GlShaderProgram.ErrorListener) { galat = e to l }
        private inline fun jaga(k: () -> Unit) = try { k() } catch (e: Exception) { galat?.let { (x, l) -> x.execute { l.onError(VideoFrameProcessingException.from(e)) } } ?: Unit }

        override fun queueInputFrame(g: GlObjectsProvider, t: GlTextureInfo, us: Long) = jaga {
            alat.rapi {
                if (p?.let { it.w == t.width && it.h == t.height } != true) {
                    alat.bebas(); p = PelacakGerak(alat, t.width, t.height).also { a = it.bingkai(); b = it.bingkai() }; ada = false; kolam.clear(); kosong.clear()
                    repeat(3) { val k = alat.kanvas(t.width, t.height); kolam.add(GlTextureInfo(k.t, k.f, C.INDEX_UNSET, k.w, k.h) to k) }; kosong.addAll(kolam)
                }
                terima(p!!, t.texId, us); Mesin.periksa("gerak")
            }
            masuk.onInputFrameProcessed(t); tunggu = true; alirkan()
        }
        private fun terima(p: PelacakGerak, tex: Int, us: Long) {
            p.isi(b, tex, us)
            if (!ada) { ada = true; irama.mulai(us); antre.add(us); loncat = true; tukar = true; a.us = us; return }
            val (rata, petak) = p.beda(a, b); if (irama.kembar(petak, us - a.us)) { kembarUs = us; return }
            p.alir(a, b); loncat = us - a.us > 200_000 || irama.potong(rata, p.ragu(a, b))
            if (bersih && !loncat) p.bersihkan(a, b, .62f, (max(1.0, derau) * 1.7 / 255).toFloat())
            antre.addAll(irama.sampai(us)); tukar = true; kembarUs = 0
        }
        /** Mengeluarkan frame selama masih ada kanvas kosong; dilanjutkan saat kanvas dikembalikan. */
        private fun alirkan() {
            if (sibuk) return; sibuk = true
            try {
                while (antre.isNotEmpty() && kosong.isNotEmpty()) {
                    val us = antre.removeFirst(); val k = kosong.removeFirst(); val T = if (b.us > a.us && tukar) ((us - a.us) / (b.us - a.us).toFloat()).coerceIn(0f, 1f) else 1f
                    alat.rapi {
                        // Frame asli dipakai apa adanya bila waktunya sudah tepat.
                        if (!tukar) p!!.salin(a, k.second) else if (loncat || T < .05f || T > .95f) p!!.salin(if (T < .5f) a else b, k.second) else p!!.sela(a, b, T, k.second)
                        if (akhir) { glBindFramebuffer(GL_FRAMEBUFFER, k.second.f); Intip.ambil(k.second.w, k.second.h, us) }
                    }
                    Mesin.periksa("sela"); keluar.onOutputFrameAvailable(k.first, us)
                }
                if (antre.isNotEmpty()) return
                if (tukar) { val x = a; a = b; b = x; tukar = false }
                if (tamat) { tamat = false; tunggu = false; ada = false; irama = IramaGerak(penuh); keluar.onCurrentOutputStreamEnded(); masuk.onReadyToAcceptInputFrame() } else if (tunggu) { tunggu = false; masuk.onReadyToAcceptInputFrame() }
            } finally { sibuk = false }
        }
        override fun releaseOutputFrame(t: GlTextureInfo) = jaga { kolam.firstOrNull { it.first === t }?.let { if (it !in kosong) kosong.add(it) }; alirkan() }
        override fun signalEndOfCurrentInputStream() = jaga {
            // Video yang berakhir dengan gambar kembar tetap sepanjang aslinya.
            if (kembarUs > 0 && antre.isEmpty()) antre.addAll(irama.sampai(kembarUs)); kembarUs = 0; tamat = true; tunggu = false; alirkan()
        }
        override fun flush() { antre.clear(); tukar = false; ada = false; tamat = false; tunggu = false; kembarUs = 0; irama = IramaGerak(penuh); kosong.clear(); kosong.addAll(kolam); masuk.onFlush(); masuk.onReadyToAcceptInputFrame() }
        override fun release() { alat.bebas(); kolam.clear(); kosong.clear() }
    }
}
