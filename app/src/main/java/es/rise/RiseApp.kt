package es.rise

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
import es.rise.core.data.AssetsWrapRepository
import es.rise.core.data.BackupRepository
import es.rise.core.data.ZipBackupRepository
import es.rise.core.data.DataStoreUserDataRepository
import es.rise.core.data.GiftExporter
import es.rise.core.data.GiftDownloader
import es.rise.core.data.MediaFiles
import es.rise.core.data.OfflinePlansRepository
import es.rise.core.data.PlanExports
import es.rise.core.data.PlansRepository
import es.rise.core.data.DumpsRepository
import es.rise.core.data.OfflineDumpsRepository
import es.rise.core.data.UserDataRepository
import es.rise.core.data.UserMessages
import es.rise.core.data.WrapRepository
import es.rise.core.database.RiseDatabase
import androidx.glance.appwidget.updateAll
import es.rise.core.model.PlanStatus
import es.rise.widget.CorchoWidget
import es.rise.widget.PlanWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Las dependencias de la app, creadas una vez (inyección a mano: no hace falta Hilt para esto). */
class AppContainer(context: Context) {
    private val database = RiseDatabase.create(context)
    val media = MediaFiles(context)
    val userData: UserDataRepository = DataStoreUserDataRepository(context)
    val plans: PlansRepository = OfflinePlansRepository(database.plans(), media)
    val dumps: DumpsRepository = OfflineDumpsRepository(database.plans())
    val giftDownloader = GiftDownloader(context.filesDir)
    val wrap: WrapRepository = AssetsWrapRepository(context.assets, plans, userData, media, giftDownloader.giftDir)
    val stickers = es.rise.core.data.StickerImages(wrap)
    val whatsapp = es.rise.core.data.WhatsAppStickers(context, stickers, plans)
    val backup: BackupRepository = ZipBackupRepository(database.plans(), media, userData, context.contentResolver, context.cacheDir)
    val messages = UserMessages()
    val gift = GiftExporter(plans, media, context.contentResolver)
    val exports = PlanExports(context, media)

    /** Para lo que debe terminar aunque se cierre la pantalla (guardar un plan con sus fotos). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

class RiseApp : Application(), SingletonImageLoader.Factory {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Los widgets se rehacen cuando cambia lo que enseñan: los recuerdos (el del corcho) o los
        // planes (el de un plan), y los ajustes del corcho o del color.
        container.appScope.launch {
            combine(
                container.plans.plans.map { all ->
                    all.filter { it.plan.status == PlanStatus.CONSEGUIDO }
                        .map { listOf(it.plan.id, it.plan.title, it.cover, it.plan.achievedAt, it.noteText) }
                },
                container.userData.settings.map { listOf(it.paper, it.pin, it.caption, it.tilted, it.dateStyle, it.background, it.accent, it.font) },
            ) { a, b -> a to b }
                .distinctUntilChanged()
                .drop(1)
                .collect { runCatching { CorchoWidget().updateAll(this@RiseApp) } }
        }
        container.appScope.launch {
            combine(
                container.plans.plans.map { all -> all.map { it.plan to it.cover } },
                container.userData.settings.map { it.accent },
            ) { a, b -> a to b }
                .distinctUntilChanged()
                .drop(1)
                .collect { runCatching { PlanWidget().updateAll(this@RiseApp) } }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                val thumbs = es.rise.core.data.VideoThumbnails(java.io.File(cacheDir, "miniaturas"))
                add(thumbs.UriFactory())
                add(thumbs.FileFactory())
                // Por si no sale ningún fotograma con lo de arriba.
                add(VideoFrameDecoder.Factory())
            }
            .build()
}
