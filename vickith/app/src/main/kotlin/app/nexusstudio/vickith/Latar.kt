package app.nexusstudio.vickith

import android.content.Context
import android.graphics.*
import android.opengl.*
import android.opengl.GLES30.*
import android.os.Looper
import android.view.Choreographer
import android.view.TextureView
import androidx.compose.runtime.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Pilihan pengguna untuk latar, tersimpan di HP. */
object Selera {
    var opasitas by mutableFloatStateOf(.85f); var terang by mutableFloatStateOf(.55f); var ikut by mutableStateOf(true)
    private fun laci(c: Context) = c.getSharedPreferences("latar", Context.MODE_PRIVATE)
    fun baca(c: Context) = laci(c).let { opasitas = it.getFloat("opasitas", .85f); terang = it.getFloat("terang", .55f); ikut = it.getBoolean("ikut", true) }
    fun simpan(c: Context) = laci(c).edit().putFloat("opasitas", opasitas).putFloat("terang", terang).putBoolean("ikut", ikut).apply()
    /** Penggeser di tengah kira-kira sama dengan gambar aslinya. */
    val cahaya get() = .30f + 1.35f * terang
}

/** Keadaan latar untuk satu gambar. */
class Saat {
    val bingkai = FloatArray(4); val miring = FloatArray(2); var guncang = 0f; var jam = 0f; var angin = 0f; var redup = 1f; var opasitas = 1f; var terang = 1f
    /** Permata kerja: null bila tidak sedang memproses. */
    var tungku: Tungku? = null; val kotak = FloatArray(4); val permata = FloatArray(4); var muncul = 0f; var maju = 0f; var penuh = 0f
}

/**
 * Permata kerja. Layar videonya dilipat menjadi permata dengan pola yang sama seperti perpindahan ke Velkith, lalu
 * serpihnya lepas satu per satu dan terkunci di bingkai. Serpih yang sudah terkunci = kemajuan sebenarnya.
 */
