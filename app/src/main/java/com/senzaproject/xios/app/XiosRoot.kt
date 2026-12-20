package com.senzaproject.xios.app

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.senzaproject.xios.ui.home.HomeScreen
import com.senzaproject.xios.ui.home.HomeViewModel
import com.senzaproject.xios.ui.theme.Motion
import com.senzaproject.xios.ui.theme.XiosTheme

private fun animationsDisabled(context: Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (_: Exception) {
    false
}

@Composable
fun XiosRoot(vm: HomeViewModel) {
    val settings by vm.settings.collectAsState()
    val wallpaper by Graph.wallpaper.data.collectAsState()
    val ctx = LocalContext.current
    var systemNoAnim by remember { mutableStateOf(animationsDisabled(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { systemNoAnim = animationsDisabled(ctx) }

    val motion = remember(settings.animPreset, settings.animSpeed, settings.reduceMotion, systemNoAnim) {
        Motion(settings.animPreset, settings.animSpeed, settings.reduceMotion || systemNoAnim)
    }
    XiosTheme(settings, motion, wallpaper) { HomeScreen(vm) }
}
