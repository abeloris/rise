package es.rise.feature.settings

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.CompositionLocalProvider
import es.rise.core.ui.LocalTourTargets
import es.rise.core.ui.TourOverlay
import es.rise.core.ui.TourStep
import es.rise.core.ui.TourTargets
import es.rise.core.ui.tourTarget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import es.rise.R
import es.rise.core.data.UserDataRepository
import es.rise.core.designsystem.component.GroupGap
import es.rise.core.designsystem.component.PillRow
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.component.ScreenHeader
import es.rise.core.designsystem.component.SectionTitle
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.theme.AccentPalette
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.IsDarkTheme
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.designsystem.theme.riseColors
import es.rise.core.designsystem.theme.supportsDynamicColor
import es.rise.core.model.AccentChoice
import es.rise.core.model.CaptionStyle
import es.rise.core.model.Category
import es.rise.core.model.CorchoBackground
import es.rise.core.model.DateStyle
import es.rise.core.model.Dates
import es.rise.core.model.PaperColor
import es.rise.core.model.AppFont
import es.rise.core.designsystem.theme.family
import es.rise.core.designsystem.theme.Surface2
import androidx.compose.foundation.horizontalScroll
import es.rise.core.model.PinStyle
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.designsystem.theme.LocalPolaroidStyle
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.ink
import es.rise.core.designsystem.theme.paper
import es.rise.core.ui.PlanPolaroid
import es.rise.feature.home.corkBackground
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.Switch
import androidx.compose.ui.draw.clip
import java.time.LocalDate
import es.rise.core.model.Settings
import es.rise.core.model.DayPicker
import es.rise.core.model.PhotoSource
import androidx.compose.material.icons.rounded.PhotoLibrary
import android.Manifest
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.runtime.LaunchedEffect
import es.rise.core.data.PhoneCalendar
import es.rise.core.data.PhoneCalendarInfo
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import es.rise.BuildConfig
import es.rise.core.data.BackupException
import es.rise.core.data.BackupRepository
import es.rise.core.data.GiftExporter
import es.rise.core.data.UserMessages
import es.rise.core.model.ThemeMode
import es.rise.navigation.riseViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val userData: UserDataRepository,
    private val backup: BackupRepository,
    private val messages: UserMessages,
    private val gift: GiftExporter? = null,
    private val whatsapp: es.rise.core.data.WhatsAppStickers? = null,
) : ViewModel() {
    /** Solo con WhatsApp en el móvil y al menos 3 pegatinas desbloqueadas (lo que pide WhatsApp). */
    private val whatsAppReady = kotlinx.coroutines.flow.MutableStateFlow(false)
    val canWhatsApp: StateFlow<Boolean> get() = whatsAppReady

    init {
        viewModelScope.launch { whatsAppReady.value = checkWhatsApp() }
    }

    private suspend fun checkWhatsApp(): Boolean {
        val stickers = whatsapp ?: return false
        return stickers.installed() && stickers.unlocked().size >= es.rise.core.data.WhatsAppStickers.MIN
    }

    fun whatsAppIntent(onReady: (android.content.Intent) -> Unit) = viewModelScope.launch {
        val intent = runCatching { whatsapp?.prepare() }.getOrNull()
        if (intent != null) onReady(intent) else messages.show(R.string.message_file_failed)
    }

    val settings: StateFlow<Settings?> = userData.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setTheme(theme: ThemeMode) = viewModelScope.launch { userData.setTheme(theme) }

    fun setAccent(accent: AccentChoice) = viewModelScope.launch { userData.setAccent(accent) }


    fun update(change: (Settings) -> Settings) = viewModelScope.launch { userData.updateSettings(change) }

    fun export(uri: Uri) = viewModelScope.launch {
        runCatching { backup.export(uri) }
            .onSuccess { messages.show(R.string.message_backup_saved) }
            .onFailure { messages.show(R.string.message_file_failed) }
    }

    fun import(uri: Uri) = viewModelScope.launch {
        runCatching { backup.import(uri) }
            .onSuccess { messages.show(R.string.message_backup_restored) }
            .onFailure {
                messages.show(
                    when (it) {
                        is BackupException.NotABackup -> R.string.message_backup_not_rise
                        is BackupException.TooNew -> R.string.message_backup_too_new
                        else -> R.string.message_backup_damaged
                    },
                )
            }
    }

    fun exportGift(uri: Uri) = viewModelScope.launch {
        val exporter = gift ?: return@launch
        runCatching { exporter.export(uri) }
            .onSuccess { messages.show(R.string.message_gift_saved) }
            .onFailure { messages.show(R.string.message_file_failed) }
    }
}

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onReplayWrap: () -> Unit,
    viewModel: SettingsViewModel = riseViewModel {
        SettingsViewModel(it.userData, it.backup, it.messages, it.gift.takeIf { BuildConfig.PRUEBAS }, it.whatsapp)
    },
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val canWhatsApp by viewModel.canWhatsApp.collectAsStateWithLifecycle()
    // WhatsApp pide que se abra «para resultado» (mira quién se lo pide).
    val toWhatsApp = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let { viewModel.export(it) }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importUri = it }
    val giftExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let { viewModel.exportGift(it) }
    }
    val backupName = stringResource(R.string.backup_file_name, LocalDate.now().toString())
    SettingsScreen(
        settings = settings ?: return,
        onBack = onBack,
        onTheme = { viewModel.setTheme(it) },
        onAccent = { viewModel.setAccent(it) },
        onChange = { viewModel.update(it) },
        data = SettingsData(
            export = { exporter.launch(backupName) },
            import = { importer.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
            replayWrap = onReplayWrap,
            gift = if (BuildConfig.PRUEBAS) ({ giftExporter.launch("regalo-rise.zip") }) else null,
            whatsapp = if (canWhatsApp) ({ viewModel.whatsAppIntent { runCatching { toWhatsApp.launch(it) } } }) else null,
        ),
    )
    importUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { importUri = null },
            title = { Text(stringResource(R.string.import_title)) },
            text = { Text(stringResource(R.string.import_text)) },
            confirmButton = { TextButton(onClick = { viewModel.import(uri); importUri = null }) { Text(stringResource(R.string.action_restore)) } },
            dismissButton = { TextButton(onClick = { importUri = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Los cambios se ven al momento en toda la app: no hay botón de guardar. */
@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onAccent: (AccentChoice) -> Unit,
    onChange: ((Settings) -> Settings) -> Unit,
    data: SettingsData,
    modifier: Modifier = Modifier,
) {
    val tourTargets = remember { TourTargets() }
    val whatsappRow = remember { BringIntoViewRequester() }
    CompositionLocalProvider(LocalTourTargets provides tourTargets) {
    Box(modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().background(Black).verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(bottom = 32.dp),
    ) {
        ScreenHeader(
            title = stringResource(R.string.settings_title),
            navigation = { RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack) },
        )
        SectionTitle(stringResource(R.string.settings_appearance), Modifier.padding(start = 24.dp, bottom = 8.dp), icon = Icons.Rounded.Palette)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(GroupGap)) {
            Row(index = 0, count = 3, title = stringResource(R.string.settings_theme)) {
                PillRow(
                    options = ThemeMode.entries,
                    selected = settings.theme,
                    label = { stringResource(it.label) },
                    onSelect = onTheme,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                )
            }
            Row(index = 1, count = 3, title = stringResource(R.string.settings_accent)) {
                AccentPicker(settings.accent, onAccent, Modifier.padding(horizontal = 16.dp))
            }
            Row(index = 2, count = 3, title = stringResource(R.string.settings_font)) {
                FontPicker(settings.font, { value -> onChange { it.copy(font = value) } })
            }
        }
        // El corcho es lo más personal: todo a la vista, con la muestra encima para ver cada cambio.
        Spacer(Modifier.height(28.dp))
        SectionTitle(stringResource(R.string.settings_corcho), Modifier.padding(start = 24.dp, bottom = 8.dp), icon = Icons.Rounded.PushPin)
        CorchoPreview(Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(GroupGap))
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(GroupGap)) {
            val count = 5
            Row(index = 0, count = count, title = stringResource(R.string.settings_background)) {
                PillRow(
                    CorchoBackground.entries, settings.background, { stringResource(it.label) },
                    { value -> onChange { it.copy(background = value) } },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                )
            }
            Row(index = 1, count = count, title = stringResource(R.string.settings_paper)) {
                PaperPicker(settings.paper, { value -> onChange { it.copy(paper = value) } }, Modifier.padding(horizontal = 16.dp))
            }
            Row(index = 2, count = count, title = stringResource(R.string.settings_pin)) {
                PillRow(
                    PinStyle.entries, settings.pin, { stringResource(it.label) },
                    { value -> onChange { it.copy(pin = value) } },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                )
            }
            Row(index = 3, count = count, title = stringResource(R.string.settings_caption)) {
                PillRow(
                    CaptionStyle.entries, settings.caption, { stringResource(it.label) },
                    { value -> onChange { it.copy(caption = value) } },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                )
                // La fecha solo se elige si se escribe.
                if (settings.caption == CaptionStyle.TITULO_FECHA || settings.caption == CaptionStyle.FECHA) {
                    val today = remember { LocalDate.now() }
                    Spacer(Modifier.height(12.dp))
                    PillRow(
                        options = DateStyle.entries,
                        selected = settings.dateStyle,
                        label = { Dates.format(today, it) },
                        onSelect = { style -> onChange { it.copy(dateStyle = style) } },
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    )
                }
            }
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().grouped(4, count)
                    .toggleable(settings.tilted, role = Role.Switch) { value -> onChange { it.copy(tilted = value) } }
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_tilted), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(checked = settings.tilted, onCheckedChange = null)
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionTitle(stringResource(R.string.settings_calendar), Modifier.padding(start = 24.dp, bottom = 8.dp), icon = Icons.Rounded.CalendarMonth)
        CalendarSettings(settings, onChange, Modifier.padding(horizontal = 16.dp))

        Spacer(Modifier.height(28.dp))
        SectionTitle(stringResource(R.string.settings_photos), Modifier.padding(start = 24.dp, bottom = 8.dp), icon = Icons.Rounded.PhotoLibrary)
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(
                index = 0,
                count = 1,
                title = stringResource(R.string.settings_photo_source),
            ) {
                PillRow(
                    PhotoSource.entries, settings.photoSource,
                    { stringResource(if (it == PhotoSource.SISTEMA) R.string.photo_source_system else R.string.photo_source_other) },
                    { value -> onChange { it.copy(photoSource = value) } },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                )
            }
        }

        // Lo que antes estaba en el menú ⋯ del inicio.
        Spacer(Modifier.height(28.dp))
        SectionTitle(stringResource(R.string.settings_data), Modifier.padding(start = 24.dp, bottom = 8.dp), icon = Icons.Rounded.Folder)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(GroupGap)) {
            val rows = listOfNotNull(
                // La explicación va sobre el inicio de verdad: se vuelve allí y empieza.
                Triple(stringResource(R.string.settings_intro), Icons.Rounded.Info, {
                    onChange { it.copy(introSeen = false) }
                    onBack()
                }),
                Triple(stringResource(R.string.menu_export), Icons.Rounded.Save, data.export),
                Triple(stringResource(R.string.menu_import), Icons.Rounded.SettingsBackupRestore, data.import),
                Triple(stringResource(R.string.menu_replay_wrap), Icons.Rounded.Replay, data.replayWrap),
                data.whatsapp?.let { Triple(stringResource(R.string.menu_whatsapp), Icons.Rounded.EmojiEmotions, it) },
                data.gift?.let { Triple(stringResource(R.string.menu_gift), Icons.Rounded.Redeem, it) },
            )
            val whatsappTitle = stringResource(R.string.menu_whatsapp)
            rows.forEachIndexed { index, (title, icon, action) ->
                ActionRow(
                    title, index, rows.size, icon, onClick = action,
                    modifier = if (title == whatsappTitle) Modifier.bringIntoViewRequester(whatsappRow).tourTarget("whatsapp") else Modifier,
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        Column(Modifier.padding(horizontal = 28.dp)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall, color = TextMuted, modifier = Modifier.padding(top = 8.dp))
            if (BuildConfig.CONTACT.isNotBlank()) Text(BuildConfig.CONTACT, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            Text(stringResource(R.string.about_font), style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
    }
    // Las pegatinas para WhatsApp son un detalle: se señalan una vez, aquí, cuando ya se pueden usar.
    if (data.whatsapp != null && !settings.whatsappTipSeen) {
        val steps = remember {
            listOf(
                TourStep("whatsapp", R.string.tour_whatsapp_title, R.string.tour_whatsapp_text) {
                    kotlinx.coroutines.delay(350)
                    whatsappRow.bringIntoView()
                },
            )
        }
        TourOverlay(steps, tourTargets, onDone = { onChange { it.copy(whatsappTipSeen = true) } })
    }
    }
    }
}
/**
 * El calendario del móvil: si al elegir un día se abre la app de calendario y en qué calendario
 * apunta Rise los planes cuando lo hace él. Para ver los calendarios hace falta permiso.
 */
@Composable
private fun CalendarSettings(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var canRead by remember { mutableStateOf(PhoneCalendar.canRead(context)) }
    var calendars by remember { mutableStateOf<List<PhoneCalendarInfo>>(emptyList()) }
    LaunchedEffect(canRead) { if (canRead) calendars = PhoneCalendar.calendars(context) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        canRead = PhoneCalendar.canRead(context)
    }
    val askPermission = { permission.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(GroupGap)) {
        Row(
            index = 0,
            count = 2,
            title = stringResource(R.string.settings_day_picker),
        ) {
            PillRow(
                DayPicker.entries, settings.dayPicker, { stringResource(it.label) },
                { value -> onChange { it.copy(dayPicker = value) } },
                contentPadding = PaddingValues(horizontal = 16.dp),
            )
        }
        Row(index = 1, count = 2, title = stringResource(R.string.settings_calendar_where)) {
            if (!canRead) {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text(stringResource(R.string.agenda_subtitle_no_permission), style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                    TextButton(onClick = askPermission, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.agenda_allow)) }
                }
            } else {
                val options: List<PhoneCalendarInfo?> = listOf(null) + calendars
                PillRow(
                    options = options,
                    selected = calendars.firstOrNull { it.id == settings.calendarId },
                    label = { it?.name ?: stringResource(R.string.settings_calendar_app) },
                    onSelect = { calendar ->
                        onChange { it.copy(calendarId = calendar?.id) }
                        if (calendar != null && !PhoneCalendar.canWrite(context)) askPermission()
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                )
            }
        }
    }
}

/** Una fila que hace algo al tocarla (con su icono a la derecha). */
@Composable
private fun ActionRow(title: String, index: Int, count: Int, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(
        modifier.fillMaxWidth().grouped(index, count).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(icon, contentDescription = null, tint = TextMuted)
    }
}

/** Copias, Wrap y regalo: lo que abre selectores de ficheros o cambia de pantalla. */
class SettingsData(
    val export: () -> Unit,
    val import: () -> Unit,
    val replayWrap: () -> Unit,
    /** null: no se ofrece (solo en la app de pruebas). */
    val gift: (() -> Unit)?,
    /** null: sin WhatsApp o con menos de 3 pegatinas desbloqueadas. */
    val whatsapp: (() -> Unit)? = null,
)

/** Un trozo de corcho con dos polaroids de muestra: se ve al momento lo que se cambia abajo. */
@Composable
private fun CorchoPreview(modifier: Modifier = Modifier) {
    val style = LocalPolaroidStyle.current
    val now = remember { System.currentTimeMillis() }
    val first = Plan(id = "muestra-1", title = stringResource(R.string.settings_sample_1), category = Category.AVENTURAS, status = PlanStatus.CONSEGUIDO, achievedAt = now)
    val second = Plan(id = "muestra-4", title = stringResource(R.string.settings_sample_2), category = Category.YO, status = PlanStatus.CONSEGUIDO, achievedAt = now)
    Box(
        modifier.fillMaxWidth().height(230.dp).clip(MaterialTheme.shapes.extraLarge)
            .corkBackground(style.background, IsDarkTheme, Black, TextFaint.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            PlanPolaroid(first, cover = null, modifier = Modifier.width(120.dp), tilt = -4f)
            PlanPolaroid(second, cover = null, modifier = Modifier.width(120.dp).padding(top = 18.dp), tilt = 3f)
        }
    }
}

/** Las letras, cada una escrita con su propia fuente. */
@Composable
private fun FontPicker(selected: AppFont, onSelect: (AppFont) -> Unit) {
    val families = remember { AppFont.entries.associateWith { it.family() } }
    androidx.compose.foundation.layout.Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppFont.entries.forEach { font ->
            val isSelected = font == selected
            Column(
                Modifier.clip(MaterialTheme.shapes.large)
                    .background(if (isSelected) TextPrimary else Surface2)
                    .clickable(role = Role.RadioButton) { onSelect(font) }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Aa",
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = families.getValue(font)),
                    color = if (isSelected) Black else TextPrimary,
                )
                Text(
                    stringResource(font.label),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = families.getValue(font)),
                    color = if (isSelected) Black else TextMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** El papel de las polaroids: círculos con su color. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaperPicker(selected: PaperColor, onSelect: (PaperColor) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PaperColor.entries.forEach { option ->
            val isSelected = option == selected
            Column(
                Modifier.size(width = 72.dp, height = 76.dp)
                    .clickable(role = Role.RadioButton, onClickLabel = stringResource(option.label)) { onSelect(option) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(44.dp)
                        .then(if (isSelected) Modifier.border(2.dp, TextPrimary, CircleShape).padding(5.dp) else Modifier.border(1.dp, TextFaint, CircleShape))
                        .background(option.paper, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = option.ink, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(option.label), style = MaterialTheme.typography.labelMedium, color = if (isSelected) TextPrimary else TextMuted, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Row(index: Int, count: Int, title: String?, text: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().grouped(index, count).padding(vertical = 18.dp)) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp))
        }
        if (text != null) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = if (title != null) 4.dp else 0.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

/** Círculos de color con su nombre; el del móvil solo si el móvil lo da (Android 12+). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPicker(selected: AccentChoice, onSelect: (AccentChoice) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dark = IsDarkTheme
    val options = AccentChoice.entries.filter { it != AccentChoice.MOVIL || supportsDynamicColor }
    val phoneAccent = remember(dark, context) {
        if (supportsDynamicColor) riseColors(context, dark, AccentChoice.MOVIL).first.accent else null
    }
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        options.forEach { option ->
            val color = if (option == AccentChoice.MOVIL) {
                phoneAccent ?: Color.Gray
            } else {
                AccentPalette.getValue(option).let { if (dark) it.dark else it.light }
            }
            val isSelected = option == selected || (selected == AccentChoice.MOVIL && !supportsDynamicColor && option == AccentChoice.NARANJA)
            Column(
                Modifier.size(width = 72.dp, height = 76.dp)
                    .clickable(role = Role.RadioButton, onClickLabel = stringResource(option.label)) { onSelect(option) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(44.dp)
                        .then(if (isSelected) Modifier.border(2.dp, TextPrimary, CircleShape).padding(5.dp) else Modifier)
                        .background(color, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = if (dark) Color.Black else Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(option.label),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) TextPrimary else TextMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

private val DayPicker.label: Int
    get() = when (this) {
        DayPicker.AGENDA -> R.string.day_picker_agenda
        DayPicker.SELECTOR -> R.string.day_picker_selector
    }

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.OSCURO -> R.string.theme_oscuro
        ThemeMode.CLARO -> R.string.theme_claro
        ThemeMode.SISTEMA -> R.string.theme_sistema
    }

private val AccentChoice.label: Int
    get() = when (this) {
        AccentChoice.MOVIL -> R.string.accent_movil
        AccentChoice.NARANJA -> R.string.accent_naranja
        AccentChoice.CORAL -> R.string.accent_coral
        AccentChoice.AMARILLO -> R.string.accent_amarillo
        AccentChoice.VERDE -> R.string.accent_verde
        AccentChoice.AZUL -> R.string.accent_azul
        AccentChoice.LILA -> R.string.accent_lila
        AccentChoice.ROSA -> R.string.accent_rosa
    }


private val CorchoBackground.label: Int
    get() = when (this) {
        CorchoBackground.TEMA -> R.string.background_tema
        CorchoBackground.CORCHO -> R.string.background_corcho
        CorchoBackground.PUNTOS -> R.string.background_puntos
        CorchoBackground.LISO -> R.string.background_liso
    }

private val PaperColor.label: Int
    get() = when (this) {
        PaperColor.TEMA -> R.string.paper_tema
        PaperColor.CREMA -> R.string.paper_crema
        PaperColor.BLANCO -> R.string.paper_blanco
        PaperColor.KRAFT -> R.string.paper_kraft
        PaperColor.NEGRO -> R.string.paper_negro
    }

private val PinStyle.label: Int
    get() = when (this) {
        PinStyle.CHINCHETA -> R.string.pin_chincheta
        PinStyle.CINTA -> R.string.pin_cinta
        PinStyle.CLIP -> R.string.pin_clip
        PinStyle.NINGUNA -> R.string.pin_ninguna
    }

private val CaptionStyle.label: Int
    get() = when (this) {
        CaptionStyle.TITULO -> R.string.caption_titulo
        CaptionStyle.TITULO_FECHA -> R.string.caption_titulo_fecha
        CaptionStyle.FECHA -> R.string.caption_fecha
        CaptionStyle.NADA -> R.string.pin_ninguna
    }

private val AppFont.label: Int
    get() = when (this) {
        AppFont.ROBOTO_FLEX -> R.string.font_roboto_flex
        AppFont.SISTEMA -> R.string.font_sistema
    }

