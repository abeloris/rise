package es.rise

import es.rise.core.data.GiftPackage
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class GiftPackageTest {
    private val key = ByteArray(32).also { SecureRandom().nextBytes(it) }

    /** Como lo cifra la página del regalo (WebCrypto, AES-GCM con etiqueta de 128 bits). */
    private fun seal(plain: ByteArray, key: ByteArray): ByteArray {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return "RISE1".toByteArray() + iv + cipher.doFinal(plain)
    }

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> files.forEach { (n, c) -> z.putNextEntry(ZipEntry(n)); z.write(c.toByteArray()); z.closeEntry() } }
        return out.toByteArray()
    }

    @Test
    fun opensWithTheRightKeyOnly() {
        val plain = zip("historia.json" to "{}", "a.jpg" to "x")
        val sealed = seal(plain, key)
        assertArrayEquals(plain, GiftPackage.decrypt(sealed, key))
        val other = key.copyOf().also { it[0] = (it[0] + 1).toByte() }
        runCatching { GiftPackage.decrypt(sealed, other) }.let { assert(it.exceptionOrNull() is GiftPackage.BadKey) }
    }

    @Test
    fun keysComeAsBase64Url() {
        val text = Base64.getUrlEncoder().withoutPadding().encodeToString(key)
        assertArrayEquals(key, GiftPackage.parseKey(text))
        assertNull(GiftPackage.parseKey("corta"))
        assertNull(GiftPackage.parseKey(null))
    }

    @Test
    fun unpacksOnlyPlainNames() {
        val dir = Files.createTempDirectory("regalo").toFile()
        GiftPackage.unpack(zip("historia.json" to "{}", "../fuera.jpg" to "x", "foto.jpg" to "y"), dir)
        assertEquals(setOf("historia.json", "foto.jpg"), dir.list()!!.toSet())
        assertFalse(File(dir.parentFile, "fuera.jpg").exists())
        dir.deleteRecursively()
    }

    /** Un regalo.bin "RISE2" hecho por el mismo código que regalo.html (en node; trozos de 64 bytes). */
    @Test
    fun decryptsTheChunkedGiftFromThePage() {
        val sealed = File(javaClass.classLoader!!.getResource("regalo-rise2.bin")!!.toURI())
        val out = Files.createTempFile("regalo", ".zip").toFile()
        GiftPackage.decrypt(sealed, ByteArray(32) { 7 }, out)
        assertArrayEquals(ByteArray(200) { it.toByte() }, out.readBytes())
        // Con otra llave, no; cortado (sin el último trozo), tampoco.
        assert(runCatching { GiftPackage.decrypt(sealed, ByteArray(32) { 8 }, out) }.exceptionOrNull() is GiftPackage.BadKey)
        val cut = Files.createTempFile("cortado", ".bin").toFile().apply { writeBytes(sealed.readBytes().copyOf(9 + 2 * (12 + 64 + 16))) }
        assert(runCatching { GiftPackage.decrypt(cut, ByteArray(32) { 7 }, out) }.exceptionOrNull() is GiftPackage.Damaged)
    }
}
