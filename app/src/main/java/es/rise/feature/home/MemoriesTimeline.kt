package es.rise.feature.home

import es.rise.core.ui.tourTarget

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Brush
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.ui.icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.rememberMediaFile
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.model.Dates
import es.rise.core.model.Dump
import es.rise.core.model.PlanWithProgress
import es.rise.core.ui.DumpPiece
import es.rise.core.ui.PhotoViewer
import es.rise.core.ui.label
import es.rise.R
import es.rise.core.designsystem.component.PillRow
import es.rise.core.model.Category
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Los recuerdos como portadas, por años (lo más nuevo arriba): una foto por recuerdo, con su
 * día y su título encima. Rise no es una galería: cada recuerdo es un momento importante, y su
 * historia (todas sus fotos y lo que se escribió) está a un toque. Mantener pulsado abre el recuerdo.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MemoriesTimeline(
    plans: List<PlanWithProgress>,
    dumps: List<Dump>,
    contentPadding: PaddingValues,
    onOpenPlan: (String) -> Unit,
    onOpenStory: (String) -> Unit,
    onOpenDump: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = remember { Locale.forLanguageTag("es-ES") }
    // Por categoría: solo se ofrecen las que tienen algo, y solo si hay más de una.
    var filter by rememberSaveable { mutableStateOf<Category?>(null) }
    val categories = remember(plans) { Category.entries.filter { c -> plans.any { it.plan.category == c } } }
    if (filter != null && filter !in categories) filter = null
    val shown = remember(plans, filter) { plans.filter { filter == null || it.plan.category == filter } }
    val byYear = remember(shown) {
        shown.groupBy { item -> item.plan.achievedAt?.let { Dates.dateOf(it).year } }
            .entries.sortedByDescending { it.key ?: 0 }
    }
    val byId = remember(plans) { plans.associateBy { it.plan.id } }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize().background(Black),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (dumps.isNotEmpty()) {
            item(key = "dumps", span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                    items(dumps, key = { it.id }) { dump ->
                        val photos = remember(dump, byId) { dump.photos.filter { it.planId in byId }.map { it.name } }
                        DumpPiece(dump, photos, Modifier.width(124.dp).clickable { onOpenDump(dump.id) })
                    }
                }
            }
        }
        if (categories.size > 1) {
            item(key = "filter", span = { GridItemSpan(maxLineSpan) }) {
                PillRow(
                    options = listOf<Category?>(null) + categories,
                    selected = filter,
                    label = { it?.let { c -> stringResource(c.label) } ?: stringResource(R.string.filter_all) },
                    onSelect = { filter = it },
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }
        val first = byYear.firstOrNull()?.value?.firstOrNull()?.plan?.id
        byYear.forEach { (year, items) ->
            item(key = "y-$year", span = { GridItemSpan(maxLineSpan) }) { YearHeader(year) }
            // Como una revista: una portada grande y luego cuatro pequeñas; sin huecos al final.
            fun wide(i: Int) = i % 5 == 0 || (i == items.lastIndex && (i % 5) % 2 == 1)
            gridItemsIndexed(items, key = { _, it -> it.plan.id }, span = { i, _ -> GridItemSpan(if (wide(i)) maxLineSpan else 1) }) { i, item ->
                MemoryCover(
                    item, locale, wide = wide(i), onOpen = { onOpenStory(item.plan.id) }, onLongOpen = { onOpenPlan(item.plan.id) },
                    modifier = if (item.plan.id == first) Modifier.tourTarget("memory-first") else Modifier,
                )
            }
        }
    }
}

/** "2026" grande, con una raya fina hasta el borde. */
@Composable
private fun YearHeader(year: Int?) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            year?.toString() ?: "—",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
            color = TextPrimary,
        )
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f).height(1.dp).background(TextFaint.copy(alpha = 0.4f)))
    }
}

/**
 * La portada de un recuerdo: la foto a sangre con el día ("12 JUL") y el título abajo, sobre un
 * velo para que se lean. Sin foto, una tarjeta con «Cómo fue» y el título.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemoryCover(item: PlanWithProgress, locale: Locale, wide: Boolean, onOpen: () -> Unit, onLongOpen: () -> Unit, modifier: Modifier = Modifier) {
    val plan = item.plan
    val day: LocalDate? = plan.achievedAt?.let { Dates.dateOf(it) }
    val date = day?.let { "${it.dayOfMonth} ${it.month.getDisplayName(TextStyle.SHORT, locale).trimEnd('.').uppercase(locale)}" }
    val shape = RoundedCornerShape(if (wide) 24.dp else 18.dp)
    val cover = item.cover
    Box(
        modifier.fillMaxWidth().aspectRatio(if (wide) 4f / 3.4f else 4f / 5f).clip(shape).background(Surface1)
            .combinedClickable(onClick = onOpen, onLongClick = onLongOpen),
    ) {
        if (cover != null) {
            MediaImage(cover, Modifier.fillMaxSize(), hidden = plan.blurPhotos)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient((if (wide) 0.35f else 0.45f) to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))))
            if (es.rise.core.data.MediaFiles.isVideo(cover)) es.rise.core.ui.PlayBadge(Modifier.align(Alignment.TopEnd).padding(10.dp), size = 30.dp)
        } else {
            val note = plan.memoryNote.trim()
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Icon(plan.category.icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(22.dp))
                if (note.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(note, style = MaterialTheme.typography.bodyMedium, color = TextMuted, maxLines = 5, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(if (wide) 18.dp else 12.dp)) {
            if (date != null) {
                Text(
                    date,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp),
                    color = if (cover != null) Color.White.copy(alpha = 0.85f) else Accent,
                )
            }
            Text(
                plan.title,
                style = if (wide) MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.titleMedium,
                color = if (cover != null) Color.White else TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // En las grandes, el principio de «Cómo fue»: lo que hace que no sea una foto más.
            val note = plan.memoryNote.trim()
            if (wide && cover != null && note.isNotEmpty()) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
