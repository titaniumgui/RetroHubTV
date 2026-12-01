package com.retrohub.desktop.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.retrohub.tv.data.GameTile
import com.retrohub.tv.data.ProfileEntity
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.i18n.trCount
import java.io.File

object RH {
    val Bg = Color(0xFF000000)
    val Surface = Color(0xFF121212)
    val SurfaceHi = Color(0xFF1E1E1E)
    val Line = Color(0xFF2A2A2A)
    val Text = Color(0xFFF5F5F5)
    val TextDim = Color(0xFFA3A3A3)
    val TextFaint = Color(0xFF6E6E6E)
    val Ok = Color(0xFF34D399)
    val Gold = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)
    val Glass = Color.Black.copy(alpha = 0.38f)
    val GlassLine = Color.White.copy(alpha = 0.22f)
    val Avatars = listOf(
        Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFF10B981), Color(0xFFF59E0B),
        Color(0xFF8B5CF6), Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFF84CC16),
    )
}

@Composable
fun RetroHubTheme(content: @Composable () -> Unit) {
    fun style(size: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontSize = size.sp, lineHeight = (size * 1.35f).sp, fontWeight = weight)
    MaterialTheme(
        colorScheme = darkColorScheme(background = RH.Bg, surface = RH.Surface, onBackground = RH.Text, onSurface = RH.Text),
        typography = Typography(
            displayLarge = style(48, FontWeight.Bold),
            displaySmall = style(32, FontWeight.Bold),
            headlineLarge = style(30, FontWeight.Medium),
            headlineMedium = style(26, FontWeight.Medium),
            headlineSmall = style(21, FontWeight.Medium),
            titleMedium = style(16, FontWeight.Medium),
            titleSmall = style(14, FontWeight.Medium),
            bodyLarge = style(16),
            bodyMedium = style(14),
            bodySmall = style(12),
            labelMedium = style(12, FontWeight.Medium),
            labelSmall = style(11, FontWeight.Medium),
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides RH.Text, content = content)
    }
}

/** Anything selectable: a white ring and slight zoom when focused; works with pad, keys and mouse. */
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    container: Color = RH.Surface,
    focusedContainer: Color = RH.SurfaceHi,
    contentColor: Color = RH.Text,
    focusedContentColor: Color = RH.Text,
    focusedScale: Float = 1.05f,
    ring: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val hub = LocalInput.current
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val click by rememberUpdatedState(onClick)
    val scale by animateFloatAsState(if (focused) focusedScale else 1f)
    DisposableEffect(Unit) {
        onDispose { if (hub.focused === requester) { hub.focused = null; hub.activate = null } }
    }
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .focusRequester(requester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) {
                    hub.focused = requester
                    hub.activate = { click() }
                } else if (hub.focused === requester) {
                    hub.activate = null
                }
            }
            .clip(shape)
            .background(if (focused) focusedContainer else container)
            .then(if (focused && ring) Modifier.border(3.dp, Color.White, shape) else Modifier)
            .clickable(remember { MutableInteractionSource() }, indication = null) { click() },
    ) {
        CompositionLocalProvider(LocalContentColor provides if (focused) focusedContentColor else contentColor) { content() }
    }
}

/** Pill button: dark when idle, white with black text when focused. */
@Composable
fun RhButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        container = Color.White.copy(alpha = if (primary) 0.18f else 0.10f),
        focusedContainer = Color.White,
        focusedContentColor = Color.Black,
        ring = false,
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                if (text.isNotEmpty()) Spacer(Modifier.width(8.dp))
            }
            if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
    }
}

/** The controller mark, read from the Android app's vector drawable. */
private val controllerIcon: ImageVector by lazy {
    val xml = Thread.currentThread().contextClassLoader.getResource("ic_controller.xml")!!.readText()
    val path = Regex("android:pathData=\"([^\"]+)\"").find(xml)!!.groupValues[1]
    ImageVector.Builder(defaultWidth = 48.dp, defaultHeight = 32.dp, viewportWidth = 48f, viewportHeight = 32f)
        .addPath(addPathNodes(path), fill = SolidColor(Color.White))
        .build()
}

@Composable
fun ControllerMark(modifier: Modifier = Modifier) {
    Icon(controllerIcon, contentDescription = null, tint = Color.White, modifier = modifier)
}

/** White controller + "RetroHub TV" wordmark. Always left to right: it's a name, even in Arabic. */
@Composable
fun BrandMark(modifier: Modifier = Modifier, height: Dp = 22.dp) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            ControllerMark(Modifier.size(width = height * 1.5f, height = height))
            Spacer(Modifier.width(12.dp))
            Text("RetroHub", fontSize = (height.value * 0.95f).sp, fontWeight = FontWeight.Bold)
            Text(" TV", fontSize = (height.value * 0.95f).sp, fontWeight = FontWeight.Light)
        }
    }
}

