package es.rise.feature.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.Field
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.PillRow
import es.rise.core.designsystem.component.RiseSheet
import es.rise.core.designsystem.component.SheetFieldColor
import es.rise.core.designsystem.component.SheetTitle
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.OnAccent
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.Links
import es.rise.core.model.MAX_PINNED
import es.rise.core.model.PinLayout
import es.rise.core.model.PinPiece
import es.rise.core.model.Plan
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.ResourceKind
import es.rise.core.ui.CorchoPiece
import es.rise.core.ui.isWide
import es.rise.core.ui.label

/**
 * "Colocar en el corcho": arriba se ve cómo quedará; debajo se elige la pieza (por defecto, la
 * de la categoría) y lo que esa pieza necesita. Lo de las otras piezas se guarda igual: al
 * volver a una, está como se dejó.
 */
@Composable
fun PinSheet(item: PlanWithProgress, onSave: (Plan) -> Unit, onAddPhotos: () -> Unit, onDismiss: () -> Unit) {
    val firstLink = item.resources.firstOrNull { it.kind == ResourceKind.ENLACE }?.value
    var draft by remember { mutableStateOf(item.plan) }
    var link by remember { mutableStateOf(item.plan.pinLink ?: firstLink.orEmpty()) }
    val preview = item.copy(plan = draft.copy(pinLink = Links.normalize(link)))
    val piece = preview.chosenPiece
    val linkValid = link.isBlank() || Links.normalize(link) != null

    RiseSheet(onDismiss) {
        SheetTitle(stringResource(R.string.pin_title))
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            CorchoPiece(
                preview,
                Modifier.widthIn(max = if (preview.isWide) 360.dp else 220.dp).fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(16.dp))
        PillRow(
            options = PinPiece.entries,
            selected = piece,
            label = { stringResource(it.label) },
            // La de la categoría se guarda como "sin elegir": si cambia la categoría, cambia con ella.
            onSelect = { draft = draft.copy(piece = it.takeIf { choice -> choice != preview.defaultPiece }) },
            contentPadding = PaddingValues(0.dp),
        )
        Text(
            stringResource(R.string.pin_default_piece, stringResource(preview.defaultPiece.label)),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
        )
        Spacer(Modifier.height(20.dp))

        when (piece) {
            PinPiece.POLAROID -> {
                SectionLabel(stringResource(R.string.pin_subtitle, MAX_PINNED))
                PhotoChooser(item.photos, draft.pinned, MAX_PINNED, onAddPhotos, badge = { "${it + 1}" }) { pinned ->
                    // Al pasar de una foto a dos, una disposición que se note.
                    val layout = if (pinned.size >= 2 && draft.pinLayout == PinLayout.SOLA) PinLayout.ABANICO else draft.pinLayout
                    draft = draft.copy(pinned = pinned, pinLayout = layout)
                }
                Spacer(Modifier.height(16.dp))
                if (draft.pinned.size >= 2) {
                    PillRow(
                        options = PinLayout.entries,
                        selected = draft.pinLayout,
                        label = { stringResource(it.label) },
                        onSelect = { draft = draft.copy(pinLayout = it) },
                        contentPadding = PaddingValues(0.dp),
                    )
                } else if (item.photos.size >= 2) {
                    Hint(stringResource(R.string.pin_need_two))
                }
            }
            PinPiece.PEGATINA -> {
                SectionLabel(stringResource(R.string.pin_icon))
                PhotoChooser(
                    item.photos,
                    listOfNotNull(preview.stickerIcon),
                    max = 1,
                    onAddPhotos = onAddPhotos,
                    badge = { null },
                ) { draft = draft.copy(pinIcon = it.lastOrNull()) }
                Spacer(Modifier.height(16.dp))
                Field(
                    label = stringResource(R.string.pin_link),
                    value = link,
                    onChange = { link = it },
                    placeholder = stringResource(R.string.pin_link_placeholder),
                    container = SheetFieldColor,
                )
                if (!linkValid) Hint(stringResource(R.string.link_invalid))
            }
            PinPiece.ANTES_DESPUES -> {
                SectionLabel(stringResource(R.string.pin_before_after))
                val labels = listOf(stringResource(R.string.piece_before), stringResource(R.string.piece_after))
                PhotoChooser(item.photos, draft.pinned.take(2), max = 2, onAddPhotos, badge = { labels.getOrNull(it) }) {
                    draft = draft.copy(pinned = it)
                }
            }
            PinPiece.CIFRA -> {
                SectionLabel(stringResource(R.string.pin_figure))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(
                        stringResource(R.string.pin_figure_from), draft.figureFrom, { draft = draft.copy(figureFrom = it.take(12)) },
                        Modifier.weight(1f), placeholder = "5", container = SheetFieldColor,
                    )
                    Field(
                        stringResource(R.string.pin_figure_to), draft.figureTo, { draft = draft.copy(figureTo = it.take(12)) },
                        Modifier.weight(1f), placeholder = "21", container = SheetFieldColor,
                    )
                    Field(
                        stringResource(R.string.pin_figure_unit), draft.figureUnit, { draft = draft.copy(figureUnit = it.take(20)) },
                        Modifier.weight(1f), placeholder = "km", container = SheetFieldColor,
                    )
                }
            }
            PinPiece.NOTA -> {
                Field(
                    label = stringResource(R.string.pin_note),
                    value = draft.memoryNote,
                    onChange = { draft = draft.copy(memoryNote = it) },
                    placeholder = stringResource(R.string.field_memory_note),
                    singleLine = false,
                    minLines = 3,
                    container = SheetFieldColor,
                )
            }
        }

        if (piece != PinPiece.CIFRA && piece != PinPiece.NOTA && item.photos.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Surface2)
                    .toggleable(value = draft.blurPhotos, role = Role.Switch) { draft = draft.copy(blurPhotos = it) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.pin_blur), style = MaterialTheme.typography.titleMedium)
                }
                Switch(checked = draft.blurPhotos, onCheckedChange = null)
            }
        }

        Spacer(Modifier.height(24.dp))
        AccentButton(
            stringResource(R.string.action_save),
            {
                val pinned = draft.pinned.filter { it in item.photos }.distinct().take(MAX_PINNED)
                onSave(
                    draft.copy(
                        pinned = pinned,
                        pinLayout = if (pinned.size < 2) PinLayout.SOLA else draft.pinLayout,
                        // El de la lista del plan no se guarda: así, si cambia, la pegatina lo sigue.
                        pinLink = Links.normalize(link)?.takeIf { it != firstLink && link.trim() != firstLink },
                        figureFrom = draft.figureFrom.trim(),
                        figureTo = draft.figureTo.trim(),
                        figureUnit = draft.figureUnit.trim(),
                        memoryNote = draft.memoryNote.trim(),
                    ),
                )
                onDismiss()
            },
            Modifier.fillMaxWidth(),
            enabled = linkValid,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = TextMuted, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = TextMuted, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
}

