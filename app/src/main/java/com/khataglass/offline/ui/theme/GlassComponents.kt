package com.khataglass.offline.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khataglass.offline.data.repository.ReceiptStorage
import kotlin.math.abs

/**
 * Ambient Apple-inspired aurora mesh background.
 * Drawn in a single lightweight Canvas pass (zero GPU blur cost on low-end phones).
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val c = KhataTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.backgroundBase)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.auroraTopStart, Color.Transparent),
                    center = Offset(w * 0.12f, h * 0.06f),
                    radius = w * 0.92f
                ),
                center = Offset(w * 0.12f, h * 0.06f),
                radius = w * 0.92f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.auroraTopEnd, Color.Transparent),
                    center = Offset(w * 0.95f, h * 0.22f),
                    radius = w * 0.85f
                ),
                center = Offset(w * 0.95f, h * 0.22f),
                radius = w * 0.85f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.auroraBottom, Color.Transparent),
                    center = Offset(w * 0.35f, h * 0.92f),
                    radius = w * 0.95f
                ),
                center = Offset(w * 0.35f, h * 0.92f),
                radius = w * 0.95f
            )
        }
        content()
    }
}

/**
 * Apple-style translucent frosted glass card with specular top-left rim border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    strong: Boolean = false,
    tint: Color? = null,
    elevation: Dp = if (KhataTheme.colors.isDark) 0.dp else 10.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val c = KhataTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.978f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_press"
    )

    val fillColor = tint ?: if (strong) c.glassSurfaceStrong else c.glassSurface
    val borderBrush = Brush.linearGradient(
        colors = listOf(c.glassBorderTop, c.glassBorderBottom)
    )

    val shadowMod = if (elevation > 0.dp && !c.isDark) {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color(0x180F172A),
            spotColor = Color(0x140F172A)
        )
    } else {
        Modifier
    }

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(shadowMod)
            .clip(shape)
            .background(fillColor)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickMod)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Smooth sliding segmented control (used for Customers/Suppliers, Theme mode, Transaction type).
 */
@Composable
fun GlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color? = null,
    activeContentColor: Color? = null
) {
    val c = KhataTheme.colors
    val outerShape = RoundedCornerShape(16.dp)
    val thumbShape = RoundedCornerShape(12.dp)
    val resolvedActiveBg = activeColor ?: if (c.isDark) Color(0x2EFFFFFF) else Color.White
    val resolvedActiveFg = activeContentColor ?: c.inkPrimary

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(outerShape)
            .background(c.glassSurfaceSubtle)
            .border(
                1.dp,
                Brush.linearGradient(listOf(c.glassBorderTop, c.glassBorderBottom)),
                outerShape
            )
            .padding(4.dp)
    ) {
        val segmentCount = options.size.coerceAtLeast(1)
        val segmentWidth = maxWidth / segmentCount
        val thumbOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "seg_offset"
        )
        val thumbBg by animateColorAsState(
            targetValue = resolvedActiveBg,
            label = "seg_color"
        )

        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .then(
                    if (!c.isDark && activeColor == null) {
                        Modifier.shadow(4.dp, thumbShape, ambientColor = Color(0x180F172A), spotColor = Color(0x140F172A))
                    } else Modifier
                )
                .clip(thumbShape)
                .background(thumbBg)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) resolvedActiveFg else c.inkTertiary,
                    label = "seg_text"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(thumbShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Spring-animated primary pill button.
 */
@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = KhataTheme.colors.accent,
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    height: Dp = 50.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) 0.965f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "btn_scale"
    )
    val shape = RoundedCornerShape(16.dp)
    val bg = if (enabled) containerColor else containerColor.copy(alpha = 0.42f)

    Row(
        modifier = modifier
            .height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(
                elevation = if (enabled) 8.dp else 0.dp,
                shape = shape,
                ambientColor = containerColor.copy(alpha = 0.35f),
                spotColor = containerColor.copy(alpha = 0.25f)
            )
            .clip(shape)
            .background(bg)
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = 0.28f),
                shape = shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Floating icon button wrapped in a circular frosted lens.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = KhataTheme.colors.inkPrimary,
    containerTint: Color? = null
) {
    val c = KhataTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerTint ?: c.glassSurface)
            .border(
                1.dp,
                Brush.linearGradient(listOf(c.glassBorderTop, c.glassBorderBottom)),
                CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Floating iOS-style frosted capsule bottom navigation bar.
 */
data class GlassNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun GlassBottomNavBar(
    items: List<GlassNavItem>,
    currentRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = KhataTheme.colors
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(
                    elevation = if (c.isDark) 0.dp else 16.dp,
                    shape = shape,
                    ambientColor = Color(0x260F172A),
                    spotColor = Color(0x220F172A)
                )
                .clip(shape)
                .background(c.glassSurfaceStrong)
                .border(
                    1.dp,
                    Brush.linearGradient(listOf(c.glassBorderTop, c.glassBorderBottom)),
                    shape
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = item.route == currentRoute
                val bg by animateColorAsState(
                    targetValue = if (selected) c.accentSoft else Color.Transparent,
                    label = "nav_bg"
                )
                val tint by animateColorAsState(
                    targetValue = if (selected) c.accent else c.inkTertiary,
                    label = "nav_tint"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .background(bg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(item.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Deterministic softly-tinted circular initials avatar.
 */
@Composable
fun GlassAvatar(
    initials: String,
    seed: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val isDark = KhataTheme.colors.isDark
    val palette = if (isDark) DarkAvatarPalette else LightAvatarPalette
    val idx = abs(seed.hashCode()) % palette.size
    val (bg, fg) = palette[idx]

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.22f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.Bold
            ),
            color = fg,
            maxLines = 1
        )
    }
}

private val LightAvatarPalette = listOf(
    Color(0xFFE0ECFF) to Color(0xFF1D4ED8),
    Color(0xFFDCFCE7) to Color(0xFF047857),
    Color(0xFFFCE7F3) to Color(0xFFBE185D),
    Color(0xFFEDE9FE) to Color(0xFF6D28D9),
    Color(0xFFFEF3C7) to Color(0xFFB45309),
    Color(0xFFCFFAFE) to Color(0xFF0E7490)
)

private val DarkAvatarPalette = listOf(
    Color(0xFF1E3A8A).copy(alpha = 0.55f) to Color(0xFF93C5FD),
    Color(0xFF065F46).copy(alpha = 0.55f) to Color(0xFF6EE7B7),
    Color(0xFF831843).copy(alpha = 0.55f) to Color(0xFFF9A8D4),
    Color(0xFF4C1D95).copy(alpha = 0.55f) to Color(0xFFC4B5FD),
    Color(0xFF78350F).copy(alpha = 0.55f) to Color(0xFFFCD34D),
    Color(0xFF164E63).copy(alpha = 0.55f) to Color(0xFF67E8F9)
)

/**
 * Memory-cached local receipt thumbnail / viewer image loader.
 */
@Composable
fun LocalReceiptImage(
    receiptStorage: ReceiptStorage,
    fileName: String,
    fullSize: Boolean = false,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    var bitmap by remember(fileName, fullSize) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(fileName, fullSize) {
        bitmap = if (fullSize) {
            receiptStorage.loadFullImage(fileName)
        } else {
            receiptStorage.loadThumbnail(fileName)
        }
    }

    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(KhataTheme.colors.neutralBadge),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GlassIcons.Receipt,
                contentDescription = null,
                tint = KhataTheme.colors.inkTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
