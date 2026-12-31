package es.rise.core.model

enum class ThemeMode { OSCURO, CLARO, SISTEMA }

/** El color de acento: el del móvil (Material You, Android 12+) o uno de la paleta de Rise. */
enum class AccentChoice { MOVIL, NARANJA, CORAL, AMARILLO, VERDE, AZUL, LILA, ROSA }


/** El fondo del corcho. TEMA: un grano suave con los colores del tema. */
enum class CorchoBackground { PUNTOS, LISO, TEMA, CORCHO }

/** El papel de las polaroids. TEMA: el color de las tarjetas del tema (plano, como Material You). */
enum class PaperColor { TEMA, CREMA, BLANCO, KRAFT, NEGRO }

/**
 * La letra de la app: Roboto Flex (la de Material 3 Expressive) o la del móvil. (Hubo Inter,
 * Nunito y Google Sans: se quitaron el 2026-12-30; quien las tuviera vuelve a Roboto Flex.)
 */
enum class AppFont { ROBOTO_FLEX, SISTEMA }

/** Con qué se sujetan las polaroids al corcho. La chincheta toma el color de acento del tema. */
enum class PinStyle { CHINCHETA, CINTA, CLIP, NINGUNA }

/** Lo que se escribe en el margen de abajo de la polaroid. */
enum class CaptionStyle { TITULO, TITULO_FECHA, FECHA, NADA }

/**
 * Cómo se elige un día para un plan:
 * - AGENDA: en Rise, con el mes y lo que ya tienes apuntado (lo lee del calendario).
 * - SELECTOR: el selector de fechas de siempre, sin mirar el calendario.
 * (Hubo un CALENDARIO, elegirlo tocando el día en la app de calendario: no iba bien y se quitó;
 * quien lo tuviera vuelve a AGENDA.)
 */
enum class DayPicker { AGENDA, SELECTOR }

/** Cómo se escriben las fechas en las polaroids y en lo que se comparte: normal o como las cámaras de carrete. */
enum class DateStyle { CORTA, CAMARA }

/** El selector de fotos de Android, u otra app de fotos (que las ordena por fecha). */
enum class PhotoSource { SISTEMA, OTRA_APP }

data class Settings(
    val theme: ThemeMode = ThemeMode.OSCURO,
    val accent: AccentChoice = AccentChoice.MOVIL,
    val background: CorchoBackground = CorchoBackground.PUNTOS,
    val paper: PaperColor = PaperColor.TEMA,
    val pin: PinStyle = PinStyle.CHINCHETA,
    val caption: CaptionStyle = CaptionStyle.TITULO_FECHA,
    val tilted: Boolean = false,
    val dateStyle: DateStyle = DateStyle.CORTA,
    val font: AppFont = AppFont.ROBOTO_FLEX,
    val dayPicker: DayPicker = DayPicker.AGENDA,
    /** Dónde se eligen las fotos: el selector de Android u otra app (Ente, Google Photos…). */
    val photoSource: PhotoSource = PhotoSource.OTRA_APP,
    /** Los recuerdos en el tablero libre; si no, en la línea de tiempo (lo de siempre). */
    val corchoBoard: Boolean = false,
    /** Si ya se ha visto la explicación del principio («Cómo va Rise»). */
    val introSeen: Boolean = false,
    /** Si ya se ha señalado en Ajustes lo de las pegatinas para WhatsApp. */
    val whatsappTipSeen: Boolean = false,
    /** Dónde apunta Rise los planes cuando los apunta él mismo; null: lo decide la app de calendario. */
    val calendarId: Long? = null,
)
