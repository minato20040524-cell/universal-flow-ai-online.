package app.nexusstudio.vickith

import android.graphics.Bitmap
import android.opengl.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Resep satu video/foto: tabel warna dan ukuran deraunya. */
class Resep(val situasi: Situasi, val lut: FloatArray)

/**
 * Mesin warna di GPU: ratakan bercak warna, kontras lokal yang menjaga tepi, tabel warna,
 * kilau, fokus halus, dan butiran anti-pita. Dipakai sama persis untuk video, foto, dan pratinjau.
 */
class Mesin(private val resep: Resep, private val kuat: Float) {
    private var w = 0; private var h = 0; private var kw = 0; private var kh = 0
    private val prog = HashMap<String, Int>(); private val tex = ArrayList<Int>(); private val fbo = ArrayList<Int>()
    private class Kanvas(val t: Int, val f: Int, val w: Int, val h: Int)
    private lateinit var kecil: Kanvas; private lateinit var a: Kanvas; private lateinit var b: Kanvas
    private lateinit var k1: Kanvas; private lateinit var k2: Kanvas; private lateinit var l1: Kanvas; private lateinit var l2: Kanvas
    private var lut = 0; private var vao = 0; private var halus = true

    fun siap(w: Int, h: Int) {
        if (this.w == w && this.h == h) return
        bebas(); this.w = w; this.h = h
        val s = 384f / max(w, h); kw = max(2, (w * s).roundToInt()); kh = max(2, (h * s).roundToInt())
        val e = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""; val v = GLES30.glGetString(GLES30.GL_VERSION) ?: ""
        halus = "color_buffer_half_float" in e || "color_buffer_float" in e || Regex("ES 3\\.[2-9]").containsMatchIn(v)
        kecil = kanvas(kw, kh, false); a = kanvas(kw, kh, halus); b = kanvas(kw, kh, halus)
        k1 = kanvas(kw, kh, false); k2 = kanvas(kw, kh, false); l1 = kanvas(kw / 4 + 1, kh / 4 + 1, false); l2 = kanvas(kw / 4 + 1, kh / 4 + 1, false)
        val id = IntArray(1); GLES30.glGenTextures(1, id, 0); lut = id[0]; tex.add(lut)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lut)
        for (p in intArrayOf(GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_TEXTURE_MAG_FILTER)) GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, p, GLES30.GL_LINEAR)
        for (p in intArrayOf(GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_TEXTURE_WRAP_R)) GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, p, GLES30.GL_CLAMP_TO_EDGE)
        val n = Cerdas.N; val buf = ByteBuffer.allocateDirect(n * n * n * 16).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (i in 0 until n * n * n) { buf.put(resep.lut, i * 3, 3); buf.put(1f) }; buf.flip()
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4)
        GLES30.glTexImage3D(GLES30.GL_TEXTURE_3D, 0, GLES30.GL_RGBA16F, n, n, n, 0, GLES30.GL_RGBA, GLES30.GL_FLOAT, buf)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, 0)
        GLES30.glGenVertexArrays(1, id, 0); vao = id[0]
        periksa("siap")
    }

    /** Menggambar [masuk] yang sudah dinaikkan mutunya ke kanvas yang sedang aktif. */
    fun gambar(masuk: Int, detik: Float) {
        val lama = IntArray(1); val port = IntArray(4); val vaoLama = IntArray(1)
        GLES30.glGetIntegerv(GLES30.GL_FRAMEBUFFER_BINDING, lama, 0); GLES30.glGetIntegerv(GLES30.GL_VIEWPORT, port, 0); GLES30.glGetIntegerv(GLES30.GL_VERTEX_ARRAY_BINDING, vaoLama, 0)
        GLES30.glDisable(GLES30.GL_BLEND); GLES30.glDisable(GLES30.GL_DEPTH_TEST); GLES30.glDisable(GLES30.GL_SCISSOR_TEST); GLES30.glBindVertexArray(vao)
        lewat("kecil", KECIL, kecil, masuk) { v2(it, "px", .25f / kw, .25f / kh) }
        if (halus) {
            val r = max(3f, 384 * .035f / 2)
            lewat("kuadrat", KUADRAT, b, kecil.t) { v2(it, "d", r / 4 / kw, 0f) }
            lewat("kotak", KOTAK, a, b.t) { v2(it, "d", 0f, r / 4 / kh) }
            lewat("pandu", PANDU, b, a.t) { v2(it, "d", r / 4 / kw, 0f) }
            lewat("kotak", KOTAK, a, b.t) { v2(it, "d", 0f, r / 4 / kh) }
        }
        lewat("terang", TERANG, k1, kecil.t) {}
        lewat("kabur", KABUR, k2, k1.t) { v2(it, "d", kw * .012f / 1.6f / kw, 0f) }
        lewat("kabur", KABUR, k1, k2.t) { v2(it, "d", 0f, kw * .012f / 1.6f / kh) }
        lewat("kabur", KABUR, l1, k1.t) { v2(it, "d", .045f / 1.6f, 0f) }
        lewat("kabur", KABUR, l2, l1.t) { v2(it, "d", 0f, .045f / 1.6f * w / h) }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, lama[0]); GLES30.glViewport(port[0], port[1], port[2], port[3])
        val p = program("akhir", AKHIR); GLES30.glUseProgram(p)
        pasang(0, masuk); pasang(1, kecil.t); pasang(2, if (halus) a.t else kecil.t); pasang(3, k1.t); pasang(4, l2.t)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE5); GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lut)
        for ((i, n) in listOf("t", "kecil", "pandu", "kilau", "kilauLebar", "lut").withIndex()) GLES30.glUniform1i(GLES30.glGetUniformLocation(p, n), i)
        val m = resep.situasi; val n = max(.006, m.noise / 255 * 2.5).toFloat()
        v2(p, "px", 1f / w, 1f / h); f(p, "n", n); f(p, "lokal", if (halus) (.24 + .24 * m.kabut).toFloat() else 0f); f(p, "waktu", (detik * 60).toInt() % 997 * 1f); f(p, "kuat", kuat)
        segitiga()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, 0); for (i in 4 downTo 0) pasang(i, 0)
        GLES30.glBindVertexArray(vaoLama[0]); periksa("gambar")
    }

    fun bebas() {
        prog.values.forEach { GLES30.glDeleteProgram(it) }; prog.clear()
        if (tex.isNotEmpty()) GLES30.glDeleteTextures(tex.size, tex.toIntArray(), 0); if (fbo.isNotEmpty()) GLES30.glDeleteFramebuffers(fbo.size, fbo.toIntArray(), 0)
        if (vao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        tex.clear(); fbo.clear(); vao = 0; w = 0; h = 0
    }

    private fun f(p: Int, n: String, v: Float) = GLES30.glUniform1f(GLES30.glGetUniformLocation(p, n), v)
    private fun v2(p: Int, n: String, x: Float, y: Float) = GLES30.glUniform2f(GLES30.glGetUniformLocation(p, n), x, y)
    private fun pasang(i: Int, t: Int) { GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + i); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t) }
    private fun segitiga() = GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
    private fun lewat(n: String, s: String, ke: Kanvas, dari: Int, atur: (Int) -> Unit) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, ke.f); GLES30.glViewport(0, 0, ke.w, ke.h)
        val p = program(n, s); GLES30.glUseProgram(p); pasang(0, dari); GLES30.glUniform1i(GLES30.glGetUniformLocation(p, "t"), 0); atur(p); segitiga()
    }
    private fun kanvas(w: Int, h: Int, apung: Boolean): Kanvas {
        val t = tekstur(w, h, if (apung) GLES30.GL_RGBA16F else GLES30.GL_RGBA8, if (apung) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE); tex.add(t)
        val id = IntArray(1); GLES30.glGenFramebuffers(1, id, 0); fbo.add(id[0]); val lama = IntArray(1); GLES30.glGetIntegerv(GLES30.GL_FRAMEBUFFER_BINDING, lama, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, id[0]); GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, t, 0)
        check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) { "Kanvas GPU tidak bisa dibuat" }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, lama[0]); return Kanvas(t, id[0], w, h)
    }
    private fun program(n: String, frag: String) = prog.getOrPut(n) {
        fun rakit(t: Int, s: String): Int { val i = GLES30.glCreateShader(t); GLES30.glShaderSource(i, s); GLES30.glCompileShader(i); val ok = IntArray(1); GLES30.glGetShaderiv(i, GLES30.GL_COMPILE_STATUS, ok, 0); check(ok[0] == 1) { "$n: " + GLES30.glGetShaderInfoLog(i) }; return i }
        val v = rakit(GLES30.GL_VERTEX_SHADER, VERT); val g = rakit(GLES30.GL_FRAGMENT_SHADER, HEAD + frag); val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, v); GLES30.glAttachShader(p, g); GLES30.glLinkProgram(p); val ok = IntArray(1); GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0); check(ok[0] == 1) { "$n: " + GLES30.glGetProgramInfoLog(p) }
        GLES30.glDeleteShader(v); GLES30.glDeleteShader(g); p
    }

    companion object {
        fun periksa(di: String) { val e = GLES30.glGetError(); check(e == 0) { "GPU $di: 0x${e.toString(16)}" } }
        fun tekstur(w: Int, h: Int, dalam: Int = GLES30.GL_RGBA8, jenis: Int = GLES30.GL_UNSIGNED_BYTE): Int {
            val id = IntArray(1); GLES30.glGenTextures(1, id, 0); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            if (w > 0) GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, dalam, w, h, 0, GLES30.GL_RGBA, jenis, null)
            return id[0]
        }

        /** Menjalankan mesin pada satu gambar (foto dan pratinjau), di luar jalur video. */
        fun gambar(src: Bitmap, resep: Resep, kuat: Float): Bitmap {
            val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); val ver = IntArray(2); check(EGL14.eglInitialize(d, ver, 0, ver, 1)) { "GPU tidak siap" }
            val cfg = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
            EGL14.eglChooseConfig(d, intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE), 0, cfg, 0, 1, n, 0)
            val c = EGL14.eglCreateContext(d, cfg[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
            val s = EGL14.eglCreatePbufferSurface(d, cfg[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            check(EGL14.eglMakeCurrent(d, s, s, c)) { "HP ini tidak mendukung OpenGL ES 3" }
            try {
                val w = src.width; val h = src.height; val t = tekstur(0, 0); GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, src, 0); val o = tekstur(w, h); val f = IntArray(1); GLES30.glGenFramebuffers(1, f, 0)
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, f[0]); GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, o, 0); GLES30.glViewport(0, 0, w, h)
                val m = Mesin(resep, kuat); m.siap(w, h); m.gambar(t, 0f)
                val buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder()); GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf); periksa("baca"); m.bebas()
                return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(buf) }
            } finally {
                EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(d, s); EGL14.eglDestroyContext(d, c); EGL14.eglReleaseThread()
            }
        }

        private const val VERT = "#version 300 es\nout vec2 u;void main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));u=p;gl_Position=vec4(p*2.-1.,0.,1.);}"
        private const val HEAD = "#version 300 es\nprecision highp float;precision highp sampler3D;in vec2 u;out vec4 o;uniform sampler2D t;const vec3 Y=vec3(.299,.587,.114);\n"
        private const val KECIL = "uniform vec2 px;void main(){vec3 s=vec3(0.);for(int j=0;j<4;j++)for(int i=0;i<4;i++)s+=texture(t,u+(vec2(i,j)-1.5)*px).rgb;o=vec4(s/16.,1.);}"
        private const val KUADRAT = "uniform vec2 d;void main(){vec2 s=vec2(0.);for(int i=-4;i<=4;i++){float y=dot(texture(t,u+d*float(i)).rgb,Y);s+=vec2(y,y*y);}o=vec4(s/9.,0.,1.);}"
        private const val KOTAK = "uniform vec2 d;void main(){vec2 s=vec2(0.);for(int i=-4;i<=4;i++)s+=texture(t,u+d*float(i)).xy;o=vec4(s/9.,0.,1.);}"
        private const val PANDU = "uniform vec2 d;void main(){vec2 s=vec2(0.);for(int i=-4;i<=4;i++){vec2 m=texture(t,u+d*float(i)).xy;float v=max(m.y-m.x*m.x,0.),k=v/(v+.006);s+=vec2(k,m.x*(1.-k));}o=vec4(s/9.,0.,1.);}"
        private const val TERANG = "void main(){vec3 c=texture(t,u).rgb;float y=max(c.r,max(c.g,c.b));float r=0.;for(int j=0;j<6;j++)for(int i=0;i<6;i++){vec3 q=texture(t,(vec2(i,j)+.5)/6.).rgb;r+=step(.8,max(q.r,max(q.g,q.b)));}o=vec4(c*clamp((y-.68)/.3,0.,1.)*clamp(1.35-r/12.,.15,1.),1.);}"
        private const val KABUR = "uniform vec2 d;void main(){vec3 s=vec3(0.);float w=0.;for(int i=-5;i<=5;i++){float k=exp(-float(i*i)/5.12);s+=texture(t,u+d*float(i)).rgb*k;w+=k;}o=vec4(s/w,1.);}"
        private const val AKHIR = """uniform sampler2D kecil,pandu,kilau,kilauLebar;uniform sampler3D lut;uniform vec2 px;uniform float n,lokal,waktu,kuat;
float acak(vec2 p){vec3 q=fract(vec3(p.xyx)*.1031);q+=dot(q,q.yzx+33.33);return fract((q.x+q.y)*q.z);}
void main(){vec4 m=texture(t,u);vec3 c=m.rgb;float y=dot(c,Y);
 vec3 k=texture(kecil,u).rgb;vec3 ca=c-y,cb=k-dot(k,Y);vec3 dc=abs(ca-cb);float w=clamp((9.-255.*max(dc.r,max(dc.g,dc.b)))/5.,0.,1.);
 float g=y*.25;g+=.125*(dot(texture(t,u+vec2(px.x,0.)).rgb,Y)+dot(texture(t,u-vec2(px.x,0.)).rgb,Y)+dot(texture(t,u+vec2(0.,px.y)).rgb,Y)+dot(texture(t,u-vec2(0.,px.y)).rgb,Y));
 g+=.0625*(dot(texture(t,u+px).rgb,Y)+dot(texture(t,u-px).rgb,Y)+dot(texture(t,u+vec2(px.x,-px.y)).rgb,Y)+dot(texture(t,u+vec2(-px.x,px.y)).rgb,Y));
 vec2 ab=texture(pandu,u).xy;float d=g-(ab.x*y+ab.y);float tambah=lokal*clamp(d*smoothstep(n,n*4.5,abs(d)),-.09,.09);
 vec3 x=clamp(y+tambah+mix(ca,cb,w),0.,1.);x=texture(lut,x*(32./33.)+.5/33.).rgb;
 vec3 b=(texture(kilau,u).rgb+.6*texture(kilauLebar,u).rgb)*.132;x=1.-(1.-x)*(1.-min(b,.6));
 float r=length((u-vec2(.5,.52))/.75);x*=1.-.17*pow(clamp((r-.45)/.65,0.,1.),1.5);
 vec2 q=gl_FragCoord.xy+waktu*vec2(5.33,7.77);x+=(acak(q)+acak(q+17.1)-1.)*(1.7/255.);
 o=vec4(clamp(mix(c,x,kuat),0.,1.),m.a);}"""
    }
}
