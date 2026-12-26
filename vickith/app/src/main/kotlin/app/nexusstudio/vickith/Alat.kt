package app.nexusstudio.vickith

import android.content.Context
import android.graphics.Bitmap
import android.opengl.*
import android.opengl.GLES30.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Tekstur yang bisa digambari. */
class Kanvas(val t: Int, val f: Int, val w: Int, val h: Int, val t2: Int = 0)

/** Bengkel GPU: memuat shader dari assets/olah, membuat kanvas, dan menggambar satu lintasan. Dipakai di utas GPU saja. */
class Alat(private val c: Context) {
    private val prog = HashMap<String, Int>(); private val tempat = HashMap<Long, Int>(); private val tex = ArrayList<Int>(); private val fbo = ArrayList<Int>(); private var vao = 0
    private val lamaVao = IntArray(1); private val lamaFbo = IntArray(1); private val lamaPort = IntArray(4)
    /** Kanvas berangka pecahan wajib untuk peta gerak dan jaring. */
    val pecahan by lazy { val e = glGetString(GL_EXTENSIONS) ?: ""; val v = glGetString(GL_VERSION) ?: ""; "color_buffer_half_float" in e || "color_buffer_float" in e || Regex("ES 3\\.[2-9]").containsMatchIn(v) }

    /** Menjalankan [f] lalu mengembalikan keadaan GPU seperti semula, karena konteksnya dipakai bersama Media3. */
    inline fun <T> rapi(f: () -> T): T { masuk(); try { return f() } finally { keluar() } }
    fun masuk() {
        glGetIntegerv(GL_VERTEX_ARRAY_BINDING, lamaVao, 0); glGetIntegerv(GL_FRAMEBUFFER_BINDING, lamaFbo, 0); glGetIntegerv(GL_VIEWPORT, lamaPort, 0)
        if (vao == 0) { val i = IntArray(1); glGenVertexArrays(1, i, 0); vao = i[0] }
        glBindVertexArray(vao); glDisable(GL_BLEND); glDisable(GL_DEPTH_TEST); glDisable(GL_SCISSOR_TEST); glDisable(GL_CULL_FACE)
    }
    fun keluar() { for (i in 5 downTo 0) { glActiveTexture(GL_TEXTURE0 + i); glBindTexture(GL_TEXTURE_2D, 0) }; keKanvas(); glBindVertexArray(lamaVao[0]) }
    /** Kembali ke kanvas yang aktif saat [masuk]. */
    fun keKanvas() { glBindFramebuffer(GL_FRAMEBUFFER, lamaFbo[0]); glViewport(lamaPort[0], lamaPort[1], lamaPort[2], lamaPort[3]) }

