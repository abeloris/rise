package es.rise.feature.story

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import es.rise.R
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.component.rememberMediaFile
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.model.Dates
import es.rise.core.model.MediaType
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.ui.PhotoViewer
import es.rise.core.ui.label
import es.rise.core.ui.withText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Un recuerdo como se cuelga en casa, no como una historia: arriba la foto que primero viene a la
 * cabeza, grande y enmarcada, con su cartela (qué, cuándo, con quién); debajo, el resto colgadas a
 * su tamaño, en dos columnas como una pared de cuadros; luego «Cómo fue» y el camino (los
 * avances). Todo hacia abajo, a su ritmo; tocar un cuadro lo abre con zoom.
 */
@Composable
fun MemoryWall(item: PlanWithProgress, onClose: () -> Unit, onMore: () -> Unit) {
    val plan = item.plan
    val locale = remember { Locale.forLanguageTag("es-ES") }
    val photos = remember(item) {
        val memory = if (plan.status == PlanStatus.CONSEGUIDO) item.memories.map { it.value } + listOfNotNull(plan.photo) else emptyList()
        val progress = item.progress.filter { it.mediaType == MediaType.FOTO }.mapNotNull { it.media }
        (listOfNotNull(item.cover) + memory + progress).distinct()
    }
    var viewing by remember { mutableStateOf<Int?>(null) }
    val day: LocalDate? = (plan.achievedAt ?: plan.startedAt)?.let { Dates.dateOf(it) }

    Column(Modifier.fillMaxSize().background(Black).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onClose)
            Spacer(Modifier.weight(1f))
            RoundIconButton(Icons.Rounded.MoreHoriz, stringResource(R.string.action_open_plan), onMore)
        }
        // La cartela, como en un museo.
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 4.dp)) {
            Box(Modifier.width(28.dp).height(3.dp).background(Accent))
            Spacer(Modifier.height(12.dp))
            Text(plan.title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
            day?.let {
                Text(
                    it.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", locale)),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextMuted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            val meta = listOfNotNull(stringResource(plan.category.label).uppercase(locale), withText(plan))
            Text(
                meta.joinToString("  ·  "),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                color = TextFaint,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        // Todas las fotos, como una pared de cuadros: dos columnas desfasadas, cada una a su tamaño.
        if (photos.isNotEmpty()) {
            if (photos.size == 1) {
                Frame(photos[0], Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp)) { viewing = 0 }
            } else {
                Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0, 1).forEach { column ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (column == 1) Spacer(Modifier.height(32.dp))
                            photos.forEachIndexed { i, name ->
                                if (i % 2 == column) Frame(name) { viewing = i }
                            }
                        }
                    }
                }
            }
        }
        // «Cómo fue»: la nota de detrás de la foto.
        plan.memoryNote.trim().takeIf { it.isNotEmpty() }?.let { note ->
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp).height(IntrinsicSize.Min)) {
                Box(Modifier.width(2.dp).fillMaxHeight().background(TextFaint.copy(alpha = 0.5f)))
                Text(
                    note,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                    color = TextPrimary.copy(alpha = 0.9f),
                    modifier = Modifier.padding(start = 14.dp),
                )
            }
        }
        // El camino: lo que se fue apuntando hasta llegar.
        val notes = item.progress.filter { it.note.isNotBlank() }
        if (notes.isNotEmpty()) {
            Text(
                stringResource(R.string.progress_section).uppercase(locale),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp, fontWeight = FontWeight.Bold),
                color = TextMuted,
                modifier = Modifier.padding(start = 24.dp, top = 32.dp, bottom = 8.dp),
            )
            notes.forEach { p ->
                Row(Modifier.padding(horizontal = 24.dp, vertical = 6.dp)) {
                    Text(
                        Dates.short(LocalDate.ofEpochDay(p.epochDay)),
                        style = MaterialTheme.typography.labelMedium,
                        color = Accent,
                        modifier = Modifier.width(72.dp),
                    )
                    Text(p.note, style = MaterialTheme.typography.bodyMedium, color = TextPrimary.copy(alpha = 0.85f))
                }
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(40.dp))
    }
    viewing?.let { index ->
        val files = photos.map { rememberMediaFile(it) }
        PhotoViewer(files, index) { viewing = null }
    }
}

/** Un cuadro: la foto entera, con las esquinas apenas redondeadas. */
@Composable
private fun Frame(name: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AsyncImage(
        model = rememberMediaFile(name),
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Surface2).clickable(onClick = onClick),
    )
}
