package es.rise.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import es.rise.core.model.AccentChoice
import es.rise.core.model.BoardSticker
import es.rise.core.model.Category
import es.rise.core.model.CaptionStyle
import es.rise.core.model.CorchoBackground
import es.rise.core.model.DateStyle
import es.rise.core.model.DayPicker
import es.rise.core.model.PhotoSource
import es.rise.core.model.PaperColor
import es.rise.core.model.PinStyle
import es.rise.core.model.AppFont
import es.rise.core.model.Settings
import es.rise.core.model.ThemeMode
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

interface UserDataRepository {
    val wrapSeen: Flow<Boolean>

    suspend fun setWrapSeen()

    /** Para volver a enseñar el Wrap (al llegar el regalo). */
    suspend fun resetWrapSeen()

    suspend fun wrapDecided(): Set<String>

    suspend fun addWrapDecided(id: String)

    /** Al recuperar una copia: el Wrap ya está visto y se toman sus propuestas contestadas. */
    suspend fun restoreWrap(decided: Set<String>)

    /** Hasta qué nivel se ha enseñado cada personaje: el desbloqueo se ve una sola vez. */
    suspend fun stickersSeen(): Map<Category, Int>

    suspend fun setStickersSeen(levels: Map<Category, Int>)

    /** Los personajes colgados en el corcho. */
    val boardStickers: Flow<List<BoardSticker>>

    suspend fun setStickerOnBoard(category: Category, onBoard: Boolean)

    /** Donde se han dejado (con "Mover"); [raised] pasa encima. */
    suspend fun placeStickers(positions: Map<Category, Pair<Float, Float>>, raised: Category?, z: Long)

    /** "Colocarlas solas": vuelven a su sitio de siempre. */
    suspend fun clearStickerPositions()

    /** Los ajustes (apariencia y corcho). */
    val settings: Flow<Settings>

    suspend fun setTheme(theme: ThemeMode)

    suspend fun setAccent(accent: AccentChoice)


    /** Cambia cualquiera de los ajustes de una vez (los de las polaroids, el fondo, la fecha…). */
    suspend fun updateSettings(change: (Settings) -> Settings)
}

// Las primeras versiones de pruebas lo guardaban en SharedPreferences "rise": se pasa una vez.
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_data",
    produceMigrations = { context -> listOf(SharedPreferencesMigration(context, "rise")) },
)

class DataStoreUserDataRepository(context: Context) : UserDataRepository {
    private val store = context.applicationContext.dataStore

    override val wrapSeen: Flow<Boolean> = store.data.map { it[WRAP_SEEN] ?: false }

    override suspend fun setWrapSeen() {
        store.edit { it[WRAP_SEEN] = true }
    }

    override suspend fun resetWrapSeen() {
        store.edit { it[WRAP_SEEN] = false }
    }

    override suspend fun wrapDecided(): Set<String> = store.data.first()[WRAP_DECIDED].orEmpty()

    override suspend fun addWrapDecided(id: String) {
        store.edit { it[WRAP_DECIDED] = it[WRAP_DECIDED].orEmpty() + id }
    }

    override suspend fun restoreWrap(decided: Set<String>) {
        store.edit {
            it[WRAP_SEEN] = true
            it[WRAP_DECIDED] = decided
        }
    }

    override suspend fun stickersSeen(): Map<Category, Int> =
        store.data.first()[STICKERS_SEEN].orEmpty().mapNotNull { entry ->
            val category = Category.entries.firstOrNull { it.name == entry.substringBefore('|') } ?: return@mapNotNull null
            category to (entry.substringAfter('|').toIntOrNull() ?: 0)
        }.toMap()

    override suspend fun setStickersSeen(levels: Map<Category, Int>) {
        store.edit { prefs -> prefs[STICKERS_SEEN] = levels.map { (category, level) -> "${category.name}|$level" }.toSet() }
    }

    override val boardStickers: Flow<List<BoardSticker>> = store.data
        .map { prefs -> prefs[BOARD_STICKERS].orEmpty().mapNotNull(BoardSticker::decode).sortedBy { it.category.ordinal } }
        .distinctUntilChanged()

    private suspend fun editStickers(change: (List<BoardSticker>) -> List<BoardSticker>) {
        store.edit { prefs ->
            val now = prefs[BOARD_STICKERS].orEmpty().mapNotNull(BoardSticker::decode)
            prefs[BOARD_STICKERS] = change(now).distinctBy { it.category }.map { it.encode() }.toSet()
        }
    }

    override suspend fun setStickerOnBoard(category: Category, onBoard: Boolean) = editStickers { now ->
        if (onBoard) now.filter { it.category != category } + BoardSticker(category, z = System.currentTimeMillis()) else now.filter { it.category != category }
    }

    override suspend fun placeStickers(positions: Map<Category, Pair<Float, Float>>, raised: Category?, z: Long) = editStickers { now ->
        now.map { s ->
            val p = positions[s.category] ?: return@map s
            s.copy(x = p.first, y = p.second, z = if (s.category == raised) z else s.z)
        }
    }

