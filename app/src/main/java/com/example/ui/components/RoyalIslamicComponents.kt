package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalDarkGreen
import com.example.ui.theme.TajawalFontFamily
import com.example.ui.vfx.LocalRoyalVfxState
import com.example.ui.vfx.RoyalBannerVfxOverlay
import com.example.ui.vfx.RoyalMovingArabesqueOverlay
import com.example.ui.vfx.royal3dPressTilt
import com.example.ui.vfx.royalGoldSweep
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun royalGoldBrush(alpha: Float = 0.72f): Brush = Brush.linearGradient(
    colors = listOf(
        ChampagneGold.copy(alpha = alpha),
        AntiqueGold.copy(alpha = alpha * 0.85f),
        ChampagneGold.copy(alpha = alpha * 0.6f)
    )
)

fun royalEmeraldGradient(): Brush = Brush.verticalGradient(
    colors = listOf(
        RoyalDarkGreen,
        Color(0xFF04251C),
        ObsidianBlack
    )
)

/**
 * Renders subtle 8-point Islamic geometric star lattice overlay using Compose Canvas.
 */
@Composable
fun RoyalGeometricPatternOverlay(
    modifier: Modifier = Modifier,
    color: Color = ChampagneGold,
    alpha: Float = 0.06f,
    cellSizeDp: Dp = 56.dp
) {
    Canvas(modifier = modifier) {
        val step = cellSizeDp.toPx().coerceAtLeast(36f)
        val stroke = Stroke(width = 1.1f)
        val cols = (size.width / step).toInt() + 2
        val rows = (size.height / step).toInt() + 2
        val drawColor = color.copy(alpha = alpha)

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val cx = c * step
                val cy = r * step
                val radius = step * 0.34f
                val path = Path()
                for (i in 0 until 8) {
                    val angle = i * (PI / 4.0)
                    val ptR = if (i % 2 == 0) radius else radius * 0.56f
                    val px = cx + (cos(angle) * ptR).toFloat()
                    val py = cy + (sin(angle) * ptR).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path = path, color = drawColor, style = stroke)
                drawCircle(
                    color = drawColor,
                    radius = radius * 0.14f,
                    center = Offset(cx, cy),
                    style = stroke
                )
            }
        }
    }
}

/**
 * Reusable Royal 3D card framed by a hairline metallic gold border and tactile elevation.
 */