class Tungku(val asli: Bitmap, hasil: Bitmap) {
    @Volatile var hasil: Bitmap = hasil
    val lepas = FloatArray(JUMLAH) { -99f }; private var jam = 0f; private var lepasBerikut = 0f; private val urut: IntArray; private var ke = 0
    init { val r = java.util.Random(7); urut = (0 until JUMLAH).sortedBy { -TITIK[it * 42 + 3] * 1.0 + r.nextFloat() * .42 }.toIntArray() }
    /** [maju] kemajuan 0..1. Serpih yang terlambat menyusul bergiliran, tidak sekaligus. */
    fun langkah(d: Float, maju: Float) {
        jam += d; lepasBerikut -= d; val tujuan = (maju.coerceIn(0f, 1f) * JUMLAH).toInt(); val tertinggal = tujuan - ke
        if (ke == 0 && jam < .1f && tertinggal > 8) while (ke < tujuan - 8) lepas[urut[ke++]] = jam - 9f
        while (ke < tujuan && lepasBerikut <= 0f) { lepas[urut[ke++]] = jam; lepasBerikut += if (tertinggal > 12) .018f else .06f }; if (lepasBerikut < 0f) lepasBerikut = 0f
    }
    /** Kemajuan terbang satu serpih: di bawah nol masih di permata, satu sudah terkunci. */
    fun saat(i: Int) = if (lepas[i] < -50f) -1f else ((jam - lepas[i]) / LAMA).coerceIn(0f, 1.2f)
    fun berikut(i: Int) = (ke until min(ke + 5, JUMLAH)).any { urut[it] == i }
    val terpasang get() = (0 until JUMLAH).count { saat(it) >= 1f }
    companion object {
        const val LAMA = 1.25f
        /** Potongan berlian yang sama dengan film perpindahan: 14 angka tiap sudut, 3 sudut tiap serpih. */
        val TITIK: FloatArray by lazy { jala() }; val JUMLAH by lazy { TITIK.size / 42 }
        private fun jala(): FloatArray {
            var z = 20040524; fun acak(): Float { z = (z * 1103515245 + 12345) and 0x7fffffff; return z / 2147483647f }
            val c = arrayOf(floatArrayOf(0f, 0f, .150f), floatArrayOf(.11f, .58f, .150f), floatArrayOf(.23f, .84f, .108f), floatArrayOf(.36f, 1f, .048f), floatArrayOf(.48f, .95f, .004f), floatArrayOf(.61f, .74f, -.052f), floatArrayOf(.74f, .50f, -.106f), floatArrayOf(.87f, .26f, -.160f), floatArrayOf(1f, 0f, -.215f)); val s = 8
            val baris = c.mapIndexed { b, (v, r, y) -> (if (b % 2 == 1) List(s + 1) { it / s.toFloat() } else listOf(0f) + List(s) { (it + .5f) / s } + 1f).map { x ->
                val a = (x - .5f) * 2 * PI.toFloat(); val q = r * .165f * if (b % 2 == 0 && (x == 0f || x == 1f)) cos(PI.toFloat() / s) else 1f; floatArrayOf(x, v, sin(a) * q * 3f, y * 3f, cos(a) * q * 3f) } }
            val d = ArrayList<Float>()
            fun segitiga(vararg t: FloatArray) { val m = FloatArray(5) { j -> (t[0][j] + t[1][j] + t[2][j]) / 3 }; val r = floatArrayOf(acak(), acak(), acak()); for (n in 0..2) { val e = t[n]; for (x in floatArrayOf(e[0], e[1], m[0], m[1], e[2], e[3], e[4], m[2], m[3], m[4], n.toFloat(), r[0], r[1], r[2])) d.add(x) } }
            for (b in 0 until c.size - 1) { val p = baris[b]; val q = baris[b + 1]; var i = 0; var j = 0
                while (i < p.size - 1 || j < q.size - 1) if (j == q.size - 1 || (i < p.size - 1 && p[i + 1][0] <= q[j + 1][0])) { segitiga(p[i], q[j], p[i + 1]); i++ } else { segitiga(p[i], q[j], q[j + 1]); j++ } }
            return d.toFloatArray()
        }
    }
}