    override suspend fun clearStickerPositions() = editStickers { now -> now.map { it.copy(x = null, y = null) } }

    override val settings: Flow<Settings> = store.data.map { it.toSettings() }.distinctUntilChanged()

    override suspend fun setTheme(theme: ThemeMode) {
        store.edit { it[THEME] = theme.name }
    }

    override suspend fun setAccent(accent: AccentChoice) {
        store.edit { it[ACCENT] = accent.name }
    }


    override suspend fun updateSettings(change: (Settings) -> Settings) {
        store.edit { prefs ->
            val new = change(prefs.toSettings())
            prefs[THEME] = new.theme.name
            prefs[ACCENT] = new.accent.name
            prefs[BACKGROUND] = new.background.name
            prefs[PAPER] = new.paper.name
            prefs[PIN] = new.pin.name
            prefs[CAPTION] = new.caption.name
            prefs[TILTED] = new.tilted
            prefs[DATE_STYLE] = new.dateStyle.name
            prefs[FONT] = new.font.name
            prefs[DAY_PICKER] = new.dayPicker.name
            prefs[PHOTO_SOURCE] = new.photoSource.name
            prefs[CORCHO_BOARD] = new.corchoBoard
            prefs[INTRO_SEEN] = new.introSeen
            prefs[WHATSAPP_TIP_SEEN] = new.whatsappTipSeen
            if (new.calendarId != null) prefs[CALENDAR_ID] = new.calendarId else prefs.remove(CALENDAR_ID)
        }
    }

    private fun Preferences.toSettings() = Settings(
        theme = this[THEME].toEnum(ThemeMode.OSCURO),
        accent = this[ACCENT].toEnum(AccentChoice.MOVIL),
        background = this[BACKGROUND].toEnum(CorchoBackground.PUNTOS),
        paper = this[PAPER].toEnum(PaperColor.TEMA),
        pin = this[PIN].toEnum(PinStyle.CHINCHETA),
        caption = this[CAPTION].toEnum(CaptionStyle.TITULO_FECHA),
        tilted = this[TILTED] ?: false,
        dateStyle = this[DATE_STYLE].toEnum(DateStyle.CORTA),
        font = this[FONT].toEnum(AppFont.ROBOTO_FLEX),
        // Antes era un sí o no ("abrir el calendario"): el no pasa a ser el selector de siempre.
        dayPicker = this[DAY_PICKER].toEnum(if (this[CALENDAR_PICK] == false) DayPicker.SELECTOR else DayPicker.AGENDA),
        calendarId = this[CALENDAR_ID],
        photoSource = this[PHOTO_SOURCE].toEnum(PhotoSource.OTRA_APP),
        corchoBoard = this[CORCHO_BOARD] ?: false,
        introSeen = this[INTRO_SEEN] ?: false,
        whatsappTipSeen = this[WHATSAPP_TIP_SEEN] ?: false,
    )

    private companion object {
        val WRAP_SEEN = booleanPreferencesKey("wrap_seen")
        val WRAP_DECIDED = stringSetPreferencesKey("wrap_decided")
        val STICKERS_SEEN = stringSetPreferencesKey("stickers_seen")
        val BOARD_STICKERS = stringSetPreferencesKey("board_stickers")
        val THEME = stringPreferencesKey("theme")
        val ACCENT = stringPreferencesKey("accent")
        // "_v2": con el diseño plano (2026-12-29) todos empiezan con los valores nuevos.
        val BACKGROUND = stringPreferencesKey("corcho_background_v2")
        val PAPER = stringPreferencesKey("polaroid_paper_v2")
        val PIN = stringPreferencesKey("polaroid_pin_v2")
        // "_v2" (2026-12-31): la fecha se ve por defecto.
        val CAPTION = stringPreferencesKey("polaroid_caption_v2")
        val TILTED = booleanPreferencesKey("polaroid_tilted_v2")
        val FONT = stringPreferencesKey("font")
        val DATE_STYLE = stringPreferencesKey("date_style")
        val CALENDAR_PICK = booleanPreferencesKey("calendar_pick")
        val DAY_PICKER = stringPreferencesKey("day_picker")
        val CALENDAR_ID = longPreferencesKey("calendar_id")
        // "_v2" (2026-12-30): «Otra app» pasa a ser lo de siempre, también para quien ya tenía la app.
        val PHOTO_SOURCE = stringPreferencesKey("photo_source_v2")
        val CORCHO_BOARD = booleanPreferencesKey("corcho_board")
        val INTRO_SEEN = booleanPreferencesKey("intro_seen")
        val WHATSAPP_TIP_SEEN = booleanPreferencesKey("whatsapp_tip_seen")
    }
}

/** Un valor guardado que ya no existe (o nada) vuelve al de siempre. */
private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default

