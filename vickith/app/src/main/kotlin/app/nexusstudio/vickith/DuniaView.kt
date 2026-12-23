package app.nexusstudio.vickith

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.*
import android.opengl.GLES30.*
import android.os.Looper
import android.view.Choreographer
import android.view.TextureView
import java.nio.*
import kotlin.math.*

/**
 * Menggambar [Dunia] di utas sendiri, satu gambar per detak layar. Sebelum film mulai, kekuatan GPU diukur dulu,
 * jadi resolusi dalamnya sudah pas sejak gambar pertama dan geraknya rata di HP cepat maupun lambat.
 */
class DuniaView(c: Context, private val isi: (Dunia.Saat, Long) -> Unit, private val coba: (Dunia.Saat, Float) -> Unit) : TextureView(c), TextureView.SurfaceTextureListener {
    /** Kekuatan GPU cukup diukur sekali selama aplikasi hidup. */
    private companion object { @Volatile var irama: Irama? = null }
    @Volatile private var jalan = false; @Volatile private var tampak = true; private var utas: Thread? = null; @Volatile private var putaran: Looper? = null
    init { surfaceTextureListener = this; isOpaque = true }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = nyalakan(st, w, h)
    private var ulang = 0
    private fun nyalakan(st: SurfaceTexture, w: Int, h: Int) {
        jalan = true; utas = Thread({ try { gambar(st, w, h)
            // GPU kadang menarik kembali permukaannya saat aplikasi ke belakang. Selama kanvasnya masih ada, mulai lagi.
            post { if (jalan && isAvailable && ulang++ < 5) nyalakan(st, w, h) } } catch (e: Exception) { android.util.Log.w("Vickith", "dunia tidak bisa digambar", e); Langit.siap = true; post { visibility = GONE } } }, "dunia").apply { priority = Thread.MAX_PRIORITY; start() }
    }
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { Langit.siap = false; jalan = false; putaran?.quit(); utas?.join(1500); utas = null; return true }
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); tampak = v == VISIBLE; if (!tampak) return; ulang = 0; val st = surfaceTexture; if (jalan && st != null && utas?.isAlive == false) nyalakan(st, width, height) }

    private fun gambar(st: SurfaceTexture, w: Int, h: Int) {
        val z = min(1f, 960f / min(w, h)); val lw = (w * z).toInt(); val lh = (h * z).toInt(); st.setDefaultBufferSize(lw, lh)
        val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); val v = IntArray(2); check(EGL14.eglInitialize(d, v, 0, v, 1)); val cfg = arrayOfNulls<EGLConfig>(1)
        EGL14.eglChooseConfig(d, intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_NONE), 0, cfg, 0, 1, v, 0)
        val c = EGL14.eglCreateContext(d, cfg[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0); val s = EGL14.eglCreateWindowSurface(d, cfg[0], st, intArrayOf(EGL14.EGL_NONE), 0)
        try {
            check(EGL14.eglMakeCurrent(d, s, s, c)) { "EGL" }; val lukis = LukisDunia(context); val saat = Dunia.Saat(); val atur = irama ?: Irama()
            fun lukis(q: Float, sampel: Int): Float { val m = System.nanoTime(); lukis.gambar(saat, (lw * q).toInt(), (lh * q).toInt(), lw, lh, sampel); glFinish(); return (System.nanoTime() - m) / 1e6f }
            // Tiga adegan dengan beban berbeda: lorong, logo di depan lubang hitam, dan latar di balik panel.
            val batas = System.nanoTime() + 1_500_000_000
            if (irama == null) for (a in 0..2) { coba(saat, floatArrayOf(.65f, 3.7f, Panggung.AKHIR)[a]); var x = Float.MAX_VALUE; for (n in 0 until 5) { if (!jalan) return; x = min(x, lukis(.5f, Irama.sampel(a, .5f))); if (System.nanoTime() > batas) break }; atur.ukur(a, .5f, x) }
            if (BuildConfig.DEBUG) android.util.Log.i("Vickith", "irama ${atur.skala.toList()}")
            irama = atur; Looper.prepare(); putaran = Looper.myLooper(); val detak = Choreographer.getInstance(); var ke = 0; var sudah = false
            val tiap = object : Choreographer.FrameCallback {
                override fun doFrame(ns: Long) {
                    if (!jalan) { Looper.myLooper()!!.quit(); return }
                    val hemat = Langit.hemat; if (Lipat.menutup && Langit.siap) { detak.postFrameCallbackDelayed(this, 16); return }
                    if (!tampak || (hemat == 3 && sudah)) { detak.postFrameCallbackDelayed(this, 80); return }
                    detak.postFrameCallback(this); ke++
                    if (ke % atur.lompat(hemat) != 0) return
                    isi(saat, ns); val a = if (saat.lorong > 0) 0 else if (hemat == 0) 1 else 2; val q = atur.skala[a]; val biaya = lukis(q, Irama.sampel(a, q)); atur.catat(a, biaya)
                    if (!jalan || !EGL14.eglSwapBuffers(d, s)) { Looper.myLooper()!!.quit(); return }
                    Langit.siap = true; sudah = hemat > 0
                    if (BuildConfig.DEBUG && ke % 30 == 0) android.util.Log.i("Vickith", "gambar $ke, $biaya ms, ${(lw * q).toInt()} px, film ${saat.jam}")
                }
            }
            if (jalan) { detak.postFrameCallback(tiap); Looper.loop() }
        } finally { putaran = null; EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(d, s); EGL14.eglDestroyContext(d, c); EGL14.eglReleaseThread() }
    }
}

