package es.rise.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import es.rise.MainActivity
import es.rise.R
import es.rise.RiseApp
import es.rise.core.designsystem.theme.inkFor
import es.rise.core.designsystem.theme.paperFor
import es.rise.core.designsystem.theme.riseColors
import es.rise.core.model.AppFont
import es.rise.core.model.Dates
import es.rise.core.model.PlanStatus
import es.rise.core.model.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.min
import java.io.File

private const val MAX_PIECES = 3

/**
 * El widget del corcho: los 3 últimos recuerdos como en el corcho (fondo, papel, sujeción, pie y
 * giro de Ajustes), dibujados en una imagen. Tocarlo abre el corcho.
 */
class CorchoWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as RiseApp).container
        val (pieces, look) = withContext(Dispatchers.IO) {
            val settings = container.userData.settings.first()
            val pieces = container.plans.plans.first()
                .filter { it.plan.status == PlanStatus.CONSEGUIDO }
                .sortedByDescending { it.plan.achievedAt }
                .take(MAX_PIECES)
                .map { item ->
                    WidgetPiece(
                        id = item.plan.id,
                        title = item.plan.title,
                        photo = item.cover?.let { es.rise.core.data.CanvasKit.loadPhoto(container.media.file(it), 480) },
                        date = item.plan.achievedAt?.let { Dates.format(Dates.dateOf(it), settings.dateStyle) },
                        note = item.noteText,
                    )
                }
            pieces to look(context, settings)
        }
        provideContent { Content(pieces, look) }
    }

    /** Los colores del tema oscuro (los widgets van siempre en oscuro) con el acento de Ajustes. */
    private fun look(context: Context, settings: Settings): WidgetLook {
        val colors = riseColors(context, dark = true, accent = settings.accent).first
        val font = if (settings.font == AppFont.SISTEMA) Typeface.DEFAULT else es.rise.core.data.CanvasKit.font(context)
        return WidgetLook(
            background = settings.background,
            base = colors.background.toArgb(),
            dots = colors.textFaint.copy(alpha = 0.35f).toArgb(),
            paper = settings.paper.paperFor(colors).toArgb(),
            ink = settings.paper.inkFor(colors).toArgb(),
            accent = colors.accent.toArgb(),
            metal = colors.textMuted.toArgb(),
            text = colors.textMuted.toArgb(),
            pin = settings.pin,
            caption = settings.caption,
            tilted = settings.tilted,
            font = font,
        )
    }
}

class CorchoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CorchoWidget()
}

/** Como mucho 1200 px por lado: los widgets tienen poca memoria para imágenes. */
private const val MAX_SIDE_PX = 1200

@Composable
private fun Content(pieces: List<WidgetPiece>, look: WidgetLook) {
    val context = LocalContext.current
    val size = LocalSize.current
    val density = context.resources.displayMetrics.density
    val scale = min(1f, MAX_SIDE_PX / (maxOf(size.width.value, size.height.value) * density))
    val empty = context.getString(R.string.widget_empty)
    val image = remember(size, pieces, look) {
        CorchoWidgetImage.render(
            pieces, look,
            (size.width.value * density * scale).toInt(), (size.height.value * density * scale).toInt(),
            density * scale, empty,
        )
    }
    val open = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_CORCHO)
    Box(GlanceModifier.fillMaxSize().cornerRadius(24.dp).clickable(actionStartActivity(open))) {
        Image(
            provider = ImageProvider(image),
            contentDescription = context.getString(R.string.tab_corcho),
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize(),
        )
    }
}
