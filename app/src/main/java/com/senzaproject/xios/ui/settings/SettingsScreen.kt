package com.senzaproject.xios.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.core.data.AnimPreset
import com.senzaproject.xios.core.data.BadgeMode
import com.senzaproject.xios.core.data.IconMode
import com.senzaproject.xios.core.data.IconShape
import com.senzaproject.xios.core.data.Keys
import com.senzaproject.xios.core.data.ThemeMode
import com.senzaproject.xios.core.data.XiosSettings
import com.senzaproject.xios.ui.components.GlassButton
import com.senzaproject.xios.ui.components.PillSlider
import com.senzaproject.xios.ui.components.ShapePicker
import com.senzaproject.xios.ui.components.plainClickable
import com.senzaproject.xios.ui.home.HomeViewModel
import com.senzaproject.xios.ui.theme.GlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Text(
            title.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
        )
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), tint = 1.5f, elevation = 4.dp) {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { content() }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row {
            Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(valueText, fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f))
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).padding(horizontal = 16.dp).background(Color.White.copy(alpha = 0.16f)))
}

@Composable
private fun IconSizeRow(value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("Kecil", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.weight(1f))
            Text("Besar", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.6f))
        }
        PillSlider(value, 0.7f..1.2f, onChange, Modifier.padding(top = 6.dp), mark = 1f)
    }
}

@Composable
private fun StepperRow(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(
            "−",
            fontSize = 22.sp,
            modifier = Modifier.plainClickable { if (value > min) onChange(value - 1) }.padding(horizontal = 14.dp)
        )
        Text(value.toString(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(24.dp))
        Text(
            "＋",
            fontSize = 20.sp,
            modifier = Modifier.plainClickable { if (value < max) onChange(value + 1) }.padding(horizontal = 14.dp)
        )
    }
}

@Composable
private fun <T> ChipRow(label: String, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(label, fontSize = 15.sp, modifier = Modifier.padding(bottom = 8.dp))
        Row(Modifier.horizontalScrollRow(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { opt ->
                val on = opt == selected
                Box(
                    Modifier
                        .background(if (on) Color.White.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                        .plainClickable { onSelect(opt) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(name(opt), fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun Modifier.horizontalScrollRow(): Modifier =
    this.then(Modifier.horizontalScroll(rememberScrollState()))

@Composable
private fun ActionRow(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().plainClickable(onClick).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(label, fontSize = 15.sp)
    }
}

/** Halaman setelan: grid, ikon, tampilan, animasi, badge, dan sistem (backup, launcher default). */
@Composable
fun SettingsScreen(vm: HomeViewModel, s: XiosSettings, topPad: Dp, bottomPad: Dp, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    BackHandler(enabled = true) { onClose() }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.setWallpaper(uri)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val json = vm.exportJson()
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } != null
                    } catch (_: Exception) {
                        false
                    }
                }
                message = if (ok) "Layout diekspor." else "Gagal mengekspor layout."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    try {
                        ctx.contentResolver.openInputStream(uri)?.use { String(it.readBytes()) }
                    } catch (_: Exception) {
                        null
                    }
                }
                message = if (text != null && vm.importJson(text)) "Layout dipulihkan." else "Berkas layout tidak valid."
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).plainClickable { }) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = topPad + 8.dp, bottom = bottomPad + 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Setelan", fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                GlassButton("Selesai", onClose)
            }
            message?.let {
                Text(it, fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 8.dp, start = 4.dp))
            }

            Section("Layar Utama") {
                StepperRow("Kolom", s.gridCols, 3, 6) { vm.setSetting(Keys.cols, it) }
                StepperRow("Baris", s.gridRows, 4, 8) { vm.setSetting(Keys.rows, it) }
                SliderRow("Ukuran label", s.labelScale, 0.8f..1.4f, "${(s.labelScale * 100).roundToInt()}%") { vm.setSetting(Keys.labelScale, it) }
                SwitchRow("Tampilkan label", s.showLabels) { vm.setSetting(Keys.showLabels, it) }
                SwitchRow("Kunci layout", s.lockLayout) { vm.setSetting(Keys.lockLayout, it) }
            }
            Section("Ikon") {
                IconSizeRow(s.iconScale) { vm.setSetting(Keys.iconScale, it) }
                RowDivider()
                ShapePicker(s.iconShape) { vm.setSetting(Keys.iconShape, it.name) }
                RowDivider()
                ChipRow("Efek", IconMode.values().toList(), s.iconMode, { it.label }) { vm.setSetting(Keys.iconMode, it.name) }
            }
            Section("Tampilan") {
                ChipRow("Tema", ThemeMode.values().toList(), s.theme, { it.label }) { vm.setSetting(Keys.theme, it.name) }
                SwitchRow("Blur kaca", s.blur) { vm.setSetting(Keys.blur, it) }
                SliderRow("Kekuatan blur", s.blurStrength, 0f..1f, "${(s.blurStrength * 100).roundToInt()}%") { vm.setSetting(Keys.blurStrength, it) }
                SliderRow("Tint dock", s.dockTint, 0f..1f, "${(s.dockTint * 100).roundToInt()}%") { vm.setSetting(Keys.dockTint, it) }
                SwitchRow("Aksen dari wallpaper", s.autoAccent) { vm.setSetting(Keys.autoAccent, it) }
                SwitchRow("Paralaks wallpaper", s.parallax) { vm.setSetting(Keys.parallax, it) }
                ActionRow("Pilih wallpaper dari galeri") { wallpaperPicker.launch("image/*") }
                ActionRow("Kembalikan wallpaper bawaan") { vm.resetWallpaper() }
            }
            Section("Animasi & Haptic") {
                ChipRow("Gaya animasi", AnimPreset.values().toList(), s.animPreset, { it.label }) { vm.setSetting(Keys.animPreset, it.name) }
                SliderRow("Kecepatan animasi", s.animSpeed, 0.5f..2f, "${(s.animSpeed * 100).roundToInt()}%") { vm.setSetting(Keys.animSpeed, it) }
                SwitchRow("Kurangi gerakan", s.reduceMotion) { vm.setSetting(Keys.reduceMotion, it) }
                SwitchRow("Haptic", s.haptics) { vm.setSetting(Keys.haptics, it) }
            }
            Section("Badge Notifikasi") {
                ChipRow("Tampilan", BadgeMode.values().toList(), s.badgeMode, { it.label }) { vm.setSetting(Keys.badgeMode, it.name) }
                ActionRow("Beri akses notifikasi (dibutuhkan badge)") {
                    try {
                        ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                    }
                }
            }
            Section("Sistem") {
                ActionRow("Jadikan launcher default") {
                    try {
                        ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                    }
                }
                ActionRow("Ekspor layout") { exportLauncher.launch("xios-layout.json") }
                ActionRow("Impor layout") { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                if (confirmReset) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassButton("Ya, reset layout", {
                            vm.resetLayout()
                            confirmReset = false
                            message = "Layout direset."
                        })
                        GlassButton("Batal", { confirmReset = false })
                    }
                } else {
                    ActionRow("Reset layout") { confirmReset = true }
                }
            }
            Section("Tentang") {
                Column(Modifier.padding(16.dp)) {
                    Text("XIOS Launcher 1.0.0", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Pengembang: SenzaProject", fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
                    Text("Font: Inter (SIL OFL 1.1)", fontSize = 12.sp, color = Color.White.copy(alpha = 0.5f))
                }
            }
            Box(Modifier.height(8.dp).size(0.dp))
        }
    }
}