    fun kanvas(w: Int, h: Int, apung: Boolean = false, dua: Boolean = false): Kanvas {
        fun t() = Mesin.tekstur(w, h, if (apung) GL_RGBA16F else GL_RGBA8, if (apung) GL_HALF_FLOAT else GL_UNSIGNED_BYTE).also { tex.add(it) }
        val a = t(); val b = if (dua) t() else 0; val id = IntArray(1); val lama = IntArray(1); glGetIntegerv(GL_FRAMEBUFFER_BINDING, lama, 0); glGenFramebuffers(1, id, 0); fbo.add(id[0]); glBindFramebuffer(GL_FRAMEBUFFER, id[0])
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, a, 0)
        if (dua) { glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT1, GL_TEXTURE_2D, b, 0); glDrawBuffers(2, intArrayOf(GL_COLOR_ATTACHMENT0, GL_COLOR_ATTACHMENT1), 0) }
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "Kanvas GPU ${w}x$h tidak bisa dibuat" }
        glBindFramebuffer(GL_FRAMEBUFFER, lama[0]); return Kanvas(a, id[0], w, h, b)
    }

    /** Satu lintasan shader [n] ke [ke]; null berarti kanvas yang aktif. [u]: nama uniform dengan satu atau dua angka. */
    fun lewat(n: String, ke: Kanvas?, gambar: List<Pair<String, Int>>, vararg u: Pair<String, FloatArray>) {
        if (ke == null) keKanvas() else { glBindFramebuffer(GL_FRAMEBUFFER, ke.f); glViewport(0, 0, ke.w, ke.h) }
        val p = program(n); glUseProgram(p)
        gambar.forEachIndexed { i, (s, t) -> glActiveTexture(GL_TEXTURE0 + i); glBindTexture(GL_TEXTURE_2D, t); glUniform1i(di(p, s), i) }
        for ((s, v) in u) if (v.size == 1) glUniform1f(di(p, s), v[0]) else glUniform2f(di(p, s), v[0], v[1])
        glDrawArrays(GL_TRIANGLES, 0, 3)
    }
    private fun di(p: Int, s: String) = tempat.getOrPut(p.toLong() shl 32 xor (s.hashCode().toLong() and 0xffffffffL)) { glGetUniformLocation(p, s) }
    private fun program(n: String) = prog.getOrPut(n) {
        val s = c.assets.open("olah/$n.frag").bufferedReader().use { it.readText() }; val ok = IntArray(1); val p = glCreateProgram()
        for ((t, x) in listOf(GL_VERTEX_SHADER to VERT, GL_FRAGMENT_SHADER to HEAD + s)) { val i = glCreateShader(t); glShaderSource(i, x); glCompileShader(i); glGetShaderiv(i, GL_COMPILE_STATUS, ok, 0); check(ok[0] == 1) { "$n: " + glGetShaderInfoLog(i) }; glAttachShader(p, i); glDeleteShader(i) }
        glLinkProgram(p); glGetProgramiv(p, GL_LINK_STATUS, ok, 0); check(ok[0] == 1) { "$n: " + glGetProgramInfoLog(p) }; p
    }
    fun bebas() {
        prog.values.forEach { glDeleteProgram(it) }; prog.clear(); tempat.clear()
        if (tex.isNotEmpty()) glDeleteTextures(tex.size, tex.toIntArray(), 0); if (fbo.isNotEmpty()) glDeleteFramebuffers(fbo.size, fbo.toIntArray(), 0); if (vao != 0) glDeleteVertexArrays(1, intArrayOf(vao), 0)
        tex.clear(); fbo.clear(); vao = 0
    }

    companion object {
        const val VERT = "#version 300 es\nout vec2 u;void main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));u=p;gl_Position=vec4(p*2.-1.,0.,1.);}"
        const val HEAD = "#version 300 es\nprecision highp float;precision highp sampler2D;in vec2 u;layout(location=0) out vec4 o;const vec3 Y=vec3(.299,.587,.114);\n"

        /** Mengolah satu gambar di luar jalur video: [f] menggambar tekstur [src] ke kanvas aktif berukuran [w] x [h]. */
        fun potret(src: Bitmap, w: Int, h: Int, f: (Int) -> Unit): Bitmap {
            val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); val ver = IntArray(2); check(EGL14.eglInitialize(d, ver, 0, ver, 1)) { "GPU tidak siap" }
            val cfg = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
            EGL14.eglChooseConfig(d, intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE), 0, cfg, 0, 1, n, 0)
            val c = EGL14.eglCreateContext(d, cfg[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
            val s = EGL14.eglCreatePbufferSurface(d, cfg[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            check(EGL14.eglMakeCurrent(d, s, s, c)) { "HP ini tidak mendukung OpenGL ES 3" }
            try {
                val t = Mesin.tekstur(0, 0); GLUtils.texImage2D(GL_TEXTURE_2D, 0, src, 0); val o = Mesin.tekstur(w, h); val b = IntArray(1); glGenFramebuffers(1, b, 0)
                glBindFramebuffer(GL_FRAMEBUFFER, b[0]); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, o, 0); glViewport(0, 0, w, h)
                f(t); glBindFramebuffer(GL_FRAMEBUFFER, b[0])
                val buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder()); glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, buf); Mesin.periksa("baca")
                return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(buf) }
            } finally {
                EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(d, s); EGL14.eglDestroyContext(d, c); EGL14.eglReleaseThread()
            }
        }
        /** Sisi terpanjang yang aman untuk GPU mana pun yang mendukung aplikasi ini. */
        const val SISI_MAKS = 4096
    }
}
