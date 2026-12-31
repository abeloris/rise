package es.rise.core.ui

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import es.rise.R

/**
 * Los textos del Wrap y de la explicación que se pueden cambiar en `regalo.html` (`textos` de
 * `historia.json`, por la clave de `strings.xml`). Los huecos van con nombre, `{personaje}`, para
 * que se puedan escribir a mano; la lista y los nombres son los mismos que en `regalo.html`.
 */
object GiftTexts {
    private val strings: Map<String, Pair<Int, List<String>>> = mapOf(
        "wrap_tap_hint" to (R.string.wrap_tap_hint to emptyList()),
        "wrap_collection_title" to (R.string.wrap_collection_title to emptyList()),
        "wrap_collection_text" to (R.string.wrap_collection_text to emptyList()),
        "wrap_proposals_title" to (R.string.wrap_proposals_title to emptyList()),
        "wrap_to_someday" to (R.string.wrap_to_someday to emptyList()),
        "wrap_reject" to (R.string.wrap_reject to emptyList()),
        "wrap_result_someday" to (R.string.wrap_result_someday to emptyList()),
        "wrap_result_removed" to (R.string.wrap_result_removed to emptyList()),
        "wrap_done_title" to (R.string.wrap_done_title to emptyList()),
        "wrap_done_text" to (R.string.wrap_done_text to emptyList()),
        "badge_new" to (R.string.badge_new to emptyList()),
        "badge_level_up" to (R.string.badge_level_up to emptyList()),
        "badge_why" to (R.string.badge_why to listOf("hecho", "personaje", "nivel")),
        "badge_next" to (R.string.badge_next to listOf("planes", "nivel")),
        "badge_max" to (R.string.badge_max to emptyList()),
        "sticker_to_board" to (R.string.sticker_to_board to emptyList()),
        "tour_welcome_title" to (R.string.tour_welcome_title to emptyList()),
        "tour_welcome_text" to (R.string.tour_welcome_text to emptyList()),
        "tour_ideas_title" to (R.string.tour_ideas_title to emptyList()),
        "tour_ideas_text" to (R.string.tour_ideas_text to emptyList()),
        "tour_idea_photos_title" to (R.string.tour_idea_photos_title to emptyList()),
        "tour_idea_photos_text" to (R.string.tour_idea_photos_text to emptyList()),
        "tour_start_title" to (R.string.tour_start_title to emptyList()),
        "tour_start_text" to (R.string.tour_start_text to emptyList()),
        "tour_now_title" to (R.string.tour_now_title to emptyList()),
        "tour_now_text" to (R.string.tour_now_text to emptyList()),
        "tour_new_title" to (R.string.tour_new_title to emptyList()),
        "tour_new_text" to (R.string.tour_new_text to emptyList()),
        "tour_memories_title" to (R.string.tour_memories_title to emptyList()),
        "tour_memories_text" to (R.string.tour_memories_text to emptyList()),
        "tour_memory_photos_title" to (R.string.tour_memory_photos_title to emptyList()),
        "tour_memory_photos_text" to (R.string.tour_memory_photos_text to emptyList()),
        "tour_cork_title" to (R.string.tour_cork_title to emptyList()),
        "tour_cork_text" to (R.string.tour_cork_text to emptyList()),
        "tour_dumps_title" to (R.string.tour_dumps_title to emptyList()),
        "tour_dumps_text" to (R.string.tour_dumps_text to emptyList()),
        "tour_badges_title" to (R.string.tour_badges_title to emptyList()),
        "tour_badges_text" to (R.string.tour_badges_text to emptyList()),
        "tour_whatsapp_title" to (R.string.tour_whatsapp_title to emptyList()),
        "tour_whatsapp_text" to (R.string.tour_whatsapp_text to emptyList()),
        "tour_done" to (R.string.tour_done to emptyList()),
    )

    /** Los plurales: `<clave>_one` (con 1) y `<clave>_other`; el hueco es `{n}`. */
    private val plurals: Map<String, Int> = mapOf(
        "badge_done_aventuras" to R.plurals.badge_done_aventuras,
        "badge_done_yo" to R.plurals.badge_done_yo,
        "badge_done_proyectos" to R.plurals.badge_done_proyectos,
    )

    private val stringNames = strings.entries.associate { (name, v) -> v.first to name }
    private val pluralNames = plurals.entries.associate { (name, id) -> id to name }

    fun names(id: Int): List<String> = strings[stringNames[id]]?.second.orEmpty()

    fun override(texts: Map<String, String>, @StringRes id: Int): String? =
        stringNames[id]?.let { texts[it] }?.trim()?.takeIf { it.isNotEmpty() }

    fun overridePlural(texts: Map<String, String>, @PluralsRes id: Int, count: Int): String? {
        val name = pluralNames[id] ?: return null
        return texts[name + if (count == 1) "_one" else "_other"]?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Pone los valores en los huecos con nombre (`{nivel}`); lo que no es un hueco se queda igual. */
    fun fill(template: String, names: List<String>, args: List<Any>): String =
        names.foldIndexed(template) { i, text, name -> args.getOrNull(i)?.let { text.replace("{$name}", it.toString()) } ?: text }
}

/** Los textos que ha cambiado quien hizo el regalo (vacío si no hay regalo o no cambió nada). */
val LocalGiftTexts = staticCompositionLocalOf<Map<String, String>> { emptyMap() }

/** Como `stringResource`, pero con el texto del regalo si lo hay. */
@Composable
fun giftString(@StringRes id: Int, vararg args: Any): String {
    val custom = GiftTexts.override(LocalGiftTexts.current, id)
    return if (custom != null) GiftTexts.fill(custom, GiftTexts.names(id), args.toList()) else stringResource(id, *args)
}

@Composable
fun giftPlural(@PluralsRes id: Int, count: Int): String {
    val custom = GiftTexts.overridePlural(LocalGiftTexts.current, id, count)
    return custom?.replace("{n}", count.toString()) ?: pluralStringResource(id, count, count)
}
