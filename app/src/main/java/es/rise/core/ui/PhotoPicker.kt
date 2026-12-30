package es.rise.core.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import es.rise.R
import es.rise.core.designsystem.theme.LocalSettings
import es.rise.core.model.PhotoSource

/** Abre donde se eligen las fotos (lo que diga Ajustes). */
class PhotoPicker(val launch: () -> Unit)

/**
 * Elegir fotos: con el selector de Android o desde otra app de fotos (Google Photos, galerías…),
 * que se abre en su modo de elegir, con las fotos ordenadas por el día en que se hicieron. Solo
 * salen las apps que tienen ese modo (si una no sale, es que no lo tiene). [max]: cuántas como mucho; [video]: también vídeos.
 */
@Composable
fun rememberPhotoPicker(max: Int, video: Boolean = false, onPicked: (List<Uri>) -> Unit): PhotoPicker {
    val picked by rememberUpdatedState(onPicked)
    val source = LocalSettings.current.photoSource
    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) picked(listOf(uri)) }
    val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(max.coerceAtLeast(2))) { uris ->
        if (uris.isNotEmpty()) picked(uris.take(max))
    }
    val other = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val data = result.data ?: return@rememberLauncherForActivityResult
        val clip = data.clipData
        val uris = if (clip != null) List(clip.itemCount) { clip.getItemAt(it).uri } else listOfNotNull(data.data)
        if (uris.isNotEmpty()) picked(uris.take(max))
    }
    val title = stringResource(R.string.settings_photo_source)
    return PhotoPicker {
        when (source) {
            PhotoSource.SISTEMA -> {
                val request = PickVisualMediaRequest(
                    if (video) ActivityResultContracts.PickVisualMedia.ImageAndVideo else ActivityResultContracts.PickVisualMedia.ImageOnly,
                )
                if (max > 1) many.launch(request) else one.launch(request)
            }
            PhotoSource.OTRA_APP -> {
                // ACTION_PICK abre la app de fotos en su modo de elegir (Google Photos, galerías…);
                // GET_CONTENT abriría el explorador de archivos, con carpetas.
                val intent = Intent(Intent.ACTION_PICK)
                    .setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, if (video) "*/*" else "image/*")
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, max > 1)
                if (video) intent.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                runCatching { other.launch(Intent.createChooser(intent, title)) }
            }
        }
    }
}
