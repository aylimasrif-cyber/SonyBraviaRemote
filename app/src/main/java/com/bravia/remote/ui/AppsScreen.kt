package com.bravia.remote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bravia.remote.Link
import com.bravia.remote.TvState
import com.bravia.remote.model.TvApp

@Composable
fun AppsScreen(tv: TvState, onLaunch: (TvApp) -> Unit) {
    val rc = LocalRemote.current
    val caps = tv.caps
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            "TV apps",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = rc.onSurface,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        when {
            tv.ip.isBlank() -> Notice("Connect your TV first (TV tab). The app list is read from the TV itself.")
            tv.link == Link.STANDBY || tv.link == Link.UNREACHABLE || tv.link == Link.AUTH_ERROR ->
                Notice("The TV isn't ready (${linkText(tv.link).lowercase()}), so its app list can't be read right now.")
            caps.appsSupported == false -> Notice(
                "This TV doesn't offer app launching over the network." +
                    (if (caps.appsNote.isNotBlank()) "\n\n${caps.appsNote}" else "") +
                    "\n\nUse the Home key on the Remote tab and navigate with the pad instead.",
            )
            caps.appsSupported == null -> Notice("Reading the app list...")
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(caps.apps, key = { it.uri }) { app ->
                    RemoteButton(Modifier.fillMaxWidth().height(72.dp), onClick = { onLaunch(app) }) { c ->
                        Text(
                            app.title,
                            color = c,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Notice(text: String) {
    val rc = LocalRemote.current
    Panel {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Text(text, color = rc.muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