@Composable
fun RoyalGoldFrameCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderAlpha: Float = 0.36f,
    elevation: Dp = 3.dp,
    showPatternOverlay: Boolean = false,
    enablePress3d: Boolean = true,
    enableGoldSweep: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val islamic = LocalIslamicColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val baseModifier = if (onClick != null) {
        modifier
            .royal3dPressTilt(interactionSource = interactionSource, enabled = enablePress3d)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = ChampagneGold.copy(alpha = 0.32f)),
                onClick = onClick
            )
    } else {
        modifier
    }

    Surface(
        modifier = baseModifier,
        shape = shape,
        color = containerColor,
        shadowElevation = elevation,
        tonalElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            brush = royalGoldBrush(alpha = if (islamic.isDark) borderAlpha else borderAlpha * 0.85f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .royalGoldSweep(enabled = enableGoldSweep, alpha = 0.08f, durationMillis = 7200)
        ) {
            // Subtle embossed top inner rim light for 3D depth
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                ChampagneGold.copy(alpha = if (islamic.isDark) 0.22f else 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
            if (showPatternOverlay) {
                RoyalGeometricPatternOverlay(
                    modifier = Modifier.matchParentSize(),
                    color = if (islamic.isDark) ChampagneGold else AntiqueGold,
                    alpha = if (islamic.isDark) 0.045f else 0.035f
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * Renders pre-bundled drawable artwork via Coil AsyncImage with Preview/Inspection fallback.
 */
@Composable
fun RoyalHeroImage(
    @DrawableRes drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (LocalInspectionMode.current) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        AsyncImage(
            model = drawableRes,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}

/**
 * Luxury hero banner combining 3D artwork, royal emerald gradient scrim, geometric sheen, and content overlay.
 */
@Composable
fun RoyalHeroBanner(
    @DrawableRes drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    height: Dp = 176.dp,
    cornerRadius: Dp = 26.dp,
    scrimAlpha: Float = 0.72f,
    enableVfx: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = shape,
        shadowElevation = 8.dp,
        border = BorderStroke(1.2.dp, royalGoldBrush(alpha = 0.62f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .royalGoldSweep(enabled = enableVfx, alpha = 0.11f, durationMillis = 6600)
        ) {
            RoyalHeroImage(
                drawableRes = drawableRes,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBlack.copy(alpha = 0.28f),
                                RoyalDarkGreen.copy(alpha = scrimAlpha * 0.78f),
                                ObsidianBlack.copy(alpha = scrimAlpha.coerceAtMost(0.92f))
                            )
                        )
                    )
            )
            if (enableVfx) {
                RoyalMovingArabesqueOverlay(
                    modifier = Modifier.fillMaxSize(),
                    color = ChampagneGold,
                    alpha = 0.055f,
                    cellSizeDp = 50.dp
                )
                RoyalBannerVfxOverlay(
                    showDust = true,
                    showRays = true,
                    rayIntensity = 0.9f
                )
            } else {
                RoyalGeometricPatternOverlay(
                    modifier = Modifier.fillMaxSize(),
                    color = ChampagneGold,
                    alpha = 0.055f,
                    cellSizeDp = 50.dp
                )
            }
            content()
        }
    }
}

/**
 * Golden circular progress indicator with smooth metallic arc and centered content slot.
 */
@Composable
fun RoyalProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    strokeWidth: Dp = 10.dp,
    trackColor: Color = AntiqueGold.copy(alpha = 0.16f),
    centerContent: @Composable BoxScope.() -> Unit
) {
    val vfx = LocalRoyalVfxState.current
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "نسبة الإنجاز ${(clamped * 100).toInt()} بالمئة"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)

            // Soft golden ambient halo behind active ring
            if (clamped > 0f && vfx.enableAtmosphere) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AntiqueGold.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = this.size.minDimension * 0.56f
                    ),
                    radius = this.size.minDimension * 0.56f,
                    center = center
                )
            }

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (clamped > 0f) {
                val sweep = 360f * clamped
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            ChampagneGold,
                            AntiqueGold,
                            Color(0xFF28B088),
                            ChampagneGold
                        )
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Luminous specular highlight dot on the active tip
                if (vfx.enablePressEffects) {
                    val tipAngleRad = ((-90f + sweep) * PI / 180.0)
                    val ringRadius = (this.size.minDimension - strokePx) / 2f
                    val tipX = center.x + (cos(tipAngleRad) * ringRadius).toFloat()
                    val tipY = center.y + (sin(tipAngleRad) * ringRadius).toFloat()
                    drawCircle(
                        color = ChampagneGold.copy(alpha = 0.42f),
                        radius = strokePx * 0.9f,
                        center = Offset(tipX, tipY)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = strokePx * 0.28f,
                        center = Offset(tipX, tipY)
                    )
                }
            }
        }
        centerContent()
    }
}

@Composable
fun RoyalBadgePill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = AntiqueGold.copy(alpha = 0.18f),
    contentColor: Color = ChampagneGold,
    borderColor: Color = AntiqueGold.copy(alpha = 0.45f),
    enableSheen: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(0.8.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .royalGoldSweep(enabled = enableSheen, alpha = 0.18f, durationMillis = 5400)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = contentColor
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = TajawalFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RoyalSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val islamic = LocalIslamicColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(islamic.gold.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = islamic.goldText
                    )
                }
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = islamic.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = islamic.goldSoft,
                border = BorderStroke(0.8.dp, islamic.goldBorder),
                modifier = Modifier.clickable(onClick = onActionClick)
            ) {
                Text(
                    text = actionLabel,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = islamic.goldText
                )
            }
        }
    }
}