/** Memilih resolusi dalam tiap adegan supaya satu gambar selalu selesai sebelum detak layar berikutnya. */
class Irama {
    val skala = floatArrayOf(1f, 1f, 1f); private val rata = FloatArray(3); private val n = IntArray(3); private val berat = BooleanArray(3)
    /** [biaya] milidetik pada skala [q]. Biaya hampir sebanding dengan jumlah piksel. */
    fun ukur(a: Int, q: Float, biaya: Float) { skala[a] = bulat(q * sqrt(TUJUAN[a] / max(.1f, biaya))) }
    fun catat(a: Int, biaya: Float) {
        n[a]++; rata[a] = if (n[a] == 1) biaya else rata[a] + (min(biaya, 60f) - rata[a]) * .15f
        // GPU yang baru bangun terukur lebih lambat dari sebenarnya: naikkan lagi bila ternyata longgar, asal belum pernah terlalu berat.
        if (n[a] >= 60 && rata[a] < 4.5f && skala[a] < 1f && !berat[a]) { skala[a] = bulat(skala[a] + .1f); n[a] = 0; return }
        if (n[a] >= 10 && rata[a] > 11.5f && skala[a] > BAWAH) { skala[a] = bulat(skala[a] * max(.75f, sqrt(8f / rata[a]))); n[a] = 0; berat[a] = true }
    }
    /** Satu gambar tiap berapa detak. Saat mengolah video, dan di GPU yang sudah di batas bawah, 30 per detik yang rata. */
    fun lompat(hemat: Int) = if (hemat == 2 || (hemat == 1 && skala[2] <= BAWAH && rata[2] > 11.5f)) 2 else 1
    private fun bulat(x: Float) = ((x * 20).toInt() / 20f).coerceIn(BAWAH, 1f)
    companion object { const val BAWAH = .40f; private val TUJUAN = floatArrayOf(9f, 7.5f, 6f); fun sampel(a: Int, q: Float) = if (a == 1 && q >= .5f) 4 else 0 }
}

