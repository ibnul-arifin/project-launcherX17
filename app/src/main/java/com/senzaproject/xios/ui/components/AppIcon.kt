package com.senzaproject.xios.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.data.BadgeMode
import com.senzaproject.xios.core.data.IconShape
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.core.model.HomeItem
import com.senzaproject.xios.core.model.ItemType
import com.senzaproject.xios.ui.theme.LocalLook
import com.senzaproject.xios.ui.theme.LocalMotion
import com.senzaproject.xios.ui.theme.LocalSettings
import kotlin.math.PI
import kotlin.math.sin

/** Ikon aplikasi dari IconLoader (bitmap berukuran tepat, di-cache). Ukuran tampil ditentukan [modifier]. */
@Composable
fun AppIconImage(app: AppInfo, bitmapPx: Int, modifier: Modifier = Modifier) {
    val settings = LocalSettings.current
    val accent = LocalLook.current.accent.toArgb()
    val shape = settings.iconShape
    val mode = settings.iconMode
    val px = bitmapPx.coerceAtLeast(8)
    val bitmap by produceState<ImageBitmap?>(
        Graph.icons.peek(app, px, shape, mode, accent), app.key, px, shape, mode, accent
    ) {
        value = Graph.icons.peek(app, px, shape, mode, accent) ?: Graph.icons.load(app, px, shape, mode, accent)
    }
    Box(modifier) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                filterQuality = FilterQuality.Medium
            )
        }
    }
}

/** Ikon folder: kotak kaca dengan pratinjau 3x3 isi folder. */
@Composable
fun FolderIcon(apps: List<AppInfo>, sizePx: Float, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val iconShape = LocalSettings.current.iconShape
    val shape = remember(iconShape) { iconClipShape(iconShape) }
    val sizeDp = with(density) { sizePx.toDp() }
    val padFactor = when (iconShape) {
        IconShape.SQUIRCLE, IconShape.ROUNDED, IconShape.ORIGINAL, IconShape.PETAL, IconShape.PETAL_FLIP -> 0.11f
        else -> 0.17f
    }
    val pad = sizeDp * padFactor
    val gap = sizeDp * 0.035f
    val mini = (sizeDp - pad * 2 - gap * 2) / 3
    val miniPx = with(density) { mini.toPx() }.toInt()
    Box(
        modifier
            .size(sizeDp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.18f))))
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
    ) {
        Column(Modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.spacedBy(gap)) {
            for (r in 0 until 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (c in 0 until 3) {
                        val a = apps.getOrNull(r * 3 + c)
                        Box(Modifier.size(mini)) {
                            if (a != null) AppIconImage(a, miniPx, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}

/** Isi ikon (aplikasi atau folder) tanpa label — dipakai di grid, dock, dan bayangan drag. */
@Composable
fun IconBody(item: HomeItem, app: AppInfo?, folderApps: List<AppInfo>, iconPx: Float, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val dp = with(density) { iconPx.toDp() }
    if (item.type == ItemType.FOLDER) {
        FolderIcon(folderApps, iconPx, modifier)
    } else if (app != null) {
        AppIconImage(app, iconPx.toInt(), modifier.size(dp))
    }
}

@Composable
fun labelStyle(sizeSp: Float) = LocalTextStyle.current.copy(
    fontSize = sizeSp.sp,
    fontWeight = FontWeight.Medium,
    color = Color.White,
    textAlign = TextAlign.Center,
    shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1f), 3f)
)

@Composable
fun NotificationBadge(count: Int, mode: BadgeMode, modifier: Modifier = Modifier) {
    val visible = mode != BadgeMode.OFF && count > 0
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = 500f)) + fadeIn(),
        exit = scaleOut() + fadeOut()
    ) {
        if (mode == BadgeMode.DOT) {
            Box(Modifier.size(12.dp).background(Color(0xFFFF3B30), CircleShape).border(1.5.dp, Color.White, CircleShape))
        } else {
            Box(
                Modifier
                    .background(Color(0xFFFF3B30), CircleShape)
                    .border(1.5.dp, Color.White, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = count.coerceAtMost(99),
                    transitionSpec = {
                        (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                    },
                    label = "badgeCount"
                ) { n ->
                    Text(n.toString(), style = labelStyle(11f).copy(fontWeight = FontWeight.Bold, shadow = null))
                }
            }
        }
    }
}

/**
 * Satu sel ikon di grid/dock: ikon, label, badge, tombol hapus (mode edit), efek tekan, jiggle.
 * Semua gestur ditangani di level halaman; di sini hanya tampilan dan semantik aksesibilitas.
 */
@Composable
fun HomeIcon(
    item: HomeItem,
    app: AppInfo?,
    label: String,
    folderApps: List<AppInfo>,
    iconPx: Float,
    cellW: Float,
    cellH: Float,
    labelPx: Float,
    showLabel: Boolean,
    labelScale: Float,
    editing: Boolean,
    clock: State<Float>,
    pressed: Boolean,
    hovered: Boolean,
    hidden: Boolean,
    badge: Int,
    badgeMode: BadgeMode,
    a11yActions: List<CustomAccessibilityAction>,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val motion = LocalMotion.current
    val scale = animateFloatAsState(
        targetValue = when {
            pressed -> 0.92f
            hovered -> 1.14f
            else -> 1f
        },
        animationSpec = if (pressed) motion.fast<Float>() else motion.bouncy<Float>(),
        label = "iconScale"
    )
    val phase = remember(item.id) { ((item.id * 7919L) % 1000L) / 1000f }
    val freq = remember(item.id) { 1f / (0.22f + ((item.id * 104729L) % 60L) / 1000f) }
    val iconDp = with(density) { iconPx.toDp() }

    Box(
        modifier
            .size(with(density) { cellW.toDp() }, with(density) { cellH.toDp() })
            .graphicsLayer { alpha = if (hidden) 0f else 1f }
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
                onClick(label = "Buka") { onActivate(); true }
                customActions = a11yActions
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
                rotationZ = if (editing) 2.2f * sin((2.0 * PI * (clock.value * freq + phase)).toFloat()) else 0f
            }
        ) {
            Box(Modifier.size(iconDp)) {
                IconBody(item, app, folderApps, iconPx)
                NotificationBadge(
                    count = badge,
                    mode = badgeMode,
                    modifier = Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp)
                )
                AnimatedVisibility(
                    visible = editing,
                    modifier = Modifier.align(Alignment.TopStart).offset((-7).dp, (-7).dp),
                    enter = scaleIn(spring(dampingRatio = 0.55f, stiffness = 500f)) + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Box(
                        Modifier.size(22.dp).background(Color(0xFF3A3A3C), CircleShape).border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(width = 10.dp, height = 2.dp).background(Color.White, RoundedCornerShape(1.dp)))
                    }
                }
            }
            if (showLabel && labelPx > 0f) {
                Text(
                    text = label,
                    style = labelStyle(11f * labelScale),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .width(with(density) { (cellW - 4.dp.toPx()).toDp() })
                )
            }
        }
    }
}
