package es.rise.core.data

import java.io.ByteArrayInputStream
import java.io.File
import java.util.Base64
import java.util.zip.ZipInputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * El regalo que llega de la página: `regalo.bin` = "RISE1" + IV (12 bytes) + el .zip cifrado con
 * AES-256-GCM. La llave (32 bytes, base64url) solo va en el QR: sin ella, el archivo de la página
 * no sirve de nada. El .zip lleva `historia.json` (el Wrap) y sus fotos, sin carpetas.
 */
object GiftPackage {
    private val MAGIC = "RISE1".toByteArray()
    private const val IV = 12
    const val MAX_BYTES = 300L * 1024 * 1024
    private const val MAX_ENTRIES = 2_000

    class BadKey : Exception()
    class Damaged : Exception()

    fun parseKey(text: String?): ByteArray? =
        runCatching { Base64.getUrlDecoder().decode(text!!.trim().trimEnd('=')) }.getOrNull()?.takeIf { it.size == 32 }

    fun decrypt(data: ByteArray, key: ByteArray): ByteArray {
        if (data.size < MAGIC.size + IV + 16 || !data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) throw Damaged()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, data, MAGIC.size, IV))
        // Si la llave no es la de este archivo, GCM no lo da por bueno.
        return runCatching { cipher.doFinal(data, MAGIC.size + IV, data.size - MAGIC.size - IV) }.getOrElse { throw BadKey() }
    }

    /** Deja los ficheros del .zip en [target] (vacía). Solo nombres sueltos, sin rutas. */
    fun unpack(zip: ByteArray, target: File) {
        target.mkdirs()
        var count = 0
        ZipInputStream(ByteArrayInputStream(zip)).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                if (++count > MAX_ENTRIES) throw Damaged()
                val name = entry.name
                if (entry.isDirectory || !MediaFiles.isSafeName(name)) continue
                File(target, name).outputStream().use { input.copyTo(it) }
            }
        }
        if (!File(target, "historia.json").isFile) throw Damaged()
    }
}
