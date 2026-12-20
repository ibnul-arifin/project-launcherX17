package com.senzaproject.xios.ui.search

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.ui.components.AppIconImage
import com.senzaproject.xios.ui.components.ClearGlyph
import com.senzaproject.xios.ui.components.SearchGlyph
import com.senzaproject.xios.ui.components.SlidersGlyph
import com.senzaproject.xios.ui.components.plainClickable
import com.senzaproject.xios.ui.theme.GlassSurface
import com.senzaproject.xios.ui.theme.LocalMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private class SettingsEntry(val label: String, val action: String?)

private val systemSettings = listOf(
    SettingsEntry("Wi-Fi", Settings.ACTION_WIFI_SETTINGS),
    SettingsEntry("Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS),
    SettingsEntry("Layar", Settings.ACTION_DISPLAY_SETTINGS),
    SettingsEntry("Suara", Settings.ACTION_SOUND_SETTINGS),
    SettingsEntry("Baterai", Settings.ACTION_BATTERY_SAVER_SETTINGS),
    SettingsEntry("Aplikasi", Settings.ACTION_APPLICATION_SETTINGS),
    SettingsEntry("Lokasi", Settings.ACTION_LOCATION_SOURCE_SETTINGS),
    SettingsEntry("Penyimpanan", Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
    SettingsEntry("Aksesibilitas", Settings.ACTION_ACCESSIBILITY_SETTINGS),
    SettingsEntry("Setelan sistem", Settings.ACTION_SETTINGS),
    SettingsEntry("Setelan XIOS Launcher", null)
)

private class ContactHit(val id: Long, val lookupKey: String, val name: String)

private suspend fun searchContacts(context: Context, query: String): List<ContactHit> = withContext(Dispatchers.IO) {
    try {
        val out = ArrayList<ContactHit>()
        context.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.LOOKUP_KEY,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY
            ),
            "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} LIKE ?",
            arrayOf("%$query%"),
            "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} ASC"
        )?.use { c ->
            while (c.moveToNext() && out.size < 5) {
                out += ContactHit(c.getLong(0), c.getString(1).orEmpty(), c.getString(2).orEmpty())
            }
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

@Composable
private fun ResultSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(
            title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
        )
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), tint = 1.4f, elevation = 6.dp) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun ResultRow(onClick: () -> Unit, leading: @Composable () -> Unit, text: String) {
    Row(
        Modifier.fillMaxWidth().plainClickable(onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Text(text, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp), maxLines = 1)
    }
}

/**
 * Spotlight: pencarian lokal (aplikasi, kontak, setelan). Indeks berada di perangkat,
 * tidak ada kueri yang dikirim keluar. Dibuka lewat swipe turun di Home.
 */
@Composable
fun SpotlightOverlay(
    progress: () -> Float,
    open: Boolean,
    apps: List<AppInfo>,
    topPad: Dp,
    onClose: () -> Unit,
    onLaunch: (AppInfo, Rect) -> Unit,
    onOpenXiosSettings: () -> Unit
) {
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    val q = query.trim()

    BackHandler(enabled = open) { onClose() }
    LaunchedEffect(open) {
        if (open) {
            delay(80)
            try {
                requester.requestFocus()
            } catch (_: Exception) {
            }
        } else {
            query = ""
            focus.clearFocus()
        }
    }

    var hasContacts by remember {
        mutableStateOf(ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasContacts = it }

    val contacts by produceState(emptyList<ContactHit>(), q, hasContacts) {
        value = if (q.length >= 2 && hasContacts) {
            delay(150)
            searchContacts(ctx, q)
        } else emptyList()
    }
    val matchedApps = remember(apps, q) {
        if (q.isEmpty()) emptyList() else apps.filter { it.label.contains(q, ignoreCase = true) }.take(8)
    }
    val matchedSettings = remember(q) {
        if (q.isEmpty()) emptyList() else systemSettings.filter { it.label.contains(q, ignoreCase = true) }.take(4)
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
            .background(Color.Black.copy(alpha = 0.34f))
            .plainClickable(onClose)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .padding(top = topPad + 8.dp, start = 16.dp, end = 16.dp)
                .graphicsLayer {
                    val p = progress().coerceIn(0f, 1f)
                    translationY = -(1f - p) * 60.dp.toPx()
                    scaleX = 0.94f + 0.06f * p
                    scaleY = 0.94f + 0.06f * p
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .plainClickable { }
        ) {
            GlassSurface(Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(24.dp), tint = 1.6f, elevation = 6.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SearchGlyph(Color.White.copy(alpha = 0.75f))
                    Box(Modifier.weight(1f).padding(start = 10.dp)) {
                        if (query.isEmpty()) Text("Cari", fontSize = 17.sp, color = Color.White.copy(alpha = 0.6f))
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 17.sp),
                            cursorBrush = SolidColor(Color.White),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                matchedApps.firstOrNull()?.let { onLaunch(it, Rect.Zero) }
                            }),
                            modifier = Modifier.fillMaxWidth().focusRequester(requester)
                        )
                    }
                    if (query.isNotEmpty()) {
                        ClearGlyph(Color.White, Modifier.plainClickable { query = "" }.padding(2.dp), 22.dp)
                    }
                }
            }

            LazyColumn(Modifier.fillMaxSize()) {
                if (q.isEmpty()) {
                    item {
                        Text(
                            "Cari aplikasi, kontak, dan setelan",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 24.dp, start = 8.dp)
                        )
                    }
                }
                if (matchedApps.isNotEmpty()) {
                    item {
                        ResultSection("Aplikasi") {
                            matchedApps.forEach { app ->
                                ResultRow(
                                    onClick = { onLaunch(app, Rect.Zero) },
                                    leading = { AppIconImage(app, 100, Modifier.size(38.dp)) },
                                    text = app.label
                                )
                            }
                        }
                    }
                }
                if (q.length >= 2 && !hasContacts) {
                    item {
                        ResultSection("Kontak") {
                            ResultRow(
                                onClick = { permission.launch(Manifest.permission.READ_CONTACTS) },
                                leading = { Box(Modifier.size(38.dp)) },
                                text = "Izinkan akses kontak untuk mencari kontak"
                            )
                        }
                    }
                } else if (contacts.isNotEmpty()) {
                    item {
                        ResultSection("Kontak") {
                            contacts.forEach { c ->
                                ResultRow(
                                    onClick = {
                                        val uri = ContactsContract.Contacts.getLookupUri(c.id, c.lookupKey)
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        onClose()
                                    },
                                    leading = {
                                        Box(
                                            Modifier.size(38.dp).background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(50)),
                                            contentAlignment = Alignment.Center
                                        ) { Text(c.name.take(1).uppercase(), fontWeight = FontWeight.Bold) }
                                    },
                                    text = c.name
                                )
                            }
                        }
                    }
                }
                if (matchedSettings.isNotEmpty()) {
                    item {
                        ResultSection("Setelan") {
                            matchedSettings.forEach { entry ->
                                ResultRow(
                                    onClick = {
                                        val action = entry.action
                                        if (action == null) {
                                            onOpenXiosSettings()
                                        } else {
                                            try {
                                                ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                onClose()
                                            } catch (_: Exception) {
                                            }
                                        }
                                    },
                                    leading = {
                                        Box(
                                            Modifier.size(38.dp).background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) { SlidersGlyph(Color.White, size = 22.dp) }
                                    },
                                    text = entry.label
                                )
                            }
                        }
                    }
                }
                if (q.isNotEmpty() && matchedApps.isEmpty() && matchedSettings.isEmpty() && contacts.isEmpty()) {
                    item {
                        Text(
                            "Tidak ada hasil untuk “$q”",
                            color = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.padding(top = 28.dp, start = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