/** Pelukis: langit, benda 3D dengan MSAA, debu, lalu cahaya yang mekar. Semua di GPU. */
class LukisDunia(private val k: Context) {
    private fun baca(n: String) = k.assets.open("dunia/$n").bufferedReader().use { it.readText() }
    private val penuh = "#version 300 es\nout vec2 u;void main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));u=p;gl_Position=vec4(p*2.-1.,0.,1.);}"
    private class Program(val id: Int) { private val n = HashMap<String, Int>(); operator fun get(s: String) = n.getOrPut(s) { glGetUniformLocation(id, s) } }
    private fun program(v: String, f: String): Program {
        val p = glCreateProgram(); val ok = IntArray(1)
        for ((t, s) in listOf(GL_VERTEX_SHADER to v, GL_FRAGMENT_SHADER to f)) { val x = glCreateShader(t); glShaderSource(x, s); glCompileShader(x); glGetShaderiv(x, GL_COMPILE_STATUS, ok, 0); check(ok[0] == 1) { glGetShaderInfoLog(x) }; glAttachShader(p, x) }
        glLinkProgram(p); glGetProgramiv(p, GL_LINK_STATUS, ok, 0); check(ok[0] == 1) { glGetProgramInfoLog(p) }; return Program(p)
    }
    private val langit = baca("langit.glsl") + "\n"; private val benda = baca("benda.vert").trim()
    private val ruang = program(penuh, langit + baca("ruang.frag")); private val logam = program(benda, langit + baca("logam.frag")); private val kristal = program(benda, langit + baca("kristal.frag")); private val debu = program(baca("debu.vert").trim(), baca("debu.frag").trim()); private val mekar = program(penuh, baca("mekar.frag").trim()); private val akhir = program(penuh, baca("akhir.frag").trim())
    private val kosong = satu { glGenVertexArrays(1, it, 0) }; private val vao = satu { glGenVertexArrays(1, it, 0) }; private val vaoPermata = satu { glGenVertexArrays(1, it, 0) }
    private fun satu(f: (IntArray) -> Unit) = IntArray(1).also(f)[0]
    private fun apung(a: FloatArray) = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(a).also { it.position(0) }
    private fun tekstur(w: Int, h: Int, dalam: Int, f: Int, t: Int, d: Buffer?, kecil: Int = GL_LINEAR, tepi: Int = GL_CLAMP_TO_EDGE): Int { val x = satu { glGenTextures(1, it, 0) }; glBindTexture(GL_TEXTURE_2D, x); glTexImage2D(GL_TEXTURE_2D, 0, dalam, w, h, 0, f, t, d); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, kecil); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, tepi); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, tepi); return x }
    private fun bingkai(t: Int): Int { val f = satu { glGenFramebuffers(1, it, 0) }; glBindFramebuffer(GL_FRAMEBUFFER, f); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, t, 0); return f }
    private val tu: Int; private val te: Int; private val ts: Int; private val tk: Int; private val nTitik = Dunia.bentuk.size / 7

    init {
        val (u, e) = Dunia.tabel(); tu = tekstur(Dunia.TX, Dunia.TY, GL_R16F, GL_RED, GL_FLOAT, apung(u)); te = tekstur(Dunia.TX, 1, GL_R16F, GL_RED, GL_FLOAT, apung(e))
        ts = tekstur(1024, 1024, GL_RGBA8, GL_RGBA, GL_UNSIGNED_BYTE, null, GL_LINEAR_MIPMAP_LINEAR, GL_REPEAT); val f = bingkai(ts); val serat = program(penuh, baca("serat.frag").trim()); glBindVertexArray(kosong); glViewport(0, 0, 1024, 1024); glUseProgram(serat.id); glDrawArrays(GL_TRIANGLES, 0, 3); glBindTexture(GL_TEXTURE_2D, ts); glGenerateMipmap(GL_TEXTURE_2D)
        glDeleteFramebuffers(1, intArrayOf(f), 0); glDeleteProgram(serat.id)
        tk = tekstur(2048, 1024, GL_RGB10_A2, GL_RGBA, GL_UNSIGNED_INT_2_10_10_10_REV, null); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT); val fk = bingkai(tk); val kabut = program(penuh, baca("kabut.frag").trim()); glViewport(0, 0, 2048, 1024); glUseProgram(kabut.id); ikat(0, ts); glUniform1i(kabut["serat"], 0); glDrawArrays(GL_TRIANGLES, 0, 3); glDeleteFramebuffers(1, intArrayOf(fk), 0); glDeleteProgram(kabut.id)
        // Logo dan permata punya data sendiri: sebagian driver salah menggambar bila dua program berbagi satu data dengan titik awal berbeda.
        val batas = Dunia.awalKristal * 7
        for ((va, d) in listOf(vao to Dunia.bentuk.copyOfRange(0, batas), vaoPermata to Dunia.bentuk.copyOfRange(batas, Dunia.bentuk.size))) {
            glBindVertexArray(va); glBindBuffer(GL_ARRAY_BUFFER, satu { glGenBuffers(1, it, 0) }); glBufferData(GL_ARRAY_BUFFER, d.size * 4, apung(d), GL_STATIC_DRAW)
            for ((i, n, o) in listOf(Triple(0, 3, 0), Triple(1, 3, 12), Triple(2, 1, 24))) { glEnableVertexAttribArray(i); glVertexAttribPointer(i, n, GL_FLOAT, false, 28, o) }
        }
    }

    // Kanvas dalam, dibuat ulang bila ukurannya berubah.
    private var w = 0; private var h = 0; private var ms = -1; private var fMs = 0; private var t0 = 0; private var f0 = 0; private class Tingkat(val w: Int, val h: Int, val t: Int, val f: Int); private var tingkat = emptyList<Tingkat>(); private var penyangga = IntArray(0)
    private fun siapkan(lw: Int, lh: Int, sampel: Int) {
        if (lw == w && lh == h && sampel == ms) return
        if (ms >= 0) { glDeleteFramebuffers(2 + tingkat.size, intArrayOf(fMs, f0) + tingkat.map { it.f }, 0); glDeleteTextures(1 + tingkat.size, intArrayOf(t0) + tingkat.map { it.t }, 0); glDeleteRenderbuffers(penyangga.size, penyangga, 0) }
        w = lw; h = lh; ms = sampel; fun t(a: Int, b: Int) = tekstur(a, b, GL_RGB10_A2, GL_RGBA, GL_UNSIGNED_INT_2_10_10_10_REV, null)
        t0 = t(w, h); f0 = bingkai(t0); tingkat = listOf(4, 8, 16, 32).map { val a = (w + it - 1) / it; val b = (h + it - 1) / it; val x = t(a, b); Tingkat(a, b, x, bingkai(x)) }
        fMs = satu { glGenFramebuffers(1, it, 0) }; glBindFramebuffer(GL_FRAMEBUFFER, fMs); penyangga = IntArray(2).also { glGenRenderbuffers(2, it, 0) }
        listOf(GL_COLOR_ATTACHMENT0 to GL_RGB10_A2, GL_DEPTH_ATTACHMENT to GL_DEPTH_COMPONENT16).forEachIndexed { i, (a, f) -> glBindRenderbuffer(GL_RENDERBUFFER, penyangga[i]); glRenderbufferStorageMultisample(GL_RENDERBUFFER, sampel, f, w, h); glFramebufferRenderbuffer(GL_FRAMEBUFFER, a, GL_RENDERBUFFER, penyangga[i]) }
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "kanvas" }
    }

    private fun pakai(p: Program, s: Dunia.Saat) {
        glUseProgram(p.id); glUniform1i(p["tabelU"], 0); glUniform1i(p["tabelE"], 1); glUniform1i(p["serat"], 2); glUniform1i(p["kabut"], 3); glUniform3fv(p["kam"], 1, s.kam, 0); glUniformMatrix3fv(p["basis"], 1, false, s.basis, 0); glUniform2f(p["ukuran"], w.toFloat(), h.toFloat()); glUniform2fv(p["pusat"], 1, s.pusat, 0)
        for ((n, x) in listOf("jam" to s.jam, "fokus" to Dunia.FOKUS, "terang" to s.terang, "lorong" to s.lorong, "mulut" to s.mulut, "laju" to s.laju, "tampak" to s.tampak)) glUniform1f(p[n], x)
        glUniform4f(p["kilat"], 0f, 0f, 0f, s.kilat); glUniform3fv(p["permata"], 1, s.permata, 0); glUniform1fv(p["nyala"], 12, s.nyala, 0); glUniformMatrix4fv(p["letak"], 12, false, s.letak, 0); glUniform4fv(p["percik"], 4, s.percik, 0); glUniform3fv(p["geser"], 1, s.geser, 0)
    }
    private fun ikat(i: Int, t: Int) { glActiveTexture(GL_TEXTURE0 + i); glBindTexture(GL_TEXTURE_2D, t) }

    fun gambar(s: Dunia.Saat, dw: Int, dh: Int, lw: Int, lh: Int, sampel: Int) {
        siapkan(dw, dh, sampel); ikat(0, tu); ikat(1, te); ikat(2, ts); ikat(3, tk); glBindFramebuffer(GL_FRAMEBUFFER, fMs); glViewport(0, 0, w, h); glDepthMask(true); glClear(GL_DEPTH_BUFFER_BIT or GL_COLOR_BUFFER_BIT); glDisable(GL_DEPTH_TEST); glDisable(GL_BLEND); glBindVertexArray(kosong); pakai(ruang, s); glDrawArrays(GL_TRIANGLES, 0, 3)
        if (s.tampak > 0) {
            glBindVertexArray(vao); glEnable(GL_DEPTH_TEST); glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA); pakai(logam, s); glDrawArrays(GL_TRIANGLES, 0, Dunia.awalKristal)
            glDepthMask(false); glBindVertexArray(vaoPermata); pakai(kristal, s); glEnable(GL_CULL_FACE); for (i in 0..1) { glCullFace(if (i == 1) GL_BACK else GL_FRONT); glUniform1f(kristal["depan"], i.toFloat()); glDrawArrays(GL_TRIANGLES, 0, nTitik - Dunia.awalKristal) }; glDisable(GL_CULL_FACE)
        }
        if (s.debu > 0) { glEnable(GL_DEPTH_TEST); glDepthMask(false); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); glBindVertexArray(kosong); pakai(debu, s); glDrawArrays(GL_POINTS, 0, 620) }
        glDepthMask(true); glDisable(GL_DEPTH_TEST); glDisable(GL_BLEND); glBindFramebuffer(GL_READ_FRAMEBUFFER, fMs); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, f0); glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_COLOR_BUFFER_BIT, GL_NEAREST)
        glBindVertexArray(kosong); glUseProgram(mekar.id); var a = t0; var aw = w; var ah = h
        tingkat.forEachIndexed { i, m -> glBindFramebuffer(GL_FRAMEBUFFER, m.f); glViewport(0, 0, m.w, m.h); ikat(0, a); glUniform1i(mekar["asal"], 0); val j = if (i == 0) 1.6f else 1f; glUniform2f(mekar["langkah"], j / aw, j / ah); glUniform1f(mekar["ambang"], if (i == 0) .55f else 0f); glDrawArrays(GL_TRIANGLES, 0, 3); a = m.t; aw = m.w; ah = m.h }
        glBindFramebuffer(GL_FRAMEBUFFER, 0); glViewport(0, 0, lw, lh); glUseProgram(akhir.id); ikat(0, t0); glUniform1i(akhir["asal"], 0); tingkat.forEachIndexed { i, m -> ikat(i + 1, m.t); glUniform1i(akhir["m${i + 1}"], i + 1) }
        glUniform2f(akhir["ukuran"], lw.toFloat(), lh.toFloat()); glUniform1f(akhir["redup"], s.redup); glUniform1f(akhir["jam"], s.jam); glUniform1f(akhir["silau"], s.silau); glUniform1f(akhir["tajam"], if (w < lw * .9f) .55f else 0f); glDrawArrays(GL_TRIANGLES, 0, 3)
    }
}
