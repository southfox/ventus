package org.forescoop.ventus.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LooksOne
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import org.forescoop.ventus.data.local.PreferenceStore
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.forescoop.ventus.R
import org.forescoop.ventus.ui.theme.VentusShapes
import org.forescoop.ventus.ui.theme.VentusSpacing

internal object TutorialSession {
    var hasShown = false
}

@Composable
fun VentusTutorial(onLogin: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { PreferenceStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val automaticallyShows by store.getBoolean(PreferenceStore.KEY_TUTORIAL_AUTOMATIC, true).collectAsState(initial = true)
    VentusTutorialDialog(
        automaticallyShows = automaticallyShows,
        onAutomaticallyShowsChange = { value -> scope.launch { store.saveBoolean(PreferenceStore.KEY_TUTORIAL_AUTOMATIC, value) } },
        onLogin = onLogin,
        onDismiss = onDismiss
    )
}

@Composable
fun AutomaticTutorial(onLogin: () -> Unit) {
    val context = LocalContext.current
    val store = remember { PreferenceStore(context.applicationContext) }
    val automaticallyShows by store.getBoolean(PreferenceStore.KEY_TUTORIAL_AUTOMATIC, true).collectAsState(initial = false)
    var dismissed by rememberSaveable { mutableStateOf(TutorialSession.hasShown) }
    if (automaticallyShows && !dismissed) {
        VentusTutorial(onLogin = onLogin, onDismiss = {
            dismissed = true
            TutorialSession.hasShown = true
        })
    }
}

@Composable
fun VentusTutorialDialog(
    automaticallyShows: Boolean,
    onAutomaticallyShowsChange: (Boolean) -> Unit,
    onLogin: () -> Unit,
    onDismiss: () -> Unit
) {
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier.safeDrawingPadding().padding(bottom = navigationBottom).dpadScroll(scrollState),
                contentAlignment = Alignment.TopCenter
            ) {
                VentusTutorialContent(
                    automaticallyShows = automaticallyShows,
                    onAutomaticallyShowsChange = onAutomaticallyShowsChange,
                    onLogin = { onDismiss(); onLogin() },
                    onStart = onDismiss,
                    modifier = Modifier.widthIn(max = 720.dp),
                    scrollState = scrollState
                )
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(VentusSpacing.s)) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.tutorial_close))
                }
            }
        }
    }
}

@Composable
fun VentusTutorialContent(
    automaticallyShows: Boolean,
    onAutomaticallyShowsChange: (Boolean) -> Unit,
    onLogin: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState()
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(VentusSpacing.xl)
    ) {
        Text(
            stringResource(R.string.tutorial_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(end = 40.dp).semantics { heading() }
        )
        Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)) {
            Icon(Icons.Outlined.Air, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
            Text(stringResource(R.string.help_welcome), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.tutorial_tagline), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        TutorialSection(Icons.Outlined.LooksOne, stringResource(R.string.tutorial_start_here)) {
            TutorialRow(Icons.Outlined.Place, stringResource(R.string.tutorial_choose_location), stringResource(R.string.tutorial_choose_location_detail))
            TutorialRow(Icons.Outlined.Dashboard, stringResource(R.string.tutorial_read_dashboard), stringResource(R.string.tutorial_read_dashboard_detail))
            TutorialRow(Icons.Outlined.Menu, stringResource(R.string.tutorial_explore_views), stringResource(R.string.tutorial_explore_views_detail))
        }

        var showsGuide by rememberSaveable { mutableStateOf(false) }
        val guideHint = stringResource(R.string.guide_open_hint)
        OutlinedButton(
            onClick = { showsGuide = true },
            modifier = Modifier.fillMaxWidth().semantics { onClick(label = guideHint) { showsGuide = true; true } }
        ) {
            Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(VentusSpacing.s))
            Text(stringResource(R.string.guide_open))
        }
        if (showsGuide) {
            org.forescoop.ventus.ui.guide.VentusGuideDialog(onDismiss = { showsGuide = false })
        }

        TutorialSection(Icons.Outlined.AccountCircle, stringResource(R.string.tutorial_account)) {
            Text(stringResource(R.string.tutorial_account_detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onLogin) {
                Icon(Icons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(VentusSpacing.s))
                Text(stringResource(R.string.tutorial_sign_in))
            }
        }

        TutorialSection(Icons.Outlined.AutoAwesome, stringResource(R.string.tutorial_free_pro)) {
            TutorialRow(Icons.Outlined.CheckCircle, stringResource(R.string.tutorial_without_account), stringResource(R.string.tutorial_without_account_detail))
            TutorialRow(Icons.Outlined.Key, stringResource(R.string.tutorial_regular_account), stringResource(R.string.tutorial_regular_account_detail))
            TutorialRow(Icons.Outlined.Stars, stringResource(R.string.tutorial_pro_account), stringResource(R.string.tutorial_pro_account_detail))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = !automaticallyShows,
                    role = Role.Switch,
                    onValueChange = { onAutomaticallyShowsChange(!it) }
                )
                .padding(vertical = VentusSpacing.xs)
        ) {
            Text(stringResource(R.string.tutorial_dont_show), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(VentusSpacing.m))
            Switch(checked = !automaticallyShows, onCheckedChange = null)
        }

        Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.tutorial_start_exploring))
        }
    }
}

@Composable
private fun TutorialSection(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, VentusShapes.card)
            .padding(VentusSpacing.l),
        verticalArrangement = Arrangement.spacedBy(VentusSpacing.m)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(VentusSpacing.s))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        content()
    }
}

@Composable
private fun TutorialRow(icon: ImageVector, title: String, detail: String) {
    Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp).padding(top = 2.dp))
        Spacer(Modifier.width(VentusSpacing.m))
        Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.xxs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
