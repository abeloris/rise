package es.rise.feature.plan

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.rise.R
import es.rise.core.data.PlansRepository
import es.rise.core.data.UserMessages
import es.rise.core.data.ExportStyle
import es.rise.core.data.PlanExports
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import java.io.File
import es.rise.core.model.Plan
import es.rise.core.model.withPinFrom
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.PlanResource
import es.rise.core.model.Progress
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PlanDetailUiState {
    data object Loading : PlanDetailUiState

    /** Se ha borrado (o nunca existió): la pantalla se cierra. */
    data object NotFound : PlanDetailUiState

    data class Success(val item: PlanWithProgress, val enMarcha: List<Plan>) : PlanDetailUiState
}

/** Las imágenes listas para compartir (sin texto: el mensaje se escribe en la otra app). */
data class ShareRequest(val files: List<File>)

class PlanDetailViewModel(
    private val planId: String,
    private val plans: PlansRepository,
    private val messages: UserMessages,
    private val exports: PlanExports? = null,
) : ViewModel() {
    private val shareChannel = Channel<ShareRequest>(Channel.BUFFERED)

    /** Lo que la pantalla tiene que abrir en el selector de compartir de Android. */
    val shares: Flow<ShareRequest> = shareChannel.receiveAsFlow()

    val uiState: StateFlow<PlanDetailUiState> = plans.plans
        .map { all ->
            val item = all.firstOrNull { it.plan.id == planId } ?: return@map PlanDetailUiState.NotFound
            PlanDetailUiState.Success(item, all.map { it.plan }.filter { it.status == PlanStatus.EN_MARCHA })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanDetailUiState.Loading)

    fun start(plan: Plan) = viewModelScope.launch {
        if (!plans.start(plan)) messages.show(R.string.message_full)
    }

    fun park(plan: Plan) = viewModelScope.launch {
        plans.park(plan)
        messages.show(R.string.message_parked)
    }

    fun achieve(plan: Plan) = viewModelScope.launch { plans.achieve(plan) }

    fun unachieve(plan: Plan) = viewModelScope.launch { plans.unachieve(plan) }

    fun addMemories(uris: List<Uri>) = viewModelScope.launch {
        if (!plans.addMemories(planId, uris)) messages.show(R.string.message_file_failed)
    }

    fun setCover(name: String?) = viewModelScope.launch { plans.setCover(planId, name) }

    fun saveNote(note: String) = viewModelScope.launch {
        plans.plans.first().firstOrNull { it.plan.id == planId }?.let { plans.save(it.plan.copy(memoryNote = note)) }
    }


    fun delete(plan: Plan) = viewModelScope.launch {
        plans.delete(plan)
        messages.show(R.string.message_deleted)
    }

    fun addProgress(epochDay: Long, note: String, uri: Uri?) = viewModelScope.launch {
        if (!plans.addProgress(planId, epochDay, note, uri)) messages.show(R.string.message_file_failed)
    }

    fun deleteProgress(progress: Progress) = viewModelScope.launch { plans.deleteProgress(progress) }

    fun addPhotos(uris: List<Uri>) = viewModelScope.launch {
        var failed = false
        uris.forEach { if (!plans.addPhotoResource(planId, it)) failed = true }
        if (failed) messages.show(R.string.message_file_failed)
    }

    fun addLink(url: String, label: String) = viewModelScope.launch { plans.addLink(planId, url, label) }

    fun deleteResource(resource: PlanResource) = viewModelScope.launch { plans.deleteResource(resource) }

    /** Cómo va el plan en el corcho: la pieza y lo suyo (fotos, icono, enlace, cifra, nota, tapar). */
    fun savePin(draft: Plan) = viewModelScope.launch {
        current()?.let { plans.save(it.plan.withPinFrom(draft)) }
    }

    /** Invitar o compartir un recuerdo: las [photos] elegidas, con [date] impresa si no es null. */
    fun share(photos: List<String>, date: String?, polaroid: Boolean, style: ExportStyle) = viewModelScope.launch {
        val item = current() ?: return@launch
        val exports = exports ?: return@launch
        runCatching { exports.forSharing(item, photos, date, polaroid, style) }
            .onSuccess { if (it.isNotEmpty()) shareChannel.send(ShareRequest(it)) else messages.show(R.string.message_file_failed) }
            .onFailure { messages.show(R.string.message_file_failed) }
    }

    fun saveToGallery(polaroids: Boolean, style: ExportStyle) = viewModelScope.launch {
        val item = current() ?: return@launch
        val exports = exports ?: return@launch
        val saved = runCatching { exports.saveToGallery(item, polaroids, style) }.getOrDefault(0)
        messages.show(if (saved > 0) R.string.message_gallery_saved else R.string.message_file_failed)
    }

    private suspend fun current(): PlanWithProgress? = plans.plans.first().firstOrNull { it.plan.id == planId }
}
