package es.rise.core.ui

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import es.rise.R
import es.rise.core.designsystem.theme.LocalSettings
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.model.PhotoSource
import java.io.File
import java.util.UUID

/** Abre donde se eligen las fotos (lo que diga Ajustes), con la cámara como otra opción. */
class PhotoPicker(val launch: () -> Unit)

/**
 * Elegir fotos: con el selector de Android o desde otra app de fotos (Google Photos, galerías…),
 * que se abre en su modo de elegir, con las fotos ordenadas por el día en que se hicieron. Solo
 * salen las apps que tienen ese modo (si una no sale, es que no lo tiene). En los dos casos se
 * puede hacer una foto con la cámara: con «Otra app», la cámara sale en la misma lista de apps;
 * con el de Android, se pregunta antes. [max]: cuántas como mucho; [video]: también vídeos.
 */
@Composable
fun rememberPhotoPicker(max: Int, video: Boolean = false, onPicked: (List<Uri>) -> Unit): PhotoPicker {
    val picked by rememberUpdatedState(onPicked)
    val context = LocalContext.current
    val source = LocalSettings.current.photoSource
    // La foto de la cámara, mientras se hace (sobrevive a que Android cierre Rise entretanto).
    var shot by rememberSaveable { mutableStateOf<Uri?>(null) }
    var asking by remember { mutableStateOf(false) }

    fun takeShot(): Uri? {
        val uri = shot ?: return null
        shot = null
        val file = File(cameraDir(context), uri.lastPathSegment.orEmpty())
        return uri.takeIf { file.isFile && file.length() > 0 }
    }

    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) picked(listOf(uri)) }
    val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(max.coerceAtLeast(2))) { uris ->
        if (uris.isNotEmpty()) picked(uris.take(max))
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = takeShot()
        if (ok && uri != null) picked(listOf(uri))
    }
    val other = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            takeShot()
            return@rememberLauncherForActivityResult
        }
        val data = result.data
        val clip = data?.clipData
        val uris = if (clip != null) List(clip.itemCount) { clip.getItemAt(it).uri } else listOfNotNull(data?.data)
        // Sin nada en la respuesta: era la cámara, que guarda la foto donde se le dijo.
        val chosen = uris.filterNot { it == shot }.ifEmpty { listOfNotNull(takeShot()) }
        shot = null
        if (chosen.isNotEmpty()) picked(chosen.take(max))
    }
    val title = stringResource(R.string.settings_photo_source)

    fun newShot(): Uri {
        val dir = cameraDir(context).apply { mkdirs() }
        // Las de hace días ya se copiaron a la app (o no se usaron): fuera.
        val old = System.currentTimeMillis() - 2 * 24 * 3600_000L
        dir.listFiles()?.filter { it.lastModified() < old }?.forEach { it.delete() }
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(context, context.packageName + ".files", file).also { shot = it }
    }

    fun system() {
        val request = PickVisualMediaRequest(
            if (video) ActivityResultContracts.PickVisualMedia.ImageAndVideo else ActivityResultContracts.PickVisualMedia.ImageOnly,
        )
        if (max > 1) many.launch(request) else one.launch(request)
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            containerColor = Surface2,
            text = {
                Column(Modifier.fillMaxWidth()) {
                    TextButton(onClick = { asking = false; runCatching { camera.launch(newShot()) } }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.PhotoCamera, null, tint = TextPrimary)
                        Text(stringResource(R.string.photo_take), color = TextPrimary, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    }
                    TextButton(onClick = { asking = false; system() }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.PhotoLibrary, null, tint = TextPrimary)
                        Text(stringResource(R.string.photo_choose), color = TextPrimary, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    }
                }
            },
            confirmButton = {},
        )
    }

    return PhotoPicker {
        when (source) {
            PhotoSource.SISTEMA -> asking = true
            PhotoSource.OTRA_APP -> {
                // ACTION_PICK abre la app de fotos en su modo de elegir (Google Photos, galerías…);
                // GET_CONTENT abriría el explorador de archivos, con carpetas. Siempre se piden
                // varias y se toman [max]: algunas apps, al pedir una sola, devuelven una dirección
                // que luego no se deja leer.
                val intent = Intent(Intent.ACTION_PICK)
                    .setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, if (video) "*/*" else "image/*")
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                if (video) intent.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                val chooser = Intent.createChooser(intent, title)
                runCatching {
                    val out = newShot()
                    val capture = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                        .putExtra(MediaStore.EXTRA_OUTPUT, out)
                        .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    capture.clipData = ClipData.newRawUri("", out)
                    chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(capture))
                }
                runCatching { other.launch(chooser) }
            }
        }
    }
}

private fun cameraDir(context: Context) = File(context.cacheDir, "camara")