/** Kanvas latar: menggambar di utas sendiri, satu gambar per detak layar, dan menurunkan resolusinya sendiri di HP lambat. */
class LatarView(c: Context, private val isi: (Saat, Long, Int, Int) -> Unit) : TextureView(c), TextureView.SurfaceTextureListener {
    private companion object { @Volatile var irama = Irama() }
    @Volatile private var jalan = false; @Volatile private var tampak = true; private var utas: Thread? = null; @Volatile private var putaran: Looper? = null; private var ulang = 0
    init { surfaceTextureListener = this; isOpaque = true }
    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = nyalakan(st, w, h)
    private fun nyalakan(st: SurfaceTexture, w: Int, h: Int) {
        jalan = true; utas = Thread({ try { gambar(st, w, h)
            // GPU kadang menarik kembali permukaannya saat aplikasi ke belakang. Selama kanvasnya masih ada, mulai lagi.
            post { if (jalan && isAvailable && ulang++ < 5) nyalakan(st, width, height) } } catch (e: Exception) { android.util.Log.w("Vickith", "latar tidak bisa digambar", e); Langit.siap = true; post { visibility = GONE } } }, "latar").apply { priority = Thread.MAX_PRIORITY; start() }
    }
    @Volatile private var ukuranBaru = false
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { ulang = 0; ukuranBaru = true }
    /** Gambar yang sudah dikirim tetapi belum tampil. Menggambar lebih cepat daripada layar memakainya hanya merebut GPU dari panel dan membuat keduanya patah. */
    private val antre = java.util.concurrent.atomic.AtomicInteger()
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) { antre.set(0) }
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { Langit.siap = false; jalan = false; putaran?.quit(); utas?.join(1500); utas = null; return true }
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); tampak = v == VISIBLE; if (!tampak) return; ulang = 0; val st = surfaceTexture; if (jalan && st != null && utas?.isAlive == false) nyalakan(st, width, height) }

    private fun gambar(st: SurfaceTexture, w: Int, h: Int) {
        ukuranBaru = false; val z = min(1f, 1440f / min(w, h)) * irama.skala; val lw = (w * z).roundToInt(); val lh = (h * z).roundToInt(); st.setDefaultBufferSize(lw, lh)
        val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); val v = IntArray(2); check(EGL14.eglInitialize(d, v, 0, v, 1)); val cfg = arrayOfNulls<EGLConfig>(1)
        check(EGL14.eglChooseConfig(d, intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_NONE), 0, cfg, 0, 1, v, 0) && v[0] > 0) { "EGL" }
        val c = EGL14.eglCreateContext(d, cfg[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0); val s = EGL14.eglCreateWindowSurface(d, cfg[0], st, intArrayOf(EGL14.EGL_NONE), 0)
        try {
            check(EGL14.eglMakeCurrent(d, s, s, c)) { "EGL" }; val lukis = LukisLatar(context); val saat = Saat()
            Looper.prepare(); putaran = Looper.myLooper(); val detak = Choreographer.getInstance(); var ke = 0; var sudah = false; var kirim = 0L; antre.set(0)
            val tiap = object : Choreographer.FrameCallback {
                override fun doFrame(ns: Long) {
                    if (!jalan || ukuranBaru) { Looper.myLooper()!!.quit(); return }
                    val hemat = Langit.hemat; if (Lipat.menutup && Langit.siap) { detak.postFrameCallbackDelayed(this, 16); return }
                    if (!tampak || (hemat == 3 && sudah)) { detak.postFrameCallbackDelayed(this, 80); return }
                    detak.postFrameCallback(this); if (antre.get() >= 2 && ns - kirim < 300_000_000) return; ke++; if (ke % irama.lompat(hemat) != 0) return
                    // Satuan layar tetap sama walau resolusi dalamnya turun.
                    isi(saat, ns, w, h); val ukur = irama.perlu(ke, hemat); val m = System.nanoTime(); lukis.gambar(saat, w, h, lw, lh)
                    // Menunggu GPU hanya untuk mengukur, sesekali. Sisanya CPU dan GPU bekerja bersamaan.
                    if (ukur) glFinish(); val biaya = (System.nanoTime() - m) / 1e6f
                    antre.incrementAndGet(); kirim = ns
                    if (!jalan || !EGL14.eglSwapBuffers(d, s)) { Looper.myLooper()!!.quit(); return }
                    Langit.siap = true; sudah = hemat > 0; if (ukur && irama.catat(biaya, w, h)) ukuranBaru = true
                    if (BuildConfig.DEBUG && ke % 60 == 0) android.util.Log.i("Vickith", "latar $ke, $biaya ms, $lw px")
                }
            }
            if (jalan) { detak.postFrameCallback(tiap); Looper.loop() }
        } finally { putaran = null; EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(d, s); EGL14.eglDestroyContext(d, c); EGL14.eglReleaseThread(); if (ukuranBaru) ulang = 0 }
    }
}

/**
 * Menurunkan resolusi latar hanya bila GPU benar-benar tidak sanggup. Yang dinilai ukuran-ukuran tercepatnya:
 * gambar yang lambat karena berebut GPU dengan panel tidak membuat latarnya ikut buram.
 */
