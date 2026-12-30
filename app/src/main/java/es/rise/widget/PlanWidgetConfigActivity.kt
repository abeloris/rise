package es.rise.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import es.rise.R
import es.rise.RiseApp
import es.rise.core.designsystem.component.EmptyState
import es.rise.core.designsystem.component.GroupGap
import es.rise.core.designsystem.component.ScreenHeader
import es.rise.core.designsystem.component.SectionTitle
import es.rise.core.designsystem.component.ShapeBadge
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.theme.RiseTheme
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.ui.icon
import es.rise.core.ui.surfaceTint
import es.rise.core.ui.withText
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets

/** Al poner el widget de un plan (o al tocar "cambiar"), se elige cuál enseña. */
class PlanWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Si se sale sin elegir, el widget no se pone.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val plans = (application as RiseApp).container.plans.plans.map { all ->
            // Primero lo que está en marcha, luego las ideas y al final el corcho.
            listOf(PlanStatus.EN_MARCHA, PlanStatus.ALGUN_DIA, PlanStatus.CONSEGUIDO).associateWith { status ->
                all.map { it.plan }.filter { it.status == status }
            }.filterValues { it.isNotEmpty() }
        }
        val settings = (application as RiseApp).container.userData.settings
        setContent {
            val appSettings by settings.collectAsStateWithLifecycle(initialValue = null)
            val loaded = appSettings ?: return@setContent
            RiseTheme(loaded) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val groups by plans.collectAsStateWithLifecycle(initialValue = null)
                    val current = groups
                    Column(Modifier.fillMaxSize().systemBarsPadding()) {
                        ScreenHeader(title = stringResource(R.string.widget_pick_title), big = false)
                        if (current != null && current.isEmpty()) {
                            EmptyState(
                                icon = Icons.Rounded.Widgets,
                                title = stringResource(R.string.widget_pick_empty_title),
                                text = stringResource(R.string.widget_pick_empty_text),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                            current?.forEach { (status, list) ->
                                item(key = "h-$status") {
                                    SectionTitle(
                                        stringResource(
                                            when (status) {
                                                PlanStatus.EN_MARCHA -> R.string.tab_en_marcha
                                                PlanStatus.ALGUN_DIA -> R.string.tab_algun_dia
                                                PlanStatus.CONSEGUIDO -> R.string.tab_corcho
                                            },
                                        ),
                                        Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp),
                                    )
                                }
                                itemsIndexed(list, key = { _, it -> it.id }) { index, plan ->
                                    PlanRow(plan, index, list.size) { pick(widgetId, plan.id) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun pick(widgetId: Int, planId: String) {
        lifecycleScope.launch {
            val glanceId = GlanceAppWidgetManager(this@PlanWidgetConfigActivity).getGlanceIdBy(widgetId)
            updateAppWidgetState(this@PlanWidgetConfigActivity, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                prefs.toMutablePreferences().apply { this[PLAN_ID_KEY] = planId }
            }
            PlanWidget().update(this@PlanWidgetConfigActivity, glanceId)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
    }
}

@androidx.compose.runtime.Composable
private fun PlanRow(plan: Plan, index: Int, count: Int, onClick: () -> Unit) {
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = GroupGap).fillMaxWidth().grouped(index, count).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShapeBadge(plan.category.icon, size = 40.dp, shape = MaterialShapes.Cookie7Sided.toShape(), container = plan.category.surfaceTint())
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(plan.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            withText(plan)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = TextMuted) }
        }
    }
}
