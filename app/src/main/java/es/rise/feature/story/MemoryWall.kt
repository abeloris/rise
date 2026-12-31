package es.rise.feature.story

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Texture
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import es.rise.R
import es.rise.core.designsystem.component.ConnectedChoice
import es.rise.core.designsystem.component.Field
import es.rise.core.designsystem.component.PaperPiece
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.component.innerShape
import es.rise.core.designsystem.component.rememberMediaFile
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.IsDarkTheme
import es.rise.core.designsystem.theme.LocalPolaroidStyle
import es.rise.core.designsystem.theme.OnAccent
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.designsystem.theme.ink
import es.rise.core.model.CorchoBackground
import es.rise.core.model.CaptionStyle
import es.rise.core.model.Dates
import es.rise.core.model.MediaType
import es.rise.core.model.MemoryPage
import es.rise.core.model.MemoryPages
import es.rise.core.model.PageItem
import es.rise.core.model.PageItemKind
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.TextLook
import es.rise.core.model.people
import es.rise.core.model.estimatedHeight
import es.rise.core.ui.PhotoViewer
import es.rise.core.ui.StickerImage
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.EmojiEmotions
import es.rise.core.ui.label
import es.rise.core.ui.rememberPhotoPicker
import es.rise.feature.home.corkBackground
import es.rise.feature.plan.MAX_MEMORY_PHOTOS
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Las fotos de un recuerdo, en orden: la portada, las del recuerdo y las de los avances. */
fun memoryPhotos(item: PlanWithProgress): List<String> {
    val plan = item.plan
    val memory = if (plan.status == PlanStatus.CONSEGUIDO) item.memories.map { it.value } + listOfNotNull(plan.photo) else emptyList()
    val progress = item.progress.filter { it.mediaType == MediaType.FOTO }.mapNotNull { it.media }
    return (listOfNotNull(item.cover) + memory + progress).distinct()
}

/** Lo que se puede cambiar de la página de un recuerdo. */
class PageActions(
    val save: (MemoryPage) -> Unit,
    val reset: () -> Unit,
    val addPhotos: (List<Uri>) -> Unit,
    val saveNote: (String) -> Unit,
)

/**
 * Un recuerdo es una página de corcho solo suya: la cartela (qué, cuándo, con quién) y debajo sus
 * fotos y textos, donde se quieran. Rise la coloca la primera vez (la foto principal grande, «Cómo
 * fue» en una nota y las demás en zigzag); con «Editar la página» se mueve todo con un dedo, se
 * gira y se cambia de tamaño con dos, y se añaden textos (nota, rótulo o etiqueta) y fotos.
 * Tocar una foto (sin editar) la abre con zoom.
 */
