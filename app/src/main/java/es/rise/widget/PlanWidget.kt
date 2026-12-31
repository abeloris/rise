package es.rise.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.color.ColorProvider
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
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import es.rise.MainActivity
import es.rise.R
import es.rise.RiseApp
import es.rise.core.designsystem.theme.RiseColors
import es.rise.core.designsystem.theme.riseColors
import es.rise.core.model.Dates
import es.rise.core.model.Plan
import es.rise.core.model.firstStep
import es.rise.core.model.PlanStatus
import es.rise.core.model.WhenKind
import es.rise.core.ui.label
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** El plan que enseña cada widget (se elige al ponerlo). */
internal val PLAN_ID_KEY = stringPreferencesKey("plan_id")

/** Lo que enseña el widget, ya en texto: el widget no sabe de recursos de Compose. */
private class PlanCard(val id: String, val overline: String, val title: String, val detail: String?, val photo: Bitmap?)

/** Widget de un plan elegido: su foto, el título y lo siguiente que toca. Tocarlo abre el plan. */
class PlanWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Single
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs: Preferences = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val planId = prefs[PLAN_ID_KEY]
        val container = (context.applicationContext as RiseApp).container
        val accent = container.userData.settings.first().accent
        // Los colores de Rise en oscuro (como el widget del corcho), con el acento de Ajustes.
        val colors = riseColors(context, dark = true, accent = accent).first
        val card = withContext(Dispatchers.IO) {
            val item = planId?.let { pid -> container.plans.plans.first().firstOrNull { it.plan.id == pid } }
            item?.let {
                PlanCard(
                    id = it.plan.id,
                    overline = overline(context, it.plan),
                    title = it.plan.title,
                    detail = detail(context, it.plan),
                    photo = it.cover?.let { name -> es.rise.core.data.CanvasKit.loadPhoto(container.media.file(name), 360) },
                )
            }
        }
        provideContent { Content(card, colors) }
    }

    private fun overline(context: Context, plan: Plan): String = when (plan.status) {
        PlanStatus.EN_MARCHA -> context.getString(R.string.tab_en_marcha)
        PlanStatus.ALGUN_DIA -> context.getString(R.string.tab_algun_dia)
        PlanStatus.CONSEGUIDO -> plan.achievedAt?.let { Dates.short(Dates.dateOf(it)) } ?: context.getString(R.string.tab_corcho)
    } + " · " + context.getString(plan.category.label)

    /** Lo siguiente que toca, o cuándo, o lo mejor que tuvo. */
    private fun detail(context: Context, plan: Plan): String? = when {
        plan.status == PlanStatus.CONSEGUIDO -> plan.memoryNote.ifBlank { plan.achievedAt?.let { Dates.short(Dates.dateOf(it)) } }
        plan.firstStep.isNotBlank() -> context.getString(R.string.widget_next, plan.firstStep)
        plan.whenKind == WhenKind.DIA -> plan.whenEpochDay?.let { Dates.day(LocalDate.ofEpochDay(it)) }
        plan.whenKind != WhenKind.SIN_FECHA -> context.getString(plan.whenKind.label)
        else -> null
    }
}

class PlanWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PlanWidget()
}

@Composable
private fun Content(card: PlanCard?, colors: RiseColors) {
    fun color(c: androidx.compose.ui.graphics.Color) = ColorProvider(c, c)
    val context = LocalContext.current
    val open = Intent(context, MainActivity::class.java).apply {
        if (card != null) putExtra(MainActivity.EXTRA_PLAN, card.id)
    }
    Row(
        GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(color(colors.surface1))
            .padding(12.dp).clickable(actionStartActivity(open)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (card == null) {
            Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(context.getString(R.string.widget_plan_missing), style = TextStyle(color = color(colors.textMuted), fontSize = 13.sp))
            }
            return@Row
        }
        if (card.photo != null) {
            Image(
                provider = ImageProvider(card.photo),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.size(84.dp).cornerRadius(16.dp),
            )
            Spacer(GlanceModifier.width(12.dp))
        }
        Column(GlanceModifier.defaultWeight().fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            Text(card.overline, maxLines = 1, style = TextStyle(color = color(colors.accent), fontSize = 11.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.height(2.dp))
            Text(card.title, maxLines = 3, style = TextStyle(color = color(colors.textPrimary), fontSize = 17.sp, fontWeight = FontWeight.Bold))
            if (card.detail != null) {
                Spacer(GlanceModifier.height(4.dp))
                Text(card.detail, maxLines = 2, style = TextStyle(color = color(colors.textMuted), fontSize = 13.sp))
            }
        }
    }
}
