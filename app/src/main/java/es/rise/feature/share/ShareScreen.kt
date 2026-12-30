package es.rise.feature.share

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import es.rise.R
import es.rise.core.data.PlansRepository
import es.rise.core.data.UserMessages
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.component.ScreenHeader
import es.rise.core.designsystem.component.SectionTitle
import es.rise.core.designsystem.component.TonalButton
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.Dates
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.memoryDay
import es.rise.navigation.riseViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ShareViewModel(private val plans: PlansRepository, private val messages: UserMessages) : ViewModel() {
    /** Los recuerdos, del más nuevo al más viejo. */
    val memories: StateFlow<List<PlanWithProgress>> = plans.plans
        .map { all -> all.filter { it.plan.status == PlanStatus.CONSEGUIDO }.sortedByDescending { it.plan.achievedAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addTo(planId: String, uris: List<Uri>, onDone: () -> Unit) = viewModelScope.launch {
        if (plans.addMemories(planId, uris)) onDone() else messages.show(R.string.message_file_failed)
    }
}

/**
 * Fotos que llegan de otra app: un recuerdo nuevo (lo normal), un plan nuevo (una foto de un
 * sitio al que ir) o añadirlas a un recuerdo que ya está.
 */
@Composable
fun ShareRoute(
    uris: List<String>,
    onNew: (done: Boolean) -> Unit,
    onAdded: (planId: String) -> Unit,
    onBack: () -> Unit,
    viewModel: ShareViewModel = riseViewModel { ShareViewModel(it.plans, it.messages) },
) {
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val parsed = uris.map(Uri::parse)
    Column(Modifier.fillMaxSize().background(Black)) {
        ScreenHeader(
            title = stringResource(R.string.share_in_title),
            navigation = { RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack) },
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(parsed) { uri ->
                AsyncImage(uri, null, contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).background(Surface2))
            }
        }
        Spacer(Modifier.height(20.dp))
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton(stringResource(R.string.share_in_memory), { onNew(true) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.PushPin)
            TonalButton(stringResource(R.string.share_in_plan), { onNew(false) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
        }
        if (memories.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            SectionTitle(stringResource(R.string.share_in_existing), Modifier.padding(start = 24.dp, bottom = 8.dp))
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(memories.size, key = { memories[it].plan.id }) { i ->
                    val item = memories[i]
                    Row(
                        Modifier.fillMaxWidth().grouped(i, memories.size)
                            .clickable { viewModel.addTo(item.plan.id, parsed) { onAdded(item.plan.id) } }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Surface2)) {
                            item.cover?.let { MediaImage(it, Modifier.fillMaxSize()) }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.plan.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            item.memoryDay?.let { Text(Dates.day(it), style = MaterialTheme.typography.bodySmall, color = TextMuted) }
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.navigationBarsPadding())
    }
}
