package es.rise.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import es.rise.MainActivity
import es.rise.R
import es.rise.RiseApp
import es.rise.core.data.CanvasKit
import es.rise.core.designsystem.theme.riseColors
import es.rise.core.model.Dates
import es.rise.core.model.PlanStatus
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Lo que enseña el widget: un recuerdo, ya en texto. */
private class MemoryCard(val id: String, val title: String, val date: String?, val note: String, val photo: Bitmap?)

/**
 * El widget de Recuerdos: un recuerdo cada día (como «¿Te acuerdas?»), con su foto a sangre, el
 * día y el título. Tocarlo abre ese recuerdo. Sencillo a propósito: una foto pequeña y texto de
 * Glance (las imágenes grandes no caben en un widget y lo dejaban en blanco).
 */
class CorchoWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as RiseApp).container
        val accent = container.userData.settings.first().accent
        val colors = riseColors(context, dark = true, accent = accent).first
        val card = withContext(Dispatchers.IO) {
            val memories = container.plans.plans.first()
                .filter { it.plan.status == PlanStatus.CONSEGUIDO }
                .sortedByDescending { it.plan.achievedAt }
            // Mejor uno con foto; cada día, otro.
            val pool = memories.filter { it.cover != null }.ifEmpty { memories }
            pool.takeIf { it.isNotEmpty() }?.let { list ->
                val item = list[(LocalDate.now().toEpochDay() % list.size).toInt()]
                MemoryCard(
                    id = item.plan.id,
                    title = item.plan.title,
                    date = item.plan.achievedAt?.let { Dates.day(Dates.dateOf(it)) },
                    note = item.plan.memoryNote,
                    photo = item.cover?.let { name ->
                        runCatching { CanvasKit.loadPhoto(container.media.file(name), 520)?.copy(Bitmap.Config.RGB_565, false) }.getOrNull()
                    },
                )
            }
        }
        provideContent { Content(card, colors.surface1, colors.textPrimary, colors.textMuted, colors.accent) }
    }
}

class CorchoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CorchoWidget()
}

@Composable
private fun Content(card: MemoryCard?, surface: Color, text: Color, muted: Color, accent: Color) {
    fun color(c: Color) = ColorProvider(c, c)
    val context = LocalContext.current
    val open = Intent(context, MainActivity::class.java).apply {
        if (card != null) putExtra(MainActivity.EXTRA_PLAN, card.id) else putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_CORCHO)
    }
    Box(
        GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(color(surface)).clickable(actionStartActivity(open)),
        contentAlignment = Alignment.BottomStart,
    ) {
        if (card == null) {
            Box(GlanceModifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text(context.getString(R.string.widget_empty), style = TextStyle(color = color(muted), fontSize = 13.sp))
            }
            return@Box
        }
        if (card.photo != null) {
            Image(
                provider = ImageProvider(card.photo),
                contentDescription = card.title,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }
        val onPhoto = card.photo != null
        Column(
            GlanceModifier.fillMaxWidth()
                .background(color(if (onPhoto) Color.Black.copy(alpha = 0.45f) else surface))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            card.date?.let {
                Text(it.uppercase(), maxLines = 1, style = TextStyle(color = color(if (onPhoto) Color.White else accent), fontSize = 11.sp, fontWeight = FontWeight.Bold))
            }
            Text(card.title, maxLines = 2, style = TextStyle(color = color(if (onPhoto) Color.White else text), fontSize = 16.sp, fontWeight = FontWeight.Bold))
            if (!onPhoto && card.note.isNotBlank()) {
                Text(card.note, maxLines = 3, style = TextStyle(color = color(muted), fontSize = 13.sp))
            }
        }
    }
}
