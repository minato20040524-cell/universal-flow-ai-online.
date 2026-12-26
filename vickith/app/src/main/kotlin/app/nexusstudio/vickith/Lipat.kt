package app.nexusstudio.vickith

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.opengl.*
import android.opengl.GLES30.*
import android.os.*
import android.provider.Settings
import android.util.Log
import android.view.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/**
 * Perpindahan antara Velkith dan Vickith, sama persis di kedua aplikasi.
 *
 * Yang pergi: layarnya melipat diri menjadi permata, lalu permata itu memadat menjadi satu bintang.
 * Yang datang: bintang yang sama mekar menjadi permata dan membuka lipatannya menjadi layar aplikasi itu.
 * Keduanya memakai jam Android yang sama ([TEMU]), jadi bintangnya berdenyut serempak dan tidak ada sambungan.
 * Filmnya hidup di jendela sendiri di atas aplikasi: aplikasi yang sedang bersiap tidak membuatnya tersendat,
 * dan gambar aplikasi yang sudah jadi bisa diambil dari bawahnya.
 */
object Lipat {
    /** Benar di Vickith, salah di Velkith. */
    private const val DI_VICKITH = true
    /** Saat (uptimeMillis) kedua film bertemu di bintang. */
    const val TEMU = "lipat_temu"
    private const val PERGI = 1050f; private const val DATANG = 1300f; private const val TAHAN = 90L; private const val PUDAR = 170f
    private const val HAMPA = 0xFF08090B.toInt()
    /** Tempat tombol pindah di layar ini: lipatan terakhir menutup di sana. */
    private val TOMBOL = if (DI_VICKITH) PointF(.80f, .055f) else PointF(.75f, .13f)

    /** Benar bila layar aplikasi di bawah film sudah jadi dan boleh diambil gambarnya. */
    var siap: () -> Boolean = { true }
    /** Dipanggil saat film selesai dan layar aplikasi sudah terlihat lagi. */
    var selesai: () -> Unit = {}
    private var film: Film? = null; private var dipantau = false
    val sibuk get() = film != null
    /** Benar selama film menutup seluruh layar: gambar berat di bawahnya boleh berhenti, supaya GPU sepenuhnya untuk film. */
    @Volatile var menutup = false; private set

