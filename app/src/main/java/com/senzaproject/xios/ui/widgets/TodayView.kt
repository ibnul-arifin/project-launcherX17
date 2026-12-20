package com.senzaproject.xios.ui.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.model.WidgetEntity
import com.senzaproject.xios.ui.components.GlassButton
import com.senzaproject.xios.ui.components.plainClickable
import com.senzaproject.xios.ui.home.HomeViewModel
import com.senzaproject.xios.ui.home.PendingWidget
import com.senzaproject.xios.ui.theme.GlassSurface
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Today View (halaman paling kiri): jam, baterai, dan widget sistem lewat AppWidgetHost. */
@Composable
fun TodayView(
    vm: HomeViewModel,
    widgets: List<WidgetEntity>,
    editing: Boolean,
    topPad: Dp,
    bottomPad: Dp
) {
    val ctx = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }

    fun finish(p: PendingWidget) {
        vm.addWidget(p.appWidgetId, p.provider.flattenToString())
        vm.pendingWidget = null
    }

    fun cancel(p: PendingWidget) {
        try {
            Graph.widgetHost.deleteAppWidgetId(p.appWidgetId)
        } catch (_: Exception) {
        }
        vm.pendingWidget = null
    }

    val configLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val p = vm.pendingWidget ?: return@rememberLauncherForActivityResult
        if (res.resultCode == Activity.RESULT_OK) finish(p) else cancel(p)
    }

    fun proceed(p: PendingWidget) {
        val cfg = p.configure
        if (cfg != null) {
            try {
                configLauncher.launch(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                        component = cfg
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, p.appWidgetId)
                    }
                )
            } catch (_: Exception) {
                finish(p)
            }
        } else {
            finish(p)
        }
    }

    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val p = vm.pendingWidget ?: return@rememberLauncherForActivityResult
        if (res.resultCode == Activity.RESULT_OK) proceed(p) else cancel(p)
    }

    fun pick(info: AppWidgetProviderInfo) {
        showPicker = false
        val awm = AppWidgetManager.getInstance(ctx)
        val id = try {
            Graph.widgetHost.allocateAppWidgetId()
        } catch (_: Exception) {
            return
        }
        val pending = PendingWidget(id, info.provider, info.configure)
        vm.pendingWidget = pending
        val bound = try {
            awm.bindAppWidgetIdIfAllowed(id, info.provider)
        } catch (_: Exception) {
            false
        }
        if (bound) {
            proceed(pending)
        } else {
            try {
                bindLauncher.launch(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    }
                )
            } catch (_: Exception) {
                cancel(pending)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = topPad + 20.dp, bottom = bottomPad + 24.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)
        ) {
            ClockCard()
            BatteryCard()
            widgets.forEach { w ->
                HostedWidget(w, editing) { vm.removeWidget(w) }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                GlassButton("＋ Tambah Widget", { showPicker = true })
            }
        }
        if (showPicker) WidgetPicker(onPick = { pick(it) }, onClose = { showPicker = false })
    }
}

@Composable
private fun ClockCard() {
    val now by produceState(Date()) {
        while (true) {
            value = Date()
            delay(60_000L - (System.currentTimeMillis() % 60_000L) + 50L)
        }
    }
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val date = remember(now) { SimpleDateFormat("EEEE, d MMMM", Locale("id", "ID")).format(now) }
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), tint = 1.2f) {
        Column(Modifier.padding(20.dp)) {
            Text(date, fontSize = 14.sp, color = Color.White.copy(alpha = 0.75f), fontWeight = FontWeight.Medium)
            Text(time, fontSize = 54.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BatteryCard() {
    val ctx = LocalContext.current
    var level by remember { mutableIntStateOf(readBattery(ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))) }
    DisposableEffect(ctx) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                level = readBattery(intent)
            }
        }
        ContextCompat.registerReceiver(ctx, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { ctx.unregisterReceiver(receiver) }
    }
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), tint = 1.2f) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Baterai", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("$level%", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f))) {
                Box(
                    Modifier
                        .fillMaxWidth((level / 100f).coerceIn(0.02f, 1f))
                        .height(8.dp)
                        .background(if (level <= 20) Color(0xFFFF453A) else Color(0xFF30D158), RoundedCornerShape(50))
                )
            }
        }
    }
}

private fun readBattery(intent: Intent?): Int {
    val l = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val s = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    return if (l < 0 || s <= 0) 0 else (l * 100f / s).toInt().coerceIn(0, 100)
}

@Composable
private fun HostedWidget(entity: WidgetEntity, editing: Boolean, onRemove: () -> Unit) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val info = remember(entity.appWidgetId) {
        try {
            AppWidgetManager.getInstance(ctx).getAppWidgetInfo(entity.appWidgetId)
        } catch (_: Exception) {
            null
        }
    }
    val height = remember(info) {
        if (info == null) 96.dp else with(density) { info.minHeight.toDp() }.coerceIn(96.dp, 420.dp)
    }
    Box(Modifier.fillMaxWidth()) {
        if (info == null) {
            GlassSurface(Modifier.fillMaxWidth().height(96.dp), shape = RoundedCornerShape(26.dp)) {
                Text("Widget tidak dapat dimuat", Modifier.align(Alignment.Center), color = Color.White.copy(alpha = 0.75f))
            }
        } else {
            AndroidView(
                factory = { c -> Graph.widgetHost.createView(c, entity.appWidgetId, info) },
                modifier = Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(26.dp))
            )
        }
        if (editing) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(30.dp)
                    .background(Color(0xFF3A3A3C), RoundedCornerShape(50))
                    .plainClickable(onRemove),
                contentAlignment = Alignment.Center
            ) { Text("−", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun WidgetPicker(onPick: (AppWidgetProviderInfo) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val providers = remember {
        val pm = ctx.packageManager
        try {
            AppWidgetManager.getInstance(ctx).installedProviders
                .sortedBy { it.loadLabel(pm)?.lowercase(Locale.getDefault()).orEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).plainClickable(onClose)) {
        GlassSurface(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.72f).padding(10.dp).plainClickable { },
            shape = RoundedCornerShape(30.dp),
            tint = 2.4f
        ) {
            Column(Modifier.fillMaxSize()) {
                Text("Pilih Widget", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(20.dp))
                LazyColumn(Modifier.fillMaxSize()) {
                    items(providers) { info ->
                        val pm = ctx.packageManager
                        val icon = remember(info) {
                            try {
                                info.loadIcon(ctx, 0)?.toBitmap(96, 96)?.asImageBitmap()
                            } catch (_: Exception) {
                                null
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().plainClickable { onPick(info) }.padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(40.dp)) {
                                icon?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize()) }
                            }
                            Text(
                                info.loadLabel(pm)?.toString().orEmpty().ifBlank { info.provider.packageName },
                                modifier = Modifier.padding(start = 14.dp),
                                fontSize = 15.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