class Irama {
    @Volatile var skala = 1f; private set; private val ukuran = FloatArray(16); private var n = 0; private var berat = false; private var tenang = 0
    /** Selama HP mengolah video, GPU sibuk dan ukurannya tidak adil. */
    fun perlu(ke: Int, hemat: Int) = hemat == 1 && ke > 20 && tenang < 4 && ke % 4 == 0
    /** Benar bila resolusinya baru saja diturunkan. */
    fun catat(biaya: Float, w: Int = 0, h: Int = 0): Boolean {
        ukuran[n++] = biaya; if (n < ukuran.size) return false; n = 0; ukuran.sort(); val b = ukuran[ukuran.size / 4]
        if (b <= 9f) { tenang++; return false }; tenang = 0; if (skala <= BAWAH) { berat = b > 13f; return false }
        skala = (skala * max(.8f, sqrt(7f / b))).coerceAtLeast(BAWAH); return true
    }
    /** Satu gambar tiap berapa detak: 30 yang rata lebih mulus daripada 45 yang tersendat. */
    fun lompat(hemat: Int) = if (hemat == 2 || berat) 2 else 1
    companion object { const val BAWAH = .6f }
}

private class LukisLatar(private val k: Context) {
    private val penuh = "#version 300 es\nout vec2 u;void main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));u=p;gl_Position=vec4(p*2.-1.,0.,1.);}"
    private class Program(val id: Int) { private val n = HashMap<String, Int>(); operator fun get(s: String) = n.getOrPut(s) { glGetUniformLocation(id, s) } }
    private fun baca(n: String) = k.assets.open("latar/$n").bufferedReader().use { it.readText() }
    private fun program(v: String, f: String): Program {
        val p = glCreateProgram(); val ok = IntArray(1)
        for ((t, s) in listOf(GL_VERTEX_SHADER to v, GL_FRAGMENT_SHADER to f)) { val x = glCreateShader(t); glShaderSource(x, s); glCompileShader(x); glGetShaderiv(x, GL_COMPILE_STATUS, ok, 0); check(ok[0] == 1) { glGetShaderInfoLog(x) }; glAttachShader(p, x) }
        glLinkProgram(p); glGetProgramiv(p, GL_LINK_STATUS, ok, 0); check(ok[0] == 1) { glGetProgramInfoLog(p) }; return Program(p)
    }
    private fun satu(f: (IntArray) -> Unit) = IntArray(1).also(f)[0]
    private fun gambarDari(b: Bitmap?, halus: Boolean): Int { val t = satu { glGenTextures(1, it, 0) }; glBindTexture(GL_TEXTURE_2D, t); for ((a, x) in listOf(GL_TEXTURE_MIN_FILTER to if (halus) GL_LINEAR_MIPMAP_LINEAR else GL_LINEAR, GL_TEXTURE_MAG_FILTER to GL_LINEAR, GL_TEXTURE_WRAP_S to GL_CLAMP_TO_EDGE, GL_TEXTURE_WRAP_T to GL_CLAMP_TO_EDGE)) glTexParameteri(GL_TEXTURE_2D, a, x); if (b != null) { GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0); if (halus) glGenerateMipmap(GL_TEXTURE_2D) }; return t }
    private fun aset(n: String, kecil: Int = 1) = k.assets.open("latar/$n").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = kecil; inPreferredConfig = Bitmap.Config.ARGB_8888; inPremultiplied = false }) }!!
    private val lukisan = program(baca("lukisan.vert"), baca("lukisan.frag")); private val kilau = program(baca("kilau.vert"), baca("kilau.frag")); private val kosong = satu { glGenVertexArrays(1, it, 0) }
    private val titik: FloatArray; private val foto: Int; private val peta: Int; private val kisi = satu { glGenVertexArrays(1, it, 0) }; private val butir = satu { glGenVertexArrays(1, it, 0) }; private var jumlahKisi = 0
    init {
        val batas = satu { glGetIntegerv(GL_MAX_TEXTURE_SIZE, it, 0) }; val irit = (k.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).isLowRamDevice
        val p = aset("peta.webp"); val b = aset("foto.webp", if (irit || batas < 4096) 2 else 1); titik = butiran(b, p); peta = gambarDari(p, false); foto = gambarDari(b, true); b.recycle(); p.recycle(); kisi(); isiButir()
    }
    private fun kirim(vao: Int, d: FloatArray, vararg bagian: Int) {
        glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER, satu { glGenBuffers(1, it, 0) }); glBufferData(GL_ARRAY_BUFFER, d.size * 4, ByteBuffer.allocateDirect(d.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(d).also { it.position(0) }, GL_STATIC_DRAW)
        var o = 0; for ((i, n) in bagian.withIndex()) { glEnableVertexAttribArray(i); glVertexAttribPointer(i, n, GL_FLOAT, false, bagian.sum() * 4, o * 4); o += n }
    }
    private fun kisi() {
        val x = 56; val y = 112; kirim(kisi, FloatArray((x + 1) * (y + 1) * 2) { val i = it / 2; if (it % 2 == 0) (i % (x + 1)) / x.toFloat() else (i / (x + 1)) / y.toFloat() }, 2)
        val s = ShortArray(x * y * 6); var n = 0; for (j in 0 until y) for (i in 0 until x) { val a = j * (x + 1) + i; for (q in intArrayOf(a, a + 1, a + x + 1, a + 1, a + x + 2, a + x + 1)) s[n++] = q.toShort() }
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, satu { glGenBuffers(1, it, 0) }); glBufferData(GL_ELEMENT_ARRAY_BUFFER, s.size * 2, ByteBuffer.allocateDirect(s.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(s).also { it.position(0) }, GL_STATIC_DRAW); jumlahKisi = s.size; glBindVertexArray(kosong)
    }
    private fun isiButir() { kirim(butir, titik, 4, 4); glBindVertexArray(kosong) }
    /** Tempat kilau dipilih dari kristal yang memang terang di lukisannya; sisanya serbuk yang melayang bebas. */
    private fun butiran(b: Bitmap, p: Bitmap): FloatArray {
        val r = java.util.Random(11); val d = ArrayList<Float>(); var n = 0; var coba = 0
        while (n < 340 && coba++ < 40000) { val x = r.nextFloat(); val y = r.nextFloat() * .86f; val m = Color.blue(p.getPixel((x * (p.width - 1)).toInt(), (y * (p.height - 1)).toInt())) / 255f; if (m < .25f) continue
            val c = b.getPixel((x * (b.width - 1)).toInt(), (y * (b.height - 1)).toInt()); val t = ((Color.red(c) * .3f + Color.green(c) * .59f + Color.blue(c) * .11f) / 255f - .16f) / .30f; if (t <= .05f) continue
            for (v in floatArrayOf(x, y, min(1f, t) * min(1f, m * 1.4f), 0f, r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat())) d.add(v); n++ }
        repeat(150) { val dekat = r.nextFloat(); for (v in floatArrayOf(r.nextFloat(), r.nextFloat(), dekat * dekat, 1f, r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat())) d.add(v) }
        return d.toFloatArray()
    }
    // Serpih permata digambar di kanvas berhalus tepi sendiri, supaya latar biasa tidak ikut membayar biayanya.
    private inner class Kanvas(val w: Int, val h: Int) {
        val halus = satu { glGenFramebuffers(1, it, 0) }; val rata = satu { glGenFramebuffers(1, it, 0) }; val gambar = gambarDari(null, false); private val rb = IntArray(2).also { glGenRenderbuffers(2, it, 0) }
        init {
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null); glBindFramebuffer(GL_FRAMEBUFFER, rata); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, gambar, 0); glBindFramebuffer(GL_FRAMEBUFFER, halus)
            for ((i, f, a) in listOf(Triple(0, GL_RGBA8, GL_COLOR_ATTACHMENT0), Triple(1, GL_DEPTH_COMPONENT16, GL_DEPTH_ATTACHMENT))) { glBindRenderbuffer(GL_RENDERBUFFER, rb[i]); glRenderbufferStorageMultisample(GL_RENDERBUFFER, 4, f, w, h); glFramebufferRenderbuffer(GL_FRAMEBUFFER, a, GL_RENDERBUFFER, rb[i]) }
            check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "kanvas permata" }
        }
        fun selesai() { glBindFramebuffer(GL_READ_FRAMEBUFFER, halus); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, rata); glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_COLOR_BUFFER_BIT, GL_NEAREST); glInvalidateFramebuffer(GL_READ_FRAMEBUFFER, 2, intArrayOf(GL_COLOR_ATTACHMENT0, GL_DEPTH_ATTACHMENT), 0); glBindFramebuffer(GL_FRAMEBUFFER, 0) }
        fun buang() { glDeleteFramebuffers(2, intArrayOf(halus, rata), 0); glDeleteRenderbuffers(2, rb, 0); glDeleteTextures(1, intArrayOf(gambar), 0) }
    }
    private var kanvas: Kanvas? = null; private val tempel by lazy { program(penuh, "#version 300 es\nprecision mediump float;in vec2 u;out vec4 o;uniform sampler2D g;void main(){o=texture(g,u);}") }
    // Bagian permata kerja baru dibuat saat pertama dipakai.
    private inner class Kerja { val wadah = program(penuh, baca("wadah.frag")); val keping = program(baca("keping.vert").trim(), baca("keping.frag")); val inti = program(penuh, baca("inti.frag")); val vao = satu { glGenVertexArrays(1, it, 0) }; val isi = satu { glGenBuffers(1, it, 0) }; val lepas = satu { glGenBuffers(1, it, 0) }
        val buf = ByteBuffer.allocateDirect(Tungku.JUMLAH * 12).order(ByteOrder.nativeOrder()).asFloatBuffer(); val asli = gambarDari(null, false); val hasil = gambarDari(null, false); var punya: Tungku? = null; var terakhir: Bitmap? = null
        init {
            glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER, isi); val t = Tungku.TITIK; glBufferData(GL_ARRAY_BUFFER, t.size * 4, ByteBuffer.allocateDirect(t.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(t).also { it.position(0) }, GL_STATIC_DRAW)
            for ((i, n, o) in listOf(Triple(0, 4, 0), Triple(1, 3, 16), Triple(2, 3, 28), Triple(3, 4, 40))) { glEnableVertexAttribArray(i); glVertexAttribPointer(i, n, GL_FLOAT, false, 56, o) }
            glBindBuffer(GL_ARRAY_BUFFER, lepas); glBufferData(GL_ARRAY_BUFFER, Tungku.JUMLAH * 12, null, GL_DYNAMIC_DRAW); glEnableVertexAttribArray(4); glVertexAttribPointer(4, 1, GL_FLOAT, false, 4, 0); glBindVertexArray(kosong)
        } }
    private var kerja: Kerja? = null
    private fun ikat(i: Int, t: Int) { glActiveTexture(GL_TEXTURE0 + i); glBindTexture(GL_TEXTURE_2D, t) }

    fun gambar(s: Saat, w: Int, h: Int, lw: Int, lh: Int) {
        glBindFramebuffer(GL_FRAMEBUFFER, 0); glViewport(0, 0, lw, lh); glClear(GL_COLOR_BUFFER_BIT); glDisable(GL_DEPTH_TEST); glDisable(GL_BLEND); ikat(0, foto); ikat(1, peta)
        fun umum(p: Program) { glUseProgram(p.id); glUniform1i(p["foto"], 0); glUniform1i(p["peta"], 1); glUniform2f(p["ukuran"], w.toFloat(), h.toFloat()); glUniform2fv(p["miring"], 1, s.miring, 0); glUniform4fv(p["bingkai"], 1, s.bingkai, 0); glUniform1f(p["jam"], s.jam); glUniform1f(p["angin"], s.angin)
            glUniform1f(p["guncang"], s.guncang); glUniform1f(p["redup"], s.redup); glUniform1f(p["opasitas"], s.opasitas); glUniform1f(p["terang"], s.terang); glUniform1f(p["lebar"], lw.toFloat()) }
        umum(lukisan); glBindVertexArray(kisi); glDrawElements(GL_TRIANGLES, jumlahKisi, GL_UNSIGNED_SHORT, 0)
        umum(kilau); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_COLOR); glBindVertexArray(butir); glDrawArrays(GL_POINTS, 0, titik.size / 8); glDisable(GL_BLEND); glBindVertexArray(kosong)
        val t = s.tungku; if (t != null && s.muncul > .001f && s.kotak[2] > 4f) permata(s, t, w, h, lw, lh) else if (t == null) kanvas = kanvas?.let { it.buang(); null }
    }

    private fun permata(s: Saat, t: Tungku, w: Int, h: Int, lw: Int, lh: Int) {
        val g = kerja ?: Kerja().also { kerja = it }; val hasil = t.hasil
        if (g.punya !== t) { g.punya = t; glBindTexture(GL_TEXTURE_2D, g.asli); GLUtils.texImage2D(GL_TEXTURE_2D, 0, t.asli, 0); g.terakhir = null }
        if (g.terakhir !== hasil) { g.terakhir = hasil; glBindTexture(GL_TEXTURE_2D, g.hasil); GLUtils.texImage2D(GL_TEXTURE_2D, 0, hasil, 0) }
        val rapat = w / 400f; val sudut = 18 * rapat; ikat(0, g.asli); ikat(1, g.hasil)
        fun umum(p: Program) { glUseProgram(p.id); glUniform1i(p["asli"], 0); glUniform1i(p["hasil"], 1); glUniform2f(p["ukuran"], w.toFloat(), h.toFloat()); glUniform4fv(p["kotak"], 1, s.kotak, 0); glUniform4fv(p["permata"], 1, s.permata, 0); glUniform3f(p["warna"], 1f, .74f, .78f)
            for ((n, x) in listOf("jam" to s.jam, "muncul" to s.muncul, "maju" to s.maju, "sudut" to sudut, "rapat" to rapat, "penuh" to s.penuh, "putar" to s.jam * .42f)) glUniform1f(p[n], x) }
        val kv = kanvas ?: Kanvas(lw, lh).also { kanvas = it; ikat(0, g.asli); ikat(1, g.hasil) }; glBindFramebuffer(GL_FRAMEBUFFER, kv.halus); glDepthMask(true); glClearColor(0f, 0f, 0f, 0f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA); umum(g.wadah); glDrawArrays(GL_TRIANGLES, 0, 3)
        val sisa = 1f - t.terpasang / Tungku.JUMLAH.toFloat(); umum(g.inti); glUniform1f(g.inti["kuat"], s.muncul * (.35f + .9f * s.maju) * min(1f, sisa * 6f + .0f)); glDrawArrays(GL_TRIANGLES, 0, 3)
        g.buf.clear(); for (i in 0 until Tungku.JUMLAH) { var x = t.saat(i); if (x < 0f && t.berikut(i)) x = -.35f; repeat(3) { g.buf.put(x) } }; g.buf.flip()
        glBindVertexArray(g.vao); glBindBuffer(GL_ARRAY_BUFFER, g.lepas); glBufferSubData(GL_ARRAY_BUFFER, 0, Tungku.JUMLAH * 12, g.buf)
        glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL); umum(g.keping); glDrawArrays(GL_TRIANGLES, 0, Tungku.JUMLAH * 3)
        glDisable(GL_DEPTH_TEST); glBindVertexArray(kosong); kv.selesai(); ikat(0, kv.gambar); glUseProgram(tempel.id); glUniform1i(tempel["g"], 0); glDrawArrays(GL_TRIANGLES, 0, 3); glDisable(GL_BLEND)
    }
}