    /** Skala animasi pilihan pengguna di pengaturan HP; nol berarti tanpa animasi. */
    private fun skala(a: Activity) = Settings.Global.getFloat(a.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    private fun diam(a: Activity) = skala(a) == 0f

    /** Melipat layar, lalu memanggil [buka] tepat sebelum bintang. [buka] mengembalikan salah bila aplikasinya tidak bisa dibuka. */
    fun pergi(a: Activity, sentuh: PointF?, buka: (Long) -> Boolean) {
        if (film != null) return
        if (diam(a)) { buka(SystemClock.uptimeMillis()); return }
        potret(a) { g ->
            if (film != null) return@potret
            if (g == null || a.isFinishing) { buka(SystemClock.uptimeMillis()); return@potret }
            pantau(a); val d = a.window.decorView
            film = Film(a, !DI_VICKITH, g, sentuh?.let { PointF((it.x / d.width).coerceIn(0f, 1f), (it.y / d.height).coerceIn(0f, 1f)) } ?: TOMBOL, buka).also { it.tampil() }
        }
    }

    /** Dipanggil saat aplikasi ini dibuka dari pasangannya. Benar bila film kedatangan akan main. */
    fun datang(a: Activity, i: Intent?): Boolean {
        if (diam(a)) { buang(); return false }
        val temu = i?.getLongExtra(TEMU, 0L)?.takeIf { it > 0 && abs(it - SystemClock.uptimeMillis()) < 20_000 } ?: SystemClock.uptimeMillis()
        pantau(a); film?.let { it.mekar(temu); return true }
        film = Film(a, DI_VICKITH, null, TOMBOL, null).also { it.mekar(temu); it.tampilDiAtas() }; return true
    }

    /** Menutup film seketika. */
    fun buang() { val f = film ?: return; film = null; menutup = false; f.tutup(); selesai() }

    private fun pantau(a: Activity) {
        if (dipantau) return; dipantau = true
        a.application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityStarted(a: Activity) { film?.let { if (it.a === a) it.kembali() } }
            override fun onActivityResumed(a: Activity) { film?.let { if (it.a === a) it.kembali() } }
            override fun onActivityPaused(a: Activity) { film?.let { if (it.a === a) it.pernahPergi = true } }
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) { film?.let { if (it.a === a) buang() } }
        })
    }

    private fun permukaan(v: View): SurfaceView? {
        if (v is SurfaceView && v.isShown && v.holder.surface.isValid) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) permukaan(v.getChildAt(i))?.let { return it }
        return null
    }

    /** Gambar layar aplikasi, tanpa jendela film. Null bila tidak bisa. */
    private fun potret(a: Activity, hasil: (Bitmap?) -> Unit) {
        val d = a.window.decorView; if (d.width == 0 || !d.isAttachedToWindow) return hasil(null)
        val z = min(1f, 1080f / min(d.width, d.height)); val m = Handler(Looper.getMainLooper())
        try {
            // Pemutar video kecil di halaman bukan layar aplikasinya.
            val s = permukaan(d)?.takeIf { it.width * it.height > d.width * d.height * .6f }; val g = Bitmap.createBitmap((d.width * z).roundToInt(), (d.height * z).roundToInt(), Bitmap.Config.ARGB_8888)
            if (s == null) { if (Build.VERSION.SDK_INT < 26) return hasil(null); PixelCopy.request(a.window, g, { hasil(if (it == PixelCopy.SUCCESS) g else null) }, m); return }
            // Flutter menggambar di permukaannya sendiri, yang bisa lebih kecil dari jendelanya.
            val p = IntArray(2); s.getLocationInWindow(p)
            if (p[0] == 0 && p[1] == 0 && s.width == d.width && s.height == d.height) PixelCopy.request(s, g, { hasil(if (it == PixelCopy.SUCCESS) g else null) }, m)
            else { val b = Bitmap.createBitmap((s.width * z).roundToInt(), (s.height * z).roundToInt(), Bitmap.Config.ARGB_8888); PixelCopy.request(s, b, { if (it == PixelCopy.SUCCESS) { g.eraseColor(HAMPA); Canvas(g).drawBitmap(b, p[0] * z, p[1] * z, null); hasil(g) } else hasil(null) }, m) }
        } catch (e: Exception) { Log.w("Lipat", e); hasil(null) }
    }

    private fun halus(x: Float): Float { val q = x.coerceIn(0f, 1f); return q * q * (3 - 2 * q) }
    /** Laju lipatan: berangkat dan berhenti lembut. */
    private fun laju(x: Float): Float { val q = x.coerceIn(0f, 1f); return .55f * halus(q) + .45f * q }

    /** Hampa dengan bintangnya, digambar Android sendiri: menutup sela sebelum GPU mengeluarkan gambar pertama. */
    private class Bintang(private val warna: FloatArray) : Drawable() {
        private val c = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun draw(k: Canvas) {
            k.drawColor(HAMPA); val x = bounds.exactCenterX(); val y = bounds.exactCenterY(); val h = bounds.height().toFloat(); val w = Color.rgb((warna[0] * 255).toInt(), (warna[1] * 255).toInt(), (warna[2] * 255).toInt())
            for ((r, a) in listOf(.30f to 0x2E, .11f to 0x70)) { c.shader = RadialGradient(x, y, h * r, (w and 0xFFFFFF) or (a shl 24), w and 0xFFFFFF, Shader.TileMode.CLAMP); k.drawCircle(x, y, h * r, c) }
            c.shader = RadialGradient(x, y, h * .024f, intArrayOf(Color.WHITE, Color.WHITE, 0xFFFFFF), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP); k.drawCircle(x, y, h * .024f, c)
        }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: ColorFilter?) {}
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.OPAQUE
    }

    /** Satu perpindahan. Tetap ada di belakang aplikasi yang dituju, supaya saat kembali bintangnya sudah di sana. */
    private class Film(val a: Activity, keVickith: Boolean, @Volatile private var layar: Bitmap?, @Volatile private var asal: PointF, private val buka: ((Long) -> Boolean)?) : SurfaceHolder.Callback2 {
        private val utama = Handler(Looper.getMainLooper()); private val kotak = Dialog(a, android.R.style.Theme_Translucent_NoTitleBar)
        private val lamaPergi = PERGI * skala(a); private val lamaDatang = DATANG * skala(a)
        @Volatile private var warna = rona(keVickith); @Volatile private var temu = 0L; @Volatile private var mulai = 0L; @Volatile private var baru = layar != null
        @Volatile private var datang = false; @Volatile private var jalan = false; @Volatile private var putaran: Looper? = null; private var utas: Thread? = null
        private var tutup = false; private var dibuka = false; private var menunggu = false; private var tergambar = false; var pernahPergi = false; private var gambarPertama: Runnable? = null
        private fun rona(v: Boolean) = if (v) floatArrayOf(1f, .72f, .77f) else floatArrayOf(.66f, .79f, 1f)

        /**
         * Aplikasi yang baru dinyalakan belum punya jendela, dan jendela yang datang belakangan ada di atas. Jadi film menunggu
         * jendela utama terpasang, dan jendela utama menunggu gambar pertama film: yang terlihat lebih dulu selalu bintangnya.
         */
        fun tampilDiAtas() {
            val d = a.window.decorView; if (d.isAttachedToWindow) return tampil()
            val batas = SystemClock.uptimeMillis() + 2500
            d.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!tutup && !tergambar && SystemClock.uptimeMillis() < batas) { d.postInvalidateOnAnimation(); return false }
                    utama.post { d.viewTreeObserver.removeOnPreDrawListener(this) }; return true
                }
            })
            d.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) { d.removeOnAttachStateChangeListener(this); tampil() }
                override fun onViewDetachedFromWindow(v: View) {}
            })
        }

        fun tampil() {
            if (tutup) return; val w = kotak.window!!; w.setBackgroundDrawable(if (layar != null && !datang) ColorDrawable(0) else Bintang(warna)); w.setWindowAnimations(0); w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); w.setFormat(PixelFormat.TRANSLUCENT)
            // Tidak mengambil fokus: tombol kembali, papan ketik, dan bilah sistem tetap urusan aplikasinya.
            w.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            @Suppress("DEPRECATION") run { w.statusBarColor = 0; w.navigationBarColor = 0; w.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION }
            if (Build.VERSION.SDK_INT >= 29) { w.isNavigationBarContrastEnforced = false; w.isStatusBarContrastEnforced = false }
            w.attributes = w.attributes.apply { if (Build.VERSION.SDK_INT >= 30) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; fitInsetsTypes = 0 } else if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
            val v = SurfaceView(a); v.setZOrderOnTop(true); v.holder.setFormat(PixelFormat.TRANSLUCENT); v.holder.addCallback(this); v.isClickable = true
            kotak.setContentView(v, ViewGroup.LayoutParams(-1, -1)); kotak.setCancelable(false); w.setLayout(-1, -1)
            try { kotak.show() } catch (e: Exception) { Log.w("Lipat", e); if (!dibuka) { dibuka = true; buka?.invoke(SystemClock.uptimeMillis()) }; buang() }
        }

        fun tutup() { if (tutup) return; tutup = true; henti(); utama.removeCallbacksAndMessages(null); try { kotak.dismiss() } catch (_: Exception) {}; layar = null }

        /** Aplikasi ini tampil lagi setelah dilipat, dari mana pun datangnya. */
        fun kembali() { if (pernahPergi && !datang) mekar(SystemClock.uptimeMillis()) }

        /** Mulai menyiapkan pembukaan: menunggu layar di bawah jadi, mengambil gambarnya, lalu membukanya. */
        fun mekar(saat: Long) {
            if (menunggu || mulai > 0) return; val lama = datang; datang = true; menunggu = true; warna = rona(DI_VICKITH); asal = TOMBOL
            if (!lama) temu = min(saat, SystemClock.uptimeMillis() + lamaPergi.toLong()); val batas = SystemClock.uptimeMillis() + if (layar == null) 12_000 else 2500
            var siapSejak = 0L
            fun coba() {
                if (tutup) return; val kini = SystemClock.uptimeMillis()
                if (!jalan && kini < batas) { utama.postDelayed({ coba() }, 16); return }
                // Yang baru selesai digambar butuh beberapa detak untuk sampai ke layar, baru boleh dipotret.
                if (!siap()) siapSejak = 0L else if (siapSejak == 0L) siapSejak = kini
                if (kini < batas && (siapSejak == 0L || kini - siapSejak < 80)) { utama.postDelayed({ coba() }, 16); return }
                potret(a) { g -> if (tutup) return@potret
                    if (g == null && SystemClock.uptimeMillis() < batas) { utama.postDelayed({ coba() }, 60); return@potret }
                    if (g != null) { layar = g; baru = true }; mulai = max(SystemClock.uptimeMillis() + 40, temu + TAHAN); menunggu = false }
            }
            coba()
        }

        private fun getar(k: Int) = utama.post { if (!tutup) a.window.decorView.performHapticFeedback(k) }

        override fun surfaceCreated(h: SurfaceHolder) {}
        override fun surfaceRedrawNeeded(h: SurfaceHolder) {}
        override fun surfaceRedrawNeededAsync(h: SurfaceHolder, selesai: Runnable) { gambarPertama = selesai; utama.postDelayed({ lepas() }, 700) }
        private fun lepas() { tergambar = true; gambarPertama?.run(); gambarPertama = null }
        override fun surfaceDestroyed(h: SurfaceHolder) { henti(); lepas() }
        override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, t: Int) {
            henti(); jalan = true; baru = layar != null
            utas = Thread({ try { gambar(h.surface, w, t) } catch (e: Exception) { Log.w("Lipat", "film tidak bisa digambar", e); utama.post { gagal() } } }, "lipat").apply { priority = Thread.MAX_PRIORITY; start() }
        }
        private fun henti() { jalan = false; putaran?.quit(); utas?.join(800); utas = null }
        private fun gagal() { if (tutup) return; if (!datang && !dibuka) { dibuka = true; buka?.invoke(SystemClock.uptimeMillis()) }; if (film === this) buang() else tutup() }

        private fun gambar(s: Surface, w: Int, h: Int) {
            val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); val v = IntArray(2); check(EGL14.eglInitialize(d, v, 0, v, 1)); val cfg = arrayOfNulls<EGLConfig>(1)
            // Bila tidak ada yang cocok, Android tetap mengisi lariknya; yang menentukan hanya jumlahnya.
            v[0] = 0; for (n in intArrayOf(4, 2, 0)) if (v[0] == 0) EGL14.eglChooseConfig(d, intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_SAMPLE_BUFFERS, if (n > 0) 1 else 0, EGL14.EGL_SAMPLES, n, EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_NONE), 0, cfg, 0, 1, v, 0)
            val c = EGL14.eglCreateContext(d, cfg[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0); val e = EGL14.eglCreateWindowSurface(d, cfg[0], s, intArrayOf(EGL14.EGL_NONE), 0)
            try {
                check(EGL14.eglMakeCurrent(d, e, e, c)) { "EGL" }; val l = Pelukis(a, w, h); layar?.let { l.muat(it) }; baru = false
                Looper.prepare(); putaran = Looper.myLooper(); val detak = Choreographer.getInstance(); var ke = 0; var awal = 0L; var hentak = false; var pudarSejak = 0L; var habis = false
                val tiap = object : Choreographer.FrameCallback {
                    override fun doFrame(ns: Long) {
                        if (!jalan || habis) { Looper.myLooper()!!.quit(); return }
                        detak.postFrameCallback(this); val kini = ns / 1_000_000L
                        if (baru) { baru = false; layar?.let { l.muat(it) } }
                        if (!datang && temu == 0L) { if (ke == 0) awal = kini else if (ke == 1) awal = kini; if (ke >= 1) temu = awal + lamaPergi.toLong() }
                        val m = mulai; var k: Float; var pudar = 1f; var isi = true
                        if (!datang) { k = if (temu == 0L) 0f else laju(1 - (temu - kini) / lamaPergi); if (temu > 0 && kini >= temu - 70 && !dibuka) { dibuka = true; val t = temu; utama.post { berangkat(t) } } }
                        else if (m == 0L || kini < m) { k = if (kini < temu) laju(1 - (temu - kini) / lamaPergi) else 1f; isi = false }
                        else { val x = (kini - m) / lamaDatang; k = 1 - laju(x); if (x >= 1f) { k = 0f
                            if (pudarSejak == 0L) { pudarSejak = kini; utama.post { if (!tutup) kotak.window?.setBackgroundDrawable(ColorDrawable(0)) }; getar(HapticFeedbackConstants.CLOCK_TICK) }
                            pudar = 1 - halus((kini - pudarSejak - 50) / PUDAR); if (pudar <= 0f) habis = true } }
                        if (k >= .995f && !hentak) { hentak = true; getar(HapticFeedbackConstants.CONTEXT_CLICK) }
                        l.gambar(k, isi && layar != null, datang, asal, warna, (kini % 100_000L) / 1000f, if (datang && layar == null && m > 0 && kini >= m) 1 - halus((kini - m) / 500f).also { if (it <= 0f) habis = true } else pudar)
                        if (!EGL14.eglSwapBuffers(d, e)) { Looper.myLooper()!!.quit(); return }
                        menutup = datang && pudarSejak == 0L || !datang && temu > 0
                        if (++ke == 1) utama.post { lepas(); if (!tutup && !datang) kotak.window?.setBackgroundDrawable(Bintang(warna)) }
                        if (habis) { utama.post { if (film === this@Film) buang() }; Looper.myLooper()!!.quit() }
                    }
                }
                if (jalan) { detak.postFrameCallback(tiap); Looper.loop() }
            } finally { putaran = null; menutup = false; EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(d, e); EGL14.eglDestroyContext(d, c); EGL14.eglReleaseThread() }
        }

        private fun berangkat(t: Long) {
            if (tutup) return; val bisa = try { buka?.invoke(t) ?: false } catch (e: Exception) { Log.w("Lipat", e); false }
            // Tidak jadi pindah: layarnya dibuka lagi seperti semula.
            if (!bisa) utama.postDelayed({ mekar(t) }, 120) else utama.postDelayed({ if (!pernahPergi) mekar(t) }, 7000)
        }
    }

    private class Pelukis(private val k: Context, private val w: Int, private val h: Int) {
        private class Program(val id: Int) { private val n = HashMap<String, Int>(); operator fun get(s: String) = n.getOrPut(s) { glGetUniformLocation(id, s) } }
        private fun baca(n: String) = k.assets.open("lipat/$n").bufferedReader().use { it.readText() }.trim()
        private fun program(v: String, f: String): Program {
            val p = glCreateProgram(); val ok = IntArray(1)
            for ((t, s) in listOf(GL_VERTEX_SHADER to v, GL_FRAGMENT_SHADER to f)) { val x = glCreateShader(t); glShaderSource(x, s); glCompileShader(x); glGetShaderiv(x, GL_COMPILE_STATUS, ok, 0); check(ok[0] == 1) { glGetShaderInfoLog(x) }; glAttachShader(p, x) }
            glLinkProgram(p); glGetProgramiv(p, GL_LINK_STATUS, ok, 0); check(ok[0] == 1) { glGetProgramInfoLog(p) }; return Program(p)
        }
        private val ruang = program("#version 300 es\nout vec2 u;void main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));u=p;gl_Position=vec4(p*2.-1.,0.,1.);}", baca("ruang.frag"))
        private val serpih = program(baca("serpih.vert"), baca("serpih.frag")); private val debu = program(baca("debu.vert"), baca("debu.frag"))
        private val va = IntArray(2).also { glGenVertexArrays(2, it, 0) }; private var tek = 0; private val jala = jala(); private val n = jala.size / 14

        init {
            glBindVertexArray(va[0]); val b = IntArray(1); glGenBuffers(1, b, 0); glBindBuffer(GL_ARRAY_BUFFER, b[0])
            glBufferData(GL_ARRAY_BUFFER, jala.size * 4, ByteBuffer.allocateDirect(jala.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(jala).also { it.position(0) }, GL_STATIC_DRAW)
            for ((i, z, o) in listOf(Triple(0, 4, 0), Triple(1, 3, 16), Triple(2, 3, 28), Triple(3, 4, 40))) { glEnableVertexAttribArray(i); glVertexAttribPointer(i, z, GL_FLOAT, false, 56, o) }
        }

        fun muat(g: Bitmap) {
            if (tek != 0) glDeleteTextures(1, intArrayOf(tek), 0); val t = IntArray(1); glGenTextures(1, t, 0); tek = t[0]; glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, tek); GLUtils.texImage2D(GL_TEXTURE_2D, 0, g, 0); glGenerateMipmap(GL_TEXTURE_2D)
            for ((p, x) in listOf(GL_TEXTURE_MIN_FILTER to GL_LINEAR_MIPMAP_LINEAR, GL_TEXTURE_MAG_FILTER to GL_LINEAR, GL_TEXTURE_WRAP_S to GL_CLAMP_TO_EDGE, GL_TEXTURE_WRAP_T to GL_CLAMP_TO_EDGE)) glTexParameteri(GL_TEXTURE_2D, p, x)
        }

        fun gambar(k: Float, isi: Boolean, datang: Boolean, asal: PointF, warna: FloatArray, jam: Float, pudar: Float) {
            val arah = if (datang) -1f else 1f; val susut = 1 - halus((k - .74f) / .26f).pow(1.6f) * .985f
            fun pakai(p: Program) {
                glUseProgram(p.id); glUniform1f(p["k"], k); glUniform1f(p["rasio"], w / h.toFloat()); glUniform1f(p["putar"], arah * 5.2f * k * k); glUniform1f(p["susut"], susut); glUniform2f(p["asal"], asal.x, asal.y); glUniform3fv(p["warna"], 1, warna, 0)
                glUniform1f(p["pudar"], pudar); glUniform1f(p["jam"], jam); glUniform1f(p["arah"], arah); glUniform1f(p["datang"], if (datang && isi) 1f else 0f); glUniform1f(p["tinggi"], h.toFloat()); glUniform1i(p["layar"], 0)
            }
            glViewport(0, 0, w, h); glDepthMask(true); glClearColor(0f, 0f, 0f, 0f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT); glDisable(GL_DEPTH_TEST); glDisable(GL_BLEND); glBindVertexArray(va[1]); pakai(ruang); glDrawArrays(GL_TRIANGLES, 0, 3)
            if (isi && k < .995f && tek != 0) { glEnable(GL_DEPTH_TEST); glBindVertexArray(va[0]); pakai(serpih); glDrawArrays(GL_TRIANGLES, 0, n) }
            if (isi && k > 0f && k < 1f) { glEnable(GL_DEPTH_TEST); glDepthMask(false); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); glBindVertexArray(va[1]); pakai(debu); glDrawArrays(GL_POINTS, 0, 260) }
        }

        /** Potongan berlian: delapan sisi, meja di atas, sembilan lingkar yang bergeser setengah langkah. Layar dibelah menurut pola yang sama. */
        private fun jala(): FloatArray {
            var z = 20040524; fun acak(): Float { z = (z * 1103515245 + 12345) and 0x7fffffff; return z / 2147483647f }
            val c = arrayOf(floatArrayOf(0f, 0f, .150f), floatArrayOf(.11f, .58f, .150f), floatArrayOf(.23f, .84f, .108f), floatArrayOf(.36f, 1f, .048f), floatArrayOf(.48f, .95f, .004f), floatArrayOf(.61f, .74f, -.052f), floatArrayOf(.74f, .50f, -.106f), floatArrayOf(.87f, .26f, -.160f), floatArrayOf(1f, 0f, -.215f)); val s = 8
            val baris = c.mapIndexed { b, (v, r, y) -> (if (b % 2 == 1) List(s + 1) { it / s.toFloat() } else listOf(0f) + List(s) { (it + .5f) / s } + 1f).map { x ->
                val a = (x - .5f) * 2 * PI.toFloat(); val q = r * .165f * if (b % 2 == 0 && (x == 0f || x == 1f)) cos(PI.toFloat() / s) else 1f; floatArrayOf(x, v, sin(a) * q, y, cos(a) * q) } }
            val d = ArrayList<Float>()
            fun segitiga(vararg t: FloatArray) {
                val m = FloatArray(5) { j -> (t[0][j] + t[1][j] + t[2][j]) / 3 }; val r = floatArrayOf(acak(), acak(), acak())
                for (n in 0..2) { val e = t[n]; for (x in floatArrayOf(e[0], e[1], m[0], m[1], e[2], e[3], e[4], m[2], m[3], m[4], n.toFloat(), r[0], r[1], r[2])) d.add(x) }
            }
            for (b in 0 until c.size - 1) { val p = baris[b]; val q = baris[b + 1]; var i = 0; var j = 0
                while (i < p.size - 1 || j < q.size - 1) if (j == q.size - 1 || (i < p.size - 1 && p[i + 1][0] <= q[j + 1][0])) { segitiga(p[i], q[j], p[i + 1]); i++ } else { segitiga(p[i], q[j], q[j + 1]); j++ } }
            return d.toFloatArray()
        }
    }
}
