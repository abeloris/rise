package es.rise.core.data

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import es.rise.BuildConfig
import es.rise.core.model.Category
import es.rise.core.model.PlanStatus
import es.rise.core.model.StickerLevels
import es.rise.core.model.WrapCharacter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Las pegatinas desbloqueadas, como paquete de WhatsApp: cada personaje en todos los niveles que ya
 * tiene. WhatsApp pide de 3 a 30, WebP de 512 × 512 (menos de 100 KB) y un icono PNG de 96 × 96; las
 * lee de [WhatsAppStickerProvider]. Se preparan en `files/whatsapp/` al tocar el botón.
 */
class WhatsAppStickers(
    private val context: Context,
    private val stickers: StickerImages,
    private val plans: PlansRepository,
) {
    data class Unlocked(val character: WrapCharacter, val level: Int, val file: String)

    /** Lo desbloqueado ahora (los recuerdos regalados cuentan, como en el Wrap). */
    suspend fun unlocked(): List<Unlocked> {
        val done = plans.plans.first().filter { it.plan.status == PlanStatus.CONSEGUIDO }.groupingBy { it.plan.category }.eachCount()
        return stickers.characters().flatMap { c ->
            val level = StickerLevels.level(done[c.category()] ?: 0).let { if (it == 0 && BuildConfig.PRUEBAS) 1 else it }
            (1..level).mapNotNull { l -> c.file(l)?.let { Unlocked(c, l, it) } }.distinctBy { it.file }
        }
    }

    fun installed(): Boolean = WHATSAPP_PACKAGES.any { name ->
        runCatching { context.packageManager.getPackageInfo(name, 0) }.isSuccess
    }

    /** Prepara los archivos y da el intent para añadirlas a WhatsApp; null si hay menos de 3. */
    suspend fun prepare(): Intent? {
        val list = unlocked().take(MAX)
        if (list.size < MIN) return null
        withContext(Dispatchers.Default) {
            val dir = dir(context).apply { deleteRecursively(); mkdirs() }
            val lines = list.mapNotNull { item ->
                val bitmap = stickers.trimmedBitmap(item.file, 480) ?: return@mapNotNull null
                val name = item.file.substringBeforeLast('.') + ".webp"
                File(dir, name).writeBytes(webp(square(bitmap, STICKER_SIZE, 16)))
                listOf(name, emoji(item.character.category()), "${item.character.nombre} ${item.level}").joinToString("\t")
            }
            // El icono: el primero de lo que hay (en pequeño, sin margen casi).
            stickers.trimmedBitmap(list.first().file, 96)?.let { icon ->
                val out = ByteArrayOutputStream()
                square(icon, TRAY_SIZE, 4).compress(Bitmap.CompressFormat.PNG, 100, out)
                File(dir, TRAY).writeBytes(out.toByteArray())
            }
            File(dir, INDEX).writeText(lines.joinToString("\n"))
            // WhatsApp vuelve a leerlas solo si cambia la versión: cambia con lo que hay.
            File(dir, VERSION).writeText(lines.joinToString().hashCode().toUInt().toString())
        }
        return Intent(ACTION_ENABLE).apply {
            putExtra("sticker_pack_id", PACK_ID)
            putExtra("sticker_pack_authority", authority(context))
            putExtra("sticker_pack_name", PACK_NAME)
        }
    }

    private fun square(bitmap: Bitmap, size: Int, margin: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val box = size - 2f * margin
        val scale = minOf(box / bitmap.width, box / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        val left = (size - w) / 2f
        val top = (size - h) / 2f
        Canvas(out).drawBitmap(bitmap, null, RectF(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    @Suppress("DEPRECATION")
    private fun webp(bitmap: Bitmap): ByteArray {
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        var quality = 90
        while (true) {
            val out = ByteArrayOutputStream()
            bitmap.compress(format, quality, out)
            if (out.size() < MAX_BYTES || quality <= 30) return out.toByteArray()
            quality -= 10
        }
    }

    private fun emoji(category: Category): String = when (category) {
        Category.AVENTURAS -> "🌿,😊"
        Category.YO -> "✨,😎"
        Category.PROYECTOS -> "😈,💰"
    }

    companion object {
        const val PACK_ID = "rise"
        const val PACK_NAME = "Rise"
        private const val ACTION_ENABLE = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
        private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
        const val MIN = 3
        private const val MAX = 30
        private const val STICKER_SIZE = 512
        private const val TRAY_SIZE = 96
        private const val MAX_BYTES = 100 * 1024
        internal const val TRAY = "tray.png"
        internal const val INDEX = "pegatinas.txt"
        internal const val VERSION = "version.txt"

        fun authority(context: Context) = context.packageName + ".whatsapp"
        internal fun dir(context: Context) = File(context.filesDir, "whatsapp")
    }
}

/** Lo que WhatsApp lee del paquete (su formato: metadata, stickers y stickers_asset). */
class WhatsAppStickerProvider : ContentProvider() {
    override fun onCreate() = true

    private fun dir() = WhatsAppStickers.dir(context!!)

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor? {
        val parts = uri.pathSegments
        return when (parts.firstOrNull()) {
            "metadata" -> pack()
            "stickers" -> stickers()
            else -> null
        }
    }

    private fun pack(): Cursor {
        val cursor = MatrixCursor(
            arrayOf(
                "sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon",
                "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email",
                "sticker_pack_publisher_website", "sticker_pack_privacy_policy_website",
                "sticker_pack_license_agreement_website", "image_data_version", "whatsapp_will_not_cache_stickers",
                "animated_sticker_pack",
            ),
        )
        if (!File(dir(), WhatsAppStickers.INDEX).isFile) return cursor
        val version = runCatching { File(dir(), WhatsAppStickers.VERSION).readText() }.getOrDefault("1")
        cursor.addRow(
            arrayOf<Any>(
                WhatsAppStickers.PACK_ID, WhatsAppStickers.PACK_NAME, WhatsAppStickers.PACK_NAME, WhatsAppStickers.TRAY,
                "", "", "", "", "", "", version, 0, 0,
            ),
        )
        return cursor
    }

    private fun stickers(): Cursor {
        val cursor = MatrixCursor(arrayOf("sticker_file_name", "sticker_emoji", "sticker_accessibility_text"))
        runCatching { File(dir(), WhatsAppStickers.INDEX).readLines() }.getOrDefault(emptyList()).forEach { line ->
            val cols = line.split('\t')
            if (cols.size >= 3) cursor.addRow(arrayOf(cols[0], cols[1], cols[2]))
        }
        return cursor
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        val parts = uri.pathSegments
        if (parts.size != 3 || parts[0] != "stickers_asset" || parts[1] != WhatsAppStickers.PACK_ID) return null
        val name = parts[2]
        if (!MediaFiles.isSafeName(name)) return null
        val file = File(dir(), name).takeIf { it.isFile } ?: return null
        return AssetFileDescriptor(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY), 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    }

    override fun getType(uri: Uri): String? {
        val authority = WhatsAppStickers.authority(context!!)
        val parts = uri.pathSegments
        return when (parts.firstOrNull()) {
            "metadata" -> if (parts.size > 1) "vnd.android.cursor.item/vnd.$authority.metadata" else "vnd.android.cursor.dir/vnd.$authority.metadata"
            "stickers" -> "vnd.android.cursor.dir/vnd.$authority.stickers"
            "stickers_asset" -> if (parts.lastOrNull()?.endsWith(".png") == true) "image/png" else "image/webp"
            else -> null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}