@Composable
fun MemoryWall(
    item: PlanWithProgress,
    page: MemoryPage,
    stickers: List<StickerChoice>,
    actions: PageActions,
    onClose: () -> Unit,
    onMore: () -> Unit,
) {
    val plan = item.plan
    val locale = remember { Locale.forLanguageTag("es-ES") }
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var viewing by remember { mutableStateOf<Int?>(null) }
    var editingText by remember { mutableStateOf<PageItem?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var pickingSticker by remember { mutableStateOf(false) }
    // Lo que se está moviendo manda sobre lo guardado hasta que se suelta.
    var draft by remember { mutableStateOf(page) }
    var moving by remember { mutableStateOf(false) }
    LaunchedEffect(page) { if (!moving) draft = page }
    val day: LocalDate? = (plan.achievedAt ?: plan.startedAt)?.let { Dates.dateOf(it) }
    val scroll = rememberScrollState()
    var boardTop by remember { mutableIntStateOf(0) }
    var viewport by remember { mutableIntStateOf(0) }
    var boardWidth by remember { mutableIntStateOf(1) }
    val room = MAX_MEMORY_PHOTOS - item.memories.size
    val picker = rememberPhotoPicker(room.coerceAtLeast(1), video = true) { uris -> if (uris.isNotEmpty()) actions.addPhotos(uris.take(room)) }
    val fullText = stringResource(R.string.memories_full, MAX_MEMORY_PHOTOS)
    val styleBackground = LocalPolaroidStyle.current.background

    fun commit(next: MemoryPage) {
        draft = next
        actions.save(next)
    }

    /** Donde se ve ahora la página, en unidades: ahí entra lo nuevo. */
    fun visibleCenterY(): Float {
        val unit = boardWidth / MemoryPages.WIDTH
        return ((scroll.value + viewport / 2f - boardTop) / unit).coerceAtLeast(150f)
    }

    // Cada recuerdo es un corchito: el fondo (puntos, corcho…) ocupa toda la pantalla.
    val pageBackground = draft.background ?: styleBackground
    Box(
        Modifier.fillMaxSize().background(Black)
            .corkBackground(pageBackground, IsDarkTheme, Black, TextFaint.copy(alpha = 0.35f))
            .onSizeChanged { viewport = it.height },
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onClose)
                Spacer(Modifier.weight(1f))
                if (editing) {
                    TextButton(onClick = { editing = false; selected = null }) { Text(stringResource(R.string.action_done), color = Accent) }
                } else {
                    RoundIconButton(Icons.Rounded.Edit, stringResource(R.string.page_edit), { editing = true })
                    Spacer(Modifier.width(8.dp))
                    RoundIconButton(Icons.Rounded.MoreHoriz, stringResource(R.string.action_open_plan), onMore)
                }
            }
            // La cartela, como en un museo.
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 20.dp)) {
                Box(Modifier.width(28.dp).height(3.dp).background(Accent))
                Spacer(Modifier.height(12.dp))
                Text(plan.title, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
                day?.let {
                    Text(
                        it.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", locale)),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextMuted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    stringResource(plan.category.label).uppercase(locale),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                    color = TextFaint,
                    modifier = Modifier.padding(top = 6.dp),
                )
                es.rise.core.ui.PeopleChips(plan.people, Modifier.padding(top = 12.dp))
            }
            // El pie de la portada, como en Ajustes (título, fecha o nada); las demás fotos, sin pie.
            val style = LocalPolaroidStyle.current
            val date = plan.achievedAt?.let { Dates.format(Dates.dateOf(it), style.dateStyle) }
            val caption = when (style.caption) {
                CaptionStyle.TITULO -> plan.title
                CaptionStyle.TITULO_FECHA -> listOfNotNull(plan.title, date).joinToString("  ·  ")
                CaptionStyle.FECHA -> date
                CaptionStyle.NADA -> null
            }
            PageBoard(
                page = draft,
                note = plan.memoryNote,
                cover = item.cover,
                caption = caption,
                editing = editing,
                selected = selected,
                background = pageBackground,
                onSelect = { selected = it },
                onMove = { moved ->
                    moving = true
                    draft = draft.copy(items = draft.items.map { if (it.id == moved.id) moved else it })
                },
                onMoveEnd = {
                    moving = false
                    commit(draft)
                },
                onOpenPhoto = { name ->
                    val all = memoryPhotos(item)
                    viewing = all.indexOf(name).coerceAtLeast(0)
                },
                onEmptyEdit = { editing = true },
                modifier = Modifier
                    .onGloballyPositioned { boardTop = it.positionInParent().y.roundToInt(); boardWidth = it.size.width.coerceAtLeast(1) },
            )
            // El camino: lo que se fue apuntando hasta llegar.
            val notes = item.progress.filter { it.note.isNotBlank() }
            if (notes.isNotEmpty()) {
                Text(
                    stringResource(R.string.progress_section).uppercase(locale),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp, fontWeight = FontWeight.Bold),
                    color = TextMuted,
                    modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 8.dp),
                )
                notes.forEach { p ->
                    Row(Modifier.padding(horizontal = 24.dp, vertical = 6.dp)) {
                        Text(Dates.short(LocalDate.ofEpochDay(p.epochDay)), style = MaterialTheme.typography.labelMedium, color = Accent, modifier = Modifier.width(72.dp))
                        Text(p.note, style = MaterialTheme.typography.bodyMedium, color = TextPrimary.copy(alpha = 0.85f))
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(if (editing) 180.dp else 40.dp))
        }

        if (editing) {
            val current = draft.items.firstOrNull { it.id == selected }
            EditBar(
                selected = current,
                onAddText = {
                    editingText = PageItem(kind = PageItemKind.TEXTO, look = TextLook.NOTA, x = 500f, y = visibleCenterY(), w = 520f, rotation = -1.5f)
                },
                onAddPhotos = { if (room > 0) picker.launch() else Toast.makeText(context, fullText, Toast.LENGTH_SHORT).show() },
                onAddSticker = if (stickers.isEmpty()) null else ({ pickingSticker = true }),
                onBackground = {
                    val all = CorchoBackground.entries
                    val now = draft.background ?: styleBackground
                    commit(draft.copy(background = all[(all.indexOf(now) + 1) % all.size]))
                },
                onReset = { confirmReset = true },
                onEditText = { current?.let { editingText = it } },
                onRemove = {
                    current ?: return@EditBar
                    val hidden = when (current.kind) {
                        PageItemKind.FOTO -> draft.hidden + listOfNotNull(current.photo)
                        PageItemKind.COMO_FUE -> draft.hidden + PageItemKind.COMO_FUE.name
                        PageItemKind.TEXTO, PageItemKind.PEGATINA -> draft.hidden
                    }
                    selected = null
                    commit(draft.copy(items = draft.items - current, hidden = hidden.distinct()))
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    editingText?.let { target ->
        val isNote = target.kind == PageItemKind.COMO_FUE
        TextDialog(
            initial = if (isNote) plan.memoryNote else target.text,
            look = target.look,
            onSave = { text, look ->
                editingText = null
                if (isNote) actions.saveNote(text.trim())
                val exists = draft.items.any { it.id == target.id }
                val updated = target.copy(text = if (isNote) "" else text.trim(), look = look, z = (draft.items.maxOfOrNull { it.z } ?: 0) + 1)
                when {
                    !isNote && text.isBlank() -> if (exists) commit(draft.copy(items = draft.items.filterNot { it.id == target.id }))
                    exists -> commit(draft.copy(items = draft.items.map { if (it.id == target.id) updated else it }))
                    else -> {
                        commit(draft.copy(items = draft.items + updated))
                        selected = updated.id
                    }
                }
            },
            onDismiss = { editingText = null },
        )
    }
    if (pickingSticker) {
        StickerDialog(stickers, onPick = { choice ->
            pickingSticker = false
            val added = PageItem(
                kind = PageItemKind.PEGATINA,
                sticker = choice.file,
                x = 500f,
                y = visibleCenterY(),
                w = 360f,
                aspect = choice.aspect,
                rotation = -6f,
                z = (draft.items.maxOfOrNull { it.z } ?: 0) + 1,
            )
            commit(draft.copy(items = draft.items + added))
            selected = added.id
        }, onDismiss = { pickingSticker = false })
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.page_reset_title)) },
            text = { Text(stringResource(R.string.page_reset_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    selected = null
                    actions.reset()
                }) { Text(stringResource(R.string.page_reset)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    viewing?.let { index ->
        val files = memoryPhotos(item).map { rememberMediaFile(it) }
        if (files.isNotEmpty()) PhotoViewer(files, index.coerceAtMost(files.lastIndex)) { viewing = null } else viewing = null
    }
}

/**
 * La hoja de corcho. Todo va en unidades de página (el ancho es [MemoryPages.WIDTH]): así se ve
 * igual en cualquier móvil. Editando, lo que se toca se elige y sube encima; un dedo lo mueve y
 * dos lo giran y lo cambian de tamaño. Tocar fuera no hace nada (la página sigue bajando).
 */
@Composable
private fun PageBoard(
    page: MemoryPage,
    note: String,
    cover: String?,
    caption: String?,
    editing: Boolean,
    selected: String?,
    background: CorchoBackground,
    onSelect: (String?) -> Unit,
    onMove: (PageItem) -> Unit,
    onMoveEnd: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onEmptyEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val heights = remember { mutableStateMapOf<String, Float>() }
    val items = page.items.filter { it.kind != PageItemKind.COMO_FUE || note.isNotBlank() }.sortedBy { it.z }
    val latest by rememberUpdatedState(items)
    val move by rememberUpdatedState(onMove)
    val moveEnd by rememberUpdatedState(onMoveEnd)
    val select by rememberUpdatedState(onSelect)
    val open by rememberUpdatedState(onOpenPhoto)
    // «Un poco torcidas» apagado: las fotos, rectas.
    val tilted = LocalPolaroidStyle.current.tilted
    fun turnOf(item: PageItem) = if (!tilted && item.kind == PageItemKind.FOTO) 0f else item.rotation

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val unit = constraints.maxWidth / MemoryPages.WIDTH
        val height = page.height(heights)
        fun hit(p: Offset): PageItem? = latest.asReversed().firstOrNull { item ->
            val h = heights[item.id] ?: item.estimatedHeight
            val c = Offset(item.x * unit, item.y * unit)
            val angle = Math.toRadians(-turnOf(item).toDouble())
            val d = p - c
            val lx = d.x * cos(angle) - d.y * sin(angle)
            val ly = d.x * sin(angle) + d.y * cos(angle)
            kotlin.math.abs(lx) <= item.w * unit / 2 && kotlin.math.abs(ly) <= h * unit / 2
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(with(density) { (height * unit).toDp() })
                .pointerInput(editing) {
                    if (!editing) {
                        detectTapGestures { p -> hit(p)?.photo?.let { open(it) } }
                        return@pointerInput
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val target = hit(down.position)
                        select(target?.id)
                        // Fuera de todo: se deja pasar para que la página baje.
                        if (target == null) return@awaitEachGesture
                        down.consume()
                        var current = target.copy(z = (latest.maxOfOrNull { it.z } ?: 0) + 1)
                        move(current)
                        do {
                            val event = awaitPointerEvent()
                            val zoom = event.calculateZoom()
                            val turn = event.calculateRotation()
                            val pan = event.calculatePan()
                            current = current.copy(
                                x = (current.x + pan.x / unit).coerceIn(0f, MemoryPages.WIDTH),
                                y = (current.y + pan.y / unit).coerceAtLeast(0f),
                                w = (current.w * zoom).coerceIn(MemoryPages.MIN_W, MemoryPages.MAX_W),
                                rotation = current.rotation + turn,
                            )
                            move(current)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } while (event.changes.any { it.pressed })
                        moveEnd()
                    }
                },
        ) {
            items.forEach { item ->
                androidx.compose.runtime.key(item.id) {
                    PageThing(
                        item = item.copy(rotation = turnOf(item)),
                        note = note,
                        caption = caption.takeIf { item.photo != null && item.photo == (cover ?: items.firstOrNull { it.kind == PageItemKind.FOTO }?.photo) },
                        unit = unit,
                        selected = editing && item.id == selected,
                        modifier = Modifier.onSizeChanged { heights[item.id] = it.height / unit },
                    )
                }
            }
            if (items.isEmpty()) {
                Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(R.string.page_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                    )
                    if (!editing) {
                        TextButton(onClick = onEmptyEdit) { Text(stringResource(R.string.page_edit), color = Accent) }
                    }
                }
            }
        }
    }
}

/** Una cosa de la página, centrada en su sitio, de su ancho y con su giro. */
@Composable
private fun PageThing(item: PageItem, note: String, unit: Float, selected: Boolean, modifier: Modifier = Modifier, caption: String? = null) {
    val density = LocalDensity.current
    val widthPx = (item.w * unit).roundToInt().coerceAtLeast(1)
    // Los textos crecen con su caja: al cambiarla de tamaño con dos dedos, cambia la letra.
    fun units(value: Float) = with(density) { (value * unit).toSp() }
    Box(
        Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints(minWidth = widthPx, maxWidth = widthPx))
                val x = (item.x * unit - placeable.width / 2f).roundToInt()
                val y = (item.y * unit - placeable.height / 2f).roundToInt()
                layout(constraints.constrainWidth(placeable.width), constraints.constrainHeight(placeable.height)) { placeable.place(x, y) }
            }
            .graphicsLayer { rotationZ = item.rotation }
            .then(modifier)
            .then(if (selected) Modifier.border(2.dp, Accent, RoundedCornerShape(12.dp)) else Modifier),
    ) {
        val style = LocalPolaroidStyle.current
        when (item.kind) {
            PageItemKind.FOTO -> PaperPiece(Modifier.fillMaxWidth(), tilt = 0f, pin = true) {
                Box(contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = item.photo?.let { rememberMediaFile(it) },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f / item.aspect.coerceIn(0.3f, 3f)).clip(innerShape()).background(Surface2),
                    )
                    // Un vídeo: su primer fotograma y el ▶ (tocarlo lo reproduce).
                    if (es.rise.core.data.MediaFiles.isVideo(item.photo)) es.rise.core.ui.PlayBadge(size = with(density) { (item.w * 0.14f * unit).toDp() })
                }
                if (caption != null) {
                    Text(
                        caption,
                        color = style.paper.ink,
                        fontSize = units(item.w * 0.045f),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 2.dp, top = 8.dp, bottom = 4.dp),
                    )
                }
            }
            PageItemKind.PEGATINA -> item.sticker?.let { file ->
                StickerImage(file, Modifier.fillMaxWidth().aspectRatio(1f / item.aspect.coerceIn(0.3f, 3f)), trim = true)
            }
            PageItemKind.TEXTO, PageItemKind.COMO_FUE -> {
                val text = if (item.kind == PageItemKind.COMO_FUE) note else item.text
                when (item.look) {
                    TextLook.NOTA -> PaperPiece(
                        Modifier.fillMaxWidth(),
                        tilt = 0f,
                        pin = true,
                        padding = PaddingValues(horizontal = with(density) { (item.w * 0.05f * unit).toDp() }, vertical = with(density) { (item.w * 0.045f * unit).toDp() }),
                    ) {
                        Text(text, color = style.paper.ink, fontSize = units(item.w * 0.068f), lineHeight = units(item.w * 0.095f))
                    }
                    TextLook.ROTULO -> Text(
                        text,
                        color = TextPrimary,
                        fontSize = units(item.w * 0.1f),
                        lineHeight = units(item.w * 0.12f),
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextLook.ETIQUETA -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text.uppercase(),
                            color = OnAccent,
                            fontSize = units(item.w * 0.075f),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .background(Accent, RoundedCornerShape(4.dp))
                                .padding(horizontal = with(density) { (item.w * 0.04f * unit).toDp() }, vertical = with(density) { (item.w * 0.02f * unit).toDp() }),
                        )
                    }
                }
            }
        }
    }
}

