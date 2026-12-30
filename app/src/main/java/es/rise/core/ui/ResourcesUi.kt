package es.rise.core.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import es.rise.R
import es.rise.core.designsystem.component.ShapeBadge
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.model.Links

/** Foto de un plan en pequeño. [model]: lo que entiende Coil (un File o una Uri). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoThumb(
    model: Any,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    Box(modifier.size(96.dp)) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(Surface2)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        )
        if (onRemove != null) RemoveBadge(onRemove, Modifier.align(Alignment.TopEnd).padding(4.dp))
    }
}

@Composable
private fun RemoveBadge(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(28.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape)) {
        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_remove), tint = Color.White, modifier = Modifier.size(16.dp))
    }
}

/** Un enlace en una lista agrupada: su nombre (o la web) y la web debajo. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkRow(
    url: String,
    label: String,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val host = Links.host(url)
    Row(
        modifier.fillMaxWidth().grouped(index, count).combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShapeBadge(Icons.Rounded.Link, size = 40.dp, shape = MaterialShapes.Cookie6Sided.toShape(), container = Surface3)
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label.ifBlank { host }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (label.isNotBlank()) {
                Text(host, style = MaterialTheme.typography.bodySmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_remove), tint = TextMuted)
            }
        }
    }
}

/** "+ Foto" y "+ Enlace". */
@Composable
fun AddResourceButtons(onPhoto: () -> Unit, onLink: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallIconButton(stringResource(R.string.resource_add_photo), Icons.Rounded.AddPhotoAlternate, onPhoto)
        SmallIconButton(stringResource(R.string.resource_add_link), Icons.Rounded.AddLink, onLink)
    }
}

@Composable
private fun SmallIconButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Surface3, contentColor = TextPrimary),
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Pide un enlace (y, si se quiere, un nombre). Lo devuelve ya normalizado. */
@Composable
fun LinkDialog(onAdd: (url: String, label: String) -> Unit, onDismiss: () -> Unit) {
    var url by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf("") }
    val normalized = Links.normalize(url)
    val colors = TextFieldDefaults.colors(
        focusedContainerColor = Surface3,
        unfocusedContainerColor = Surface3,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.link_title)) },
        text = {
            Column {
                TextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = { Text(stringResource(R.string.link_hint_url), color = TextFaint) },
                    singleLine = true,
                    isError = url.isNotBlank() && normalized == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    shape = MaterialTheme.shapes.medium,
                    colors = colors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    if (url.isNotBlank() && normalized == null) stringResource(R.string.link_invalid) else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp).height(18.dp),
                )
                TextField(
                    value = label,
                    onValueChange = { label = it },
                    placeholder = { Text(stringResource(R.string.link_hint_label), color = TextFaint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    shape = MaterialTheme.shapes.medium,
                    colors = colors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    normalized?.let { onAdd(it, label.trim()) }
                    onDismiss()
                },
                enabled = normalized != null,
            ) { Text(stringResource(R.string.action_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Una foto a pantalla completa; se cierra tocando. */
@Composable
fun PhotoViewer(model: Any, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onDismiss)) {
            AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
    }
}
