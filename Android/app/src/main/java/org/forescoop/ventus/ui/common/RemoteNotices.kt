package org.forescoop.ventus.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import org.forescoop.ventus.R
import org.forescoop.ventus.data.remote.RemoteBanner
import org.forescoop.ventus.data.remote.RemoteSettings

@Composable
fun RemoteNotices() {
    val settings by RemoteSettings.live.collectAsState()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty().substringBefore(" ")
    }
    var dismissed by rememberSaveable { mutableStateOf("") }

    if (version.isNotEmpty() && settings.requiresUpdate(version)) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            title = { Text(stringResource(R.string.remote_update_title)) },
            text = { Text(stringResource(R.string.remote_update_message)) },
            confirmButton = {
                TextButton(onClick = { runCatching { uriHandler.openUri(settings.storeUrl) } }) {
                    Text(stringResource(R.string.remote_update_action))
                }
            }
        )
        return
    }

    val banner = settings.bannerFor(version)?.takeIf { it.id != dismissed } ?: return
    Box(modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(16.dp), contentAlignment = Alignment.BottomCenter) {
        RemoteBannerCard(
            banner = banner,
            onOpen = { link -> runCatching { uriHandler.openUri(link) } },
            onDismiss = { dismissed = banner.id }
        )
    }
}

@Composable
private fun RemoteBannerCard(banner: RemoteBanner, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (banner.severity) {
        RemoteBanner.Severity.INFO -> colors.secondaryContainer to colors.onSecondaryContainer
        RemoteBanner.Severity.WARNING -> colors.tertiaryContainer to colors.onTertiaryContainer
        RemoteBanner.Severity.CRITICAL -> colors.errorContainer to colors.onErrorContainer
    }
    val icon = when (banner.severity) {
        RemoteBanner.Severity.INFO -> Icons.Filled.Info
        RemoteBanner.Severity.WARNING -> Icons.Filled.Warning
        RemoteBanner.Severity.CRITICAL -> Icons.Filled.Error
    }
    Card(
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content)
    ) {
        Row(modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, modifier = Modifier.padding(top = 2.dp))
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                if (banner.title.isNotBlank()) {
                    Text(banner.title, style = MaterialTheme.typography.titleSmall)
                }
                if (banner.text.isNotBlank()) {
                    Text(banner.text, style = MaterialTheme.typography.bodyMedium)
                }
                banner.link?.let { link ->
                    TextButton(onClick = { onOpen(link) }) {
                        Text(stringResource(R.string.remote_banner_more))
                    }
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.dismiss))
            }
        }
    }
}
