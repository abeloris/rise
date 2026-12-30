package es.rise.core.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import androidx.core.content.FileProvider
import es.rise.R
import es.rise.core.data.PhoneCalendar
import es.rise.core.model.Dates
import es.rise.core.model.Plan
import java.io.File

/** Abre la app de calendario con el plan ya escrito (y el día, si hay uno claro). */
fun addToCalendar(context: Context, plan: Plan) {
    try {
        context.startActivity(PhoneCalendar.insertIntent(context, plan, Dates.calendarDay(plan.whenKind, plan.whenEpochDay)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_calendar_app, Toast.LENGTH_SHORT).show()
    }
}

/**
 * Abrir la app de calendario para mirar, sin crear nada. Se abre la app (no se puede pedir un
 * día: con eso Android ofrecía también el "almacenamiento de calendario", que no es una app).
 */
fun openCalendarApp(context: Context) {
    try {
        context.startActivity(PhoneCalendar.appIntent())
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_calendar_app, Toast.LENGTH_SHORT).show()
    }
}

fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_browser, Toast.LENGTH_SHORT).show()
    }
}

/**
 * Comparte una o varias imágenes, sin texto: el mensaje lo escribe cada uno en la app que elija
 * (WhatsApp, Telegram, Signal…). Sale el selector de Android para elegir la app y el chat.
 */
fun shareImages(context: Context, files: List<File>) {
    if (files.isEmpty()) return
    val uris = files.map { FileProvider.getUriForFile(context, "${context.packageName}.files", it) }
    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).setType(mimeOf(files.first())).putExtra(Intent.EXTRA_STREAM, uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // Con ClipData, el permiso de lectura llega a la app elegida y a la vista previa del selector.
    send.clipData = ClipData.newRawUri(null, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    context.startActivity(Intent.createChooser(send, null))
}

private fun mimeOf(file: File) = when (file.extension.lowercase()) {
    "png" -> "image/png"
    "webp" -> "image/webp"
    "gif" -> "image/gif"
    "heic", "heif" -> "image/heif"
    else -> "image/jpeg"
}

/** Vibración ligera de "hecho". */
fun View.confirmHaptic() {
    performHapticFeedback(
        if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS,
    )
}