/**
 * Las fotos del plan para tocarlas en orden (hasta [max]); [badge] dice qué pone en cada una
 * elegida (1, 2… o Antes / Ahora). Con [max] = 1, tocar otra la cambia. Al final, añadir fotos.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoChooser(
    photos: List<String>,
    selected: List<String>,
    max: Int,
    onAddPhotos: () -> Unit,
    badge: (Int) -> String?,
    onChange: (List<String>) -> Unit,
) {
    var full by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEach { name ->
            val order = selected.indexOf(name)
            val description = if (order >= 0) badge(order) ?: stringResource(R.string.pin_order, order + 1) else ""
            Box(
                Modifier.size(76.dp)
                    .clip(MaterialTheme.shapes.small)
                    .then(if (order >= 0) Modifier.border(3.dp, Accent, MaterialTheme.shapes.small) else Modifier)
                    .semantics {
                        this.selected = order >= 0
                        if (description.isNotEmpty()) contentDescription = description
                    }
                    .clickable {
                        full = false
                        when {
                            order >= 0 -> onChange(selected - name)
                            max == 1 -> onChange(listOf(name))
                            selected.size >= max -> full = true
                            else -> onChange(selected + name)
                        }
                    },
            ) {
                MediaImage(name, Modifier.size(76.dp))
                val text = if (order >= 0) badge(order) else null
                if (text != null) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(5.dp).height(22.dp).widthIn(min = 22.dp)
                            .background(Accent, CircleShape).padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(text, style = MaterialTheme.typography.labelMedium, color = OnAccent) }
                }
            }
        }
        val add = stringResource(R.string.action_add_photos)
        Box(
            Modifier.size(76.dp).clip(MaterialTheme.shapes.small).background(Surface2)
                .clickable(onClickLabel = add, onClick = onAddPhotos),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = add, tint = TextMuted) }
    }
    if (full) Hint(stringResource(R.string.pin_max, max))
}
