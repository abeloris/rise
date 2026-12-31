package es.rise.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.rise.R
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import kotlinx.coroutines.launch

private class IntroPage(val icon: ImageVector, val title: Int, val text: Int)

private val pages = listOf(
    IntroPage(Icons.Rounded.WbSunny, R.string.intro_1_title, R.string.intro_1_text),
    IntroPage(Icons.Rounded.AutoAwesome, R.string.intro_2_title, R.string.intro_2_text),
    IntroPage(Icons.Rounded.Lightbulb, R.string.intro_3_title, R.string.intro_3_text),
    IntroPage(Icons.Rounded.PlayArrow, R.string.intro_4_title, R.string.intro_4_text),
    IntroPage(Icons.Rounded.PhotoLibrary, R.string.intro_5_title, R.string.intro_5_text),
    IntroPage(Icons.Rounded.AutoAwesomeMosaic, R.string.intro_6_title, R.string.intro_6_text),
)

/**
 * Qué es Rise y cómo va, la primera vez (y desde Ajustes → «Cómo va Rise»): el sentido en una
 * frase y luego el camino entero, de una idea a un recuerdo. Se puede saltar.
 */
@Composable
fun IntroScreen(onDone: () -> Unit) {
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pager = rememberPagerState { pages.size }
        val scope = rememberCoroutineScope()
        BackHandler(onBack = onDone)
        Column(Modifier.fillMaxSize().background(Black).systemBarsPadding().padding(24.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDone) { Text(stringResource(R.string.action_skip), color = TextMuted) }
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
                val page = pages[i]
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(Surface1), contentAlignment = Alignment.Center) {
                        Icon(page.icon, null, tint = Accent, modifier = Modifier.size(34.dp))
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(
                        stringResource(page.title),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(page.text), style = MaterialTheme.typography.bodyLarge, color = TextMuted)
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(pages.size) { i ->
                    Box(Modifier.size(width = if (i == pager.currentPage) 22.dp else 8.dp, height = 8.dp).clip(CircleShape).background(if (i == pager.currentPage) Accent else Surface3))
                }
            }
            val last = pager.currentPage == pages.lastIndex
            AccentButton(
                stringResource(if (last) R.string.intro_start else R.string.action_next),
                onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
