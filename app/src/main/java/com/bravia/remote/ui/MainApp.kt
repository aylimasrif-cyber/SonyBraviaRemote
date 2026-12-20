package com.bravia.remote.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bravia.remote.RemoteViewModel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAB_REMOTE = 0
private const val TAB_APPS = 1
private const val TAB_TV = 2
private const val TAB_STYLE = 3

@Composable
fun MainApp(vm: RemoteViewModel) {
    val appearance by vm.appearance.collectAsStateWithLifecycle()
    BraviaTheme(appearance) { Root(vm) }
}

@Composable
private fun Root(vm: RemoteViewModel) {
    val rc = LocalRemote.current
    val appearance = LocalAppearance.current
    val tv by vm.tv.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val named by vm.namedLayouts.collectAsStateWithLifecycle()
    val disc by vm.discovery.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(TAB_REMOTE) }
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        if (vm.needsSetup.filterNotNull().first()) tab = TAB_TV
    }
    LaunchedEffect(Unit) {
        vm.messages.collect { text ->
            snack.currentSnackbarData?.dismiss()
            launch { snack.showSnackbar(text, duration = SnackbarDuration.Short) }
        }
    }

    Box(Modifier.fillMaxSize().background(rc.backgroundBrush(appearance.background))) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                NavigationBar(containerColor = Color.Transparent) {
                    val colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = rc.accent,
                        selectedTextColor = rc.onSurface,
                        unselectedIconColor = rc.muted,
                        unselectedTextColor = rc.muted,
                        indicatorColor = rc.accent.copy(alpha = 0.2f),
                    )
                    listOf(
                        Triple(TAB_REMOTE, "Remote", Icons.Rounded.SettingsRemote),
                        Triple(TAB_APPS, "Apps", Icons.Rounded.Apps),
                        Triple(TAB_TV, "TV", Icons.Rounded.Tv),
                        Triple(TAB_STYLE, "Style", Icons.Rounded.Palette),
                    ).forEach { (id, label, icon) ->
                        NavigationBarItem(
                            selected = tab == id,
                            onClick = { tab = id },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            colors = colors,
                        )
                    }
                }
            },
        ) { inner ->
            Box(Modifier.padding(inner).fillMaxSize()) {
                Crossfade(targetState = tab, label = "tab") { current ->
                    when (current) {
                        TAB_REMOTE -> RemoteScreen(
                            tv = tv,
                            layout = layout,
                            appearance = appearance,
                            onKey = vm::press,
                            onPower = vm::togglePower,
                            onShortcut = { vm.launch(it) },
                            onOpenApps = { tab = TAB_APPS },
                            onOpenTv = { tab = TAB_TV },
                        )
                        TAB_APPS -> AppsScreen(tv) { vm.launch(it) }
                        TAB_TV -> TvScreen(
                            tv = tv,
                            disc = disc,
                            onConnect = vm::connect,
                            onDiscover = vm::discover,
                            onForget = vm::forget,
                        )
                        else -> CustomizeScreen(
                            appearance = appearance,
                            layout = layout,
                            named = named,
                            onAppearance = vm::setAppearance,
                            onLayout = vm::setLayout,
                            onRestoreDefault = vm::restoreDefaultLayout,
                            onSaveNamed = vm::saveNamedLayout,
                            onApplyNamed = vm::applyNamedLayout,
                            onDeleteNamed = vm::deleteNamedLayout,
                        )
                    }
                }
            }
        }
    }
}