/** Abajo, editando: añadir texto o fotos, cambiar el fondo o recolocar; con algo elegido, cambiarlo o quitarlo. */
@Composable
private fun EditBar(
    selected: PageItem?,
    onAddText: () -> Unit,
    onAddPhotos: () -> Unit,
    onAddSticker: (() -> Unit)?,
    onBackground: () -> Unit,
    onReset: () -> Unit,
    onEditText: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(28.dp)).background(Surface1).padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Text(
            stringResource(R.string.page_hint),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (selected != null) {
                if (selected.kind == PageItemKind.TEXTO || selected.kind == PageItemKind.COMO_FUE) BarButton(Icons.Rounded.Edit, stringResource(R.string.action_edit), onEditText)
                BarButton(Icons.Rounded.Delete, stringResource(R.string.action_remove), onRemove)
            } else {
                BarButton(Icons.Rounded.TextFields, stringResource(R.string.page_add_text), onAddText)
                BarButton(Icons.Rounded.AddPhotoAlternate, stringResource(R.string.resource_add_photo), onAddPhotos)
                onAddSticker?.let { BarButton(Icons.Rounded.EmojiEmotions, stringResource(R.string.page_add_sticker), it) }
                BarButton(Icons.Rounded.Texture, stringResource(R.string.settings_background), onBackground)
                BarButton(Icons.Rounded.Refresh, stringResource(R.string.page_reset), onReset)
            }
        }
    }
}

