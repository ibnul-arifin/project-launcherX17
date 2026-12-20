package com.senzaproject.xios

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.app.XiosRoot
import com.senzaproject.xios.ui.home.HomeViewModel

/** Satu-satunya Activity. Menangani perubahan konfigurasi sendiri (lihat manifest) agar state tidak hilang. */
class MainActivity : ComponentActivity() {
    private val vm: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent { XiosRoot(vm) }
    }

    override fun onStart() {
        super.onStart()
        try {
            Graph.widgetHost.startListening()
        } catch (_: Exception) {
        }
        Graph.apps.scheduleRefresh(150L)
    }

    override fun onStop() {
        super.onStop()
        try {
            Graph.widgetHost.stopListening()
        } catch (_: Exception) {
        }
    }

    /** Tombol Home ditekan saat launcher sudah di depan. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            vm.goHome()
        }
    }
}
