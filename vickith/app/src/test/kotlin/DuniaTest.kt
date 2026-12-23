package app.nexusstudio.vickith

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.*
import java.nio.*

class DuniaTest {
    @Test fun cahayaDibelokkan() {
        val (u, e) = Dunia.tabel(); assertTrue(u.all { it.isFinite() && it in 0f..1f })
        // Jauh dari lubang hitam, pembelokan mendekati 2/b (satuan jari-jari horizon).
        val b = 2.598076f + (22 - 2.598076f) * (1 - 1f / Dunia.TX) * (1 - 1f / Dunia.TX); assertEquals(2 / b, e.last() - Math.PI.toFloat(), .015f)
        assertEquals(1f, u[(Dunia.TY - 1) * Dunia.TX + 100], 0f) // di dalam batas: tertelan
    }

    /** Menulis semua angka film ke folder, supaya gambarnya bisa dilihat tanpa HP. */
    @Test fun tulis() {
        val ke = System.getProperty("potret") ?: ""; assumeTrue(ke.isNotEmpty()); val d = File(ke, "dunia").apply { mkdirs() }
        fun simpan(n: String, a: FloatArray) = File(d, n).writeBytes(ByteBuffer.allocate(a.size * 4).order(ByteOrder.LITTLE_ENDIAN).also { it.asFloatBuffer().put(a) }.array())
        val (u, e) = Dunia.tabel(); simpan("u.bin", u); simpan("e.bin", e); simpan("bentuk.bin", Dunia.bentuk); val s = Dunia.Saat(); val o = ArrayList<Float>()
        val logo = floatArrayOf(-.449f, .975f, .117f); val nama = floatArrayOf(-.296f, .975f, .235f, .038f)
        for (i in 0 until 560) { val t = i / 60f; val c = (((t - 4.9f) / 2.4f).coerceIn(0f, 1f)).let { it * it * it * (it * (it * 6 - 15) + 10) }; Dunia.isi(s, t, t, logo, nama, floatArrayOf(.10f, .40f, 21f, 1f), c, 0f, 0f)
            o.addAll(s.semua().toList()) }
        simpan("film.bin", o.toFloatArray()); File(d, "info.txt").writeText("${o.size / 560} ${Dunia.awalKristal} ${Dunia.bentuk.size / 7}"); assertTrue(o.all { it.isFinite() })
    }
}