@Composable
private fun BarButton(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = TextPrimary)
            Text(text, style = MaterialTheme.typography.labelMedium, color = TextPrimary, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** Elegir una pegatina: los personajes desbloqueados, cada uno en su nivel. */
@Composable
private fun StickerDialog(stickers: List<StickerChoice>, onPick: (StickerChoice) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_add_sticker)) },
        text = {
            // Una fila por personaje, con sus niveles conseguidos (hasta 4).
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                stickers.groupBy { it.name }.forEach { (name, levels) ->
                    Text(name, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        levels.sortedBy { it.level }.forEach { s ->
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(Surface2)
                                    .clickable { onPick(s) }.padding(6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                StickerImage(s.file, Modifier.fillMaxWidth().aspectRatio(1f / s.aspect.coerceIn(0.3f, 3f)), trim = true)
                            }
                        }
                        repeat(4 - levels.size.coerceAtMost(4)) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Escribir un texto de la página y elegir cómo se ve. */
@Composable
private fun TextDialog(initial: String, look: TextLook, onSave: (String, TextLook) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var chosen by rememberSaveable { mutableStateOf(look) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_text_title)) },
        text = {
            Column {
                Field("", text, { text = it }, placeholder = stringResource(R.string.page_text_hint), singleLine = false, minLines = 3, container = Surface2)
                Spacer(Modifier.height(16.dp))
                ConnectedChoice(TextLook.entries, chosen, { stringResource(it.label) }, { chosen = it })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text, chosen) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private val TextLook.label: Int
    get() = when (this) {
        TextLook.NOTA -> R.string.look_nota
        TextLook.ROTULO -> R.string.look_rotulo
        TextLook.ETIQUETA -> R.string.look_etiqueta
    }
