package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.SoftGold
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Process-scoped session flag ensuring the 5-second welcome splash screen
 * appears strictly once per app launch/session and never re-triggers on
 * internal tab switches, configuration changes, or theme toggles.
 */
object DarbLaunchSplashState {
    const val SPLASH_DURATION_MILLIS: Long = 5_000L

    @Volatile
    var hasCompletedThisSession: Boolean = false
}

/**
 * Full-screen emerald & gold Islamic welcome splash overlay for "درب المسلم".
 * Displays for exactly 5 seconds on app launch with smooth fade-in and fade-out transitions.
 */
@Composable
fun DarbWelcomeSplashOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 120)),
        exit = fadeOut(animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)),
        modifier = modifier
    ) {
        val iconAlpha = remember { Animatable(0f) }
        val iconScale = remember { Animatable(0.88f) }
        val textAlpha = remember { Animatable(0f) }
        val progressFraction = remember { Animatable(0f) }

        LaunchedEffect(Unit) {
            launch {
                iconAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
                )
            }
            launch {
                iconScale.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing)
                )
            }
            launch {
                textAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 900,
                        delayMillis = 220,
                        easing = FastOutSlowInEasing
                    )
                )
            }
            launch {
                progressFraction.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = DarbLaunchSplashState.SPLASH_DURATION_MILLIS.toInt(),
                        easing = LinearEasing
                    )
                )
            }
        }

        val consumeClicks = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF023A2D),
                            Color(0xFF044E3B),
                            Color(0xFF022B21)
                        )
                    )
                )
                .clickable(
                    interactionSource = consumeClicks,
                    indication = null,
                    onClick = {}
                )
                .testTag("darb_welcome_splash_overlay")
        ) {
            // Subtle Islamic 8-point star geometric background lattice
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawIslamicGeometricLattice(
                    lineColor = Color(0xFFD4AF37).copy(alpha = 0.085f),
                    accentColor = Color(0xFFF6DC97).copy(alpha = 0.055f)
                )
            }

            // Soft radial vignette glow behind center branding
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                SoftGold.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            radius = 640f
                        )
                    )
            )

            // Centered Brand Emblem + Calligraphic Title + Welcoming Subtitle
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 32.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top subtle invocation
                Text(
                    text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = AmiriFontFamily,
                        fontSize = 18.sp
                    ),
                    color = Color(0xFFF6DC97).copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .alpha(textAlpha.value)
                )

                // Centerpiece icon, calligraphy title, and subtitle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .alpha(iconAlpha.value)
                            .scale(iconScale.value)
                    ) {
                        // Outer soft golden halo ring
                        Box(
                            modifier = Modifier
                                .size(152.dp)
                                .clip(RoundedCornerShape(38.dp))
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            SoftGold.copy(alpha = 0.28f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        DarbBrandIconEmblem(
                            size = 128.dp,
                            cornerRadius = 30.dp,
                            borderWidth = 2.dp
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    DarbCalligraphyTitle(
                        fontSize = 44.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.alpha(textAlpha.value)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Subtle golden ornamental divider
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.alpha(textAlpha.value)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, SoftGold.copy(alpha = 0.7f))
                                    )
                                )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF6DC97))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(SoftGold.copy(alpha = 0.7f), Color.Transparent)
                                    )
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "رفيقك اليومي للقرآن والذكر والصلاة",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = AmiriFontFamily,
                            fontSize = 20.sp,
                            lineHeight = 30.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF7E7B8),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.alpha(textAlpha.value)
                    )
                }

                // Bottom serene 5-second golden progress bar
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .alpha(textAlpha.value)
                ) {
                    Box(
                        modifier = Modifier
                            .width(148.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = progressFraction.value.coerceIn(0f, 1f))
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFFD69A2D),
                                            Color(0xFFFFF4C7)
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Draws a crisp repeating Islamic 8-point star (Rub el Hizb) & octagonal lattice pattern.
 */
private fun DrawScope.drawIslamicGeometricLattice(
    lineColor: Color,
    accentColor: Color
) {
    val tileSize = 112.dp.toPx()
    val cols = (size.width / tileSize).toInt() + 2
    val rows = (size.height / tileSize).toInt() + 2
    val stroke = Stroke(width = 1.dp.toPx())
    val outerR = tileSize * 0.42f
    val innerR = tileSize * 0.24f

    for (row in -1..rows) {
        for (col in -1..cols) {
            val cx = col * tileSize + if (row % 2 == 0) 0f else tileSize * 0.5f
            val cy = row * tileSize

            // 8-point Islamic star
            val starPath = Path()
            for (i in 0 until 16) {
                val angle = (i * PI / 8.0)
                val r = if (i % 2 == 0) outerR else innerR
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
            }
            starPath.close()
            drawPath(path = starPath, color = lineColor, style = stroke)

            // Subtle inner octagon rosette
            drawCircle(
                color = accentColor,
                radius = innerR * 0.58f,
                center = Offset(cx, cy),
                style = stroke
            )
        }
    }
}