@Composable
fun Avatar(profile: ProfileEntity?, size: Dp) {
    val color = RH.Avatars[((profile?.colorIndex ?: 0) % RH.Avatars.size)]
    Box(
        Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.65f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            profile?.name?.trim()?.firstOrNull()?.uppercase() ?: "?",
            color = Color.White,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

fun gamesLabel(count: Int): String = trCount(count, "{0} game", "{0} games")

/** Horizontal gradient from the reading-start edge: left in English, right in Arabic. */
@Composable
fun startScrim(vararg stops: Pair<Float, Color>): Brush {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return Brush.horizontalGradient(*stops, startX = if (rtl) Float.POSITIVE_INFINITY else 0f, endX = if (rtl) 0f else Float.POSITIVE_INFINITY)
}

@Composable
fun Artwork(path: String?, modifier: Modifier, scale: ContentScale = ContentScale.Crop) {
    if (path != null) AsyncImage(model = File(path), contentDescription = null, contentScale = scale, modifier = modifier)
}

private val placeholderColors = listOf(
    Color(0xFF1E3A5F), Color(0xFF4C1D4F), Color(0xFF14432F), Color(0xFF5B2A14), Color(0xFF2E2A5C), Color(0xFF3F3F46),
)

/** Cover art, or a coloured card with the title when there is none. */
@Composable
fun CoverBox(tile: GameTile, modifier: Modifier, image: String? = tile.coverPath, label: Boolean = true) {
    val base = placeholderColors[(tile.id % placeholderColors.size).toInt()]
    Box(modifier.background(Brush.verticalGradient(listOf(base, Color(0xFF0A0A0A))))) {
        if (image != null) {
            Artwork(image, Modifier.fillMaxSize())
        } else if (label) {
            Text(
                tile.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (tile.favorite) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Star, contentDescription = null, tint = RH.Gold, modifier = Modifier.size(14.dp)) }
        }
    }
}

/** Horizontal row of wide cards (recent, favourites). */
@Composable
fun Shelf(
    title: String,
    tiles: List<GameTile>,
    prefix: String,
    memory: FocusMemory,
    onFocused: (GameTile) -> Unit,
    onClick: (GameTile) -> Unit,
) {
    Column {
        SectionTitle(title, Modifier.padding(start = 56.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 56.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(tiles, key = { it.id }) { tile ->
                FocusSurface(
                    onClick = { onClick(tile) },
                    modifier = Modifier
                        .remembered(memory, "$prefix:${tile.id}")
                        .onFocusChanged { if (it.hasFocus) onFocused(tile) }
                        .size(200.dp, 114.dp),
                ) {
                    CoverBox(tile, Modifier.fillMaxSize(), image = tile.screenshotPath ?: tile.coverPath)
                }
            }
        }
    }
}

/** Portrait card for grids. */
@Composable
fun GridTile(tile: GameTile, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(8.dp)) {
        FocusSurface(onClick, modifier.onFocusChanged { focused = it.hasFocus }.fillMaxWidth().aspectRatio(0.72f)) {
            CoverBox(tile, Modifier.fillMaxSize())
        }
        Text(
            tile.title,
            style = MaterialTheme.typography.bodySmall,
            color = if (focused) RH.Text else RH.TextFaint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, start = 3.dp, end = 3.dp),
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(vertical = 4.dp))
}

@Composable
fun FieldRow(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, hint: String? = null) {
    FocusSurface(onClick, modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), container = Color.White.copy(alpha = 0.05f), focusedContainer = Color.White.copy(alpha = 0.14f), focusedScale = 1.01f) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = RH.TextFaint)
            Text(
                value.ifBlank { tr("Not set") },
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = RH.TextFaint)
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, hint: String? = null) {
    FocusSurface(onToggle, modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), container = Color.White.copy(alpha = 0.05f), focusedContainer = Color.White.copy(alpha = 0.14f), focusedScale = 1.01f) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = RH.TextFaint)
            }
            Spacer(Modifier.width(16.dp))
            Box(
                Modifier.size(44.dp, 26.dp).clip(RoundedCornerShape(50)).background(if (checked) Color.White else Color.White.copy(alpha = 0.18f)).padding(3.dp),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(if (checked) Color.Black else RH.TextDim))
            }
        }
    }
}

@Composable
fun InfoLine(label: String, value: String, valueColor: Color = RH.Text, mono: Boolean = false) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = RH.TextFaint, modifier = Modifier.width(150.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
                textDirection = TextDirection.Content,
            ),
            color = valueColor,
        )
    }
}

@Composable
fun Notice(text: String, modifier: Modifier = Modifier, color: Color = RH.TextDim) {
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(16.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
fun Chip(text: String) {
    Box(Modifier.border(1.dp, RH.Line, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = RH.TextDim)
    }
}
