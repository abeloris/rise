package es.rise.feature.home

import es.rise.core.designsystem.theme.Surface2
import es.rise.core.model.people
import es.rise.core.ui.PeopleChips

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.designsystem.component.EmptyState
import es.rise.core.designsystem.component.GroupGap
import es.rise.core.designsystem.component.PillRow
import es.rise.core.designsystem.component.ShapeBadge
import es.rise.core.designsystem.component.SmallTonalButton
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.Category
import es.rise.core.model.Plan
import es.rise.core.ui.icon
import es.rise.core.ui.label
import es.rise.core.ui.metaText
import es.rise.core.ui.surfaceTint

/** Ideas sin presión: sin contadores ni "hace tanto". */
@Composable
fun AlgunDiaTab(
    plans: List<Plan>,
    header: @Composable () -> Unit,
    onOpen: (String) -> Unit,
    onStart: (Plan) -> Unit,
) {
    if (plans.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            header()
            EmptyState(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.empty_algun_dia_title),
                text = stringResource(R.string.empty_algun_dia_text),
                modifier = Modifier.weight(1f),
            )
        }
        return
    }
    // null = todas. Solo se ofrecen las categorías que tienen algo.
    var filter by rememberSaveable { mutableStateOf<Category?>(null) }
    val categories = Category.entries.filter { c -> plans.any { it.category == c } }
    val shown = plans.filter { filter == null || it.category == filter }

    LazyColumn(contentPadding = PaddingValues(bottom = 112.dp)) {
        item(key = "header") { header() }
        if (categories.size > 1) {
            item(key = "filter") {
                PillRow(
                    options = listOf<Category?>(null) + categories,
                    selected = filter,
                    label = { it?.let { c -> stringResource(c.label) } ?: stringResource(R.string.filter_all) },
                    onSelect = { filter = it },
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }
        }
        itemsIndexed(shown, key = { _, plan -> plan.id }) { index, plan ->
            IdeaRow(
                plan = plan,
                index = index,
                count = shown.size,
                onOpen = { onOpen(plan.id) },
                onStart = { onStart(plan) },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = GroupGap).animateItem(),
            )
        }
    }
}

@Composable
internal fun IdeaRow(plan: Plan, index: Int, count: Int, onOpen: () -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier, startModifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .grouped(index, count)
            .clickable(onClick = onOpen)
            .heightIn(min = 76.dp)
            .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShapeBadge(plan.category.icon, size = 44.dp, shape = MaterialShapes.Cookie7Sided.toShape(), container = plan.category.surfaceTint())
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            // Letra normal: las ideas se leen como una lista, más ligera que lo que está en marcha.
            Text(plan.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val meta = metaText(plan)
            if (meta.isNotEmpty()) {
                Text(meta.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PeopleChips(plan.people, Modifier.padding(top = 6.dp), container = Surface2)
        }
        Spacer(Modifier.size(8.dp))
        SmallTonalButton(stringResource(R.string.action_start), onStart, startModifier)
    }
}
