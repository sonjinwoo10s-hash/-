package com.example.ui.vfx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.LocalIslamicColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Immutable
private data class DustParticleSeed(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val driftAmplitude: Float,
    val phaseRad: Float,
    val baseAlpha: Float,
    val depthLayer: Float
)

@Immutable
private data class StarSeed(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phaseRad: Float,
    val baseAlpha: Float
)

@Immutable
private data class SparkleBurstSeed(
    val angleRad: Float,
    val distanceFactor: Float,
    val radiusDp: Float,
    val isGoldBright: Boolean
)

private val DefaultDustSeeds: List<DustParticleSeed> = run {
    val rng = Random(144809L)
    List(24) {
        DustParticleSeed(
            xFrac = rng.nextFloat(),
            yFrac = rng.nextFloat(),
            radiusDp = 0.9f + rng.nextFloat() * 1.9f,
            speedFactor = 0.45f + rng.nextFloat() * 0.9f,
            driftAmplitude = 0.015f + rng.nextFloat() * 0.032f,
            phaseRad = rng.nextFloat() * (2f * PI.toFloat()),
            baseAlpha = 0.16f + rng.nextFloat() * 0.34f,
            depthLayer = 0.45f + rng.nextFloat() * 0.55f
        )
    }
}

private val DefaultStarSeeds: List<StarSeed> = run {
    val rng = Random(144802L)
    List(22) {
        StarSeed(
            xFrac = rng.nextFloat(),
            yFrac = rng.nextFloat() * 0.42f,
            radiusDp = 0.7f + rng.nextFloat() * 1.2f,
            phaseRad = rng.nextFloat() * (2f * PI.toFloat()),
            baseAlpha = 0.16f + rng.nextFloat() * 0.28f
        )
    }
}

private val DefaultBurstSeeds: List<SparkleBurstSeed> = run {
    val rng = Random(144877L)
    List(18) { idx ->
        val baseAngle = idx * (2f * PI.toFloat() / 18f)
        SparkleBurstSeed(
            angleRad = baseAngle + (rng.nextFloat() - 0.5f) * 0.18f,
            distanceFactor = 0.65f + rng.nextFloat() * 0.45f,
            radiusDp = 1.6f + rng.nextFloat() * 2.2f,
            isGoldBright = idx % 2 == 0
        )
    }
}

/**
 * Prayer-time-aware ambient backdrop combining subtle radial mosque lighting,
 * optional starfield for Fajr/Isha, and gentle crescent glow.
 * Pauses infinite motion automatically when the lifecycle is paused/stopped.
 */
@Composable
fun RoyalAtmosphericBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val islamic = LocalIslamicColors.current
    val vfx = LocalRoyalVfxState.current
    val atmosphere = vfx.atmosphere

    val primaryGlow = if (islamic.isDark) atmosphere.primaryGlowDark else atmosphere.primaryGlowLight
    val secondaryGlow = if (islamic.isDark) atmosphere.secondaryGlowDark else atmosphere.secondaryGlowLight

    val breathePhase = if (vfx.enableAmbientStars || (vfx.enableAtmosphere && vfx.isVfxActive && vfx.settings.decorativeAnimationsEnabled)) {
        val transition = rememberInfiniteTransition(label = "royal_atmosphere_breathe")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathe_phase"
        )
        anim
    } else {
        0.5f
    }

    Box(modifier = modifier) {
        if (vfx.enableAtmosphere) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val pulse = 0.88f + 0.12f * breathePhase
                val alphaFactor = if (islamic.isDark) {
                    atmosphere.baseOverlayAlpha
                } else {
                    atmosphere.baseOverlayAlpha * 0.62f
                }

                // Upper sanctuary glow wash
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = alphaFactor * pulse),
                            primaryGlow.copy(alpha = alphaFactor * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.08f),
                        radius = w.coerceAtLeast(h) * 0.72f
                    ),
                    radius = w.coerceAtLeast(h) * 0.72f,
                    center = Offset(w * 0.5f, h * 0.08f)
                )

                // Soft warm horizon accent glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryGlow.copy(alpha = alphaFactor * 0.55f * pulse),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.82f, h * 0.22f),
                        radius = w * 0.62f
                    ),
                    radius = w * 0.62f,
                    center = Offset(w * 0.82f, h * 0.22f)
                )

                // Subtle night/dawn starfield (never excessive, only top sky zone)
                if (vfx.enableAmbientStars && islamic.isDark) {
                    DefaultStarSeeds.forEach { star ->
                        val twinkle = 0.45f + 0.55f * sin(breathePhase * 2f * PI.toFloat() + star.phaseRad)
                        drawCircle(
                            color = atmosphere.particleTint.copy(alpha = star.baseAlpha * twinkle.coerceIn(0.2f, 1f)),
                            radius = star.radiusDp.dp.toPx(),
                            center = Offset(w * star.xFrac, h * star.yFrac)
                        )
                    }
                }
            }
        }
        content()
    }
}

/**
 * Slow diagonal volumetric golden light shafts designed for hero banners, headers, and Adhan screen.
 */
@Composable
fun RoyalGoldenLightRays(
    modifier: Modifier = Modifier,
    rayColor: Color? = null,
    intensity: Float = 1f
) {
    val vfx = LocalRoyalVfxState.current
    val resolvedColor = rayColor ?: vfx.atmosphere.rayTint
    val alphaScale = vfx.rayAlphaScale * intensity

    if (alphaScale <= 0f) return

    val transition = rememberInfiniteTransition(label = "royal_light_rays")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rays_drift"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sway = sin(phase * 2f * PI.toFloat()) * w * 0.08f
        val shimmer1 = (0.72f + 0.28f * sin(phase * 2f * PI.toFloat())).coerceIn(0.35f, 1f)
        val shimmer2 = (0.68f + 0.32f * cos(phase * 2f * PI.toFloat())).coerceIn(0.35f, 1f)

        val ray1 = Path().apply {
            moveTo(w * 0.06f + sway, 0f)
            lineTo(w * 0.30f + sway, 0f)
            lineTo(w * 0.62f + sway * 0.5f, h)
            lineTo(w * 0.34f + sway * 0.5f, h)
            close()
        }
        drawPath(
            path = ray1,
            brush = Brush.verticalGradient(
                colors = listOf(
                    resolvedColor.copy(alpha = 0.095f * alphaScale * shimmer1),
                    resolvedColor.copy(alpha = 0.045f * alphaScale * shimmer1),
                    Color.Transparent
                )
            )
        )

        val ray2 = Path().apply {
            moveTo(w * 0.54f - sway * 0.6f, 0f)
            lineTo(w * 0.78f - sway * 0.6f, 0f)
            lineTo(w * 0.98f - sway * 0.3f, h)
            lineTo(w * 0.74f - sway * 0.3f, h)
            close()
        }
        drawPath(
            path = ray2,
            brush = Brush.verticalGradient(
                colors = listOf(
                    resolvedColor.copy(alpha = 0.07f * alphaScale * shimmer2),
                    resolvedColor.copy(alpha = 0.025f * alphaScale * shimmer2),
                    Color.Transparent
                )
            )
        )
    }
}

/**
 * Controlled floating golden dust & tiny luminous sparkles.
 * Zero allocations inside Canvas draw pass. Pauses automatically when lifecycle is inactive.
 */
@Composable
fun RoyalGoldenDustParticles(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    maxParticlesOverride: Int? = null
) {
    val vfx = LocalRoyalVfxState.current
    val activeCount = (maxParticlesOverride?.coerceAtMost(vfx.particleCount) ?: vfx.particleCount)
        .coerceIn(0, DefaultDustSeeds.size)
    if (activeCount == 0) return

    val resolvedTint = tint ?: vfx.atmosphere.particleTint
    val transition = rememberInfiniteTransition(label = "royal_dust_particles")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dust_progress"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val twoPi = 2f * PI.toFloat()

        for (i in 0 until activeCount) {
            val seed = DefaultDustSeeds[i]
            val cyFrac = ((seed.yFrac - progress * seed.speedFactor) % 1f + 1f) % 1f
            val cxFrac = (seed.xFrac + sin(progress * twoPi + seed.phaseRad) * seed.driftAmplitude)
                .coerceIn(0.02f, 0.98f)
            val twinkle = (0.45f + 0.55f * sin(progress * twoPi * 2f + seed.phaseRad))
                .coerceIn(0.18f, 1f)
            val edgeFade = when {
                cyFrac < 0.12f -> cyFrac / 0.12f
                cyFrac > 0.88f -> (1f - cyFrac) / 0.12f
                else -> 1f
            }.coerceIn(0f, 1f)

            val alpha = seed.baseAlpha * twinkle * edgeFade
            val px = cxFrac * w
            val py = cyFrac * h
            val rPx = (seed.radiusDp * seed.depthLayer).dp.toPx()

            // Outer soft glow halo for slightly larger luminous particles
            if (seed.radiusDp > 1.7f) {
                drawCircle(
                    color = resolvedTint.copy(alpha = alpha * 0.28f),
                    radius = rPx * 2.6f,
                    center = Offset(px, py)
                )
            }
            drawCircle(
                color = resolvedTint.copy(alpha = alpha),
                radius = rPx,
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Subtle moving illuminated geometric star projection over Royal headers and banners.
 */
@Composable
fun RoyalMovingArabesqueOverlay(
    modifier: Modifier = Modifier,
    color: Color = ChampagneGold,
    alpha: Float = 0.055f,
    cellSizeDp: Dp = 52.dp
) {
    val vfx = LocalRoyalVfxState.current
    val drift = if (vfx.enableMovingPattern) {
        val transition = rememberInfiniteTransition(label = "arabesque_projection")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "arabesque_drift"
        )
        value
    } else {
        0f
    }

    val starPath = remember { Path() }

    Canvas(modifier = modifier) {
        val step = cellSizeDp.toPx().coerceAtLeast(36f)
        val stroke = Stroke(width = 1.05f)
        val offsetX = (drift * step) % step
        val offsetY = (drift * step * 0.35f) % step
        val cols = (size.width / step).toInt() + 3
        val rows = (size.height / step).toInt() + 3
        val pulseAlpha = if (vfx.enableMovingPattern) {
            alpha * (0.8f + 0.35f * sin(drift * 2f * PI.toFloat()))
        } else {
            alpha
        }
        val drawColor = color.copy(alpha = pulseAlpha.coerceIn(0.01f, 0.16f))

        for (r in -1 until rows) {
            for (c in -1 until cols) {
                val cx = c * step + offsetX
                val cy = r * step + offsetY
                val radius = step * 0.33f
                starPath.reset()
                for (i in 0 until 8) {
                    val angle = i * (PI / 4.0)
                    val ptR = if (i % 2 == 0) radius else radius * 0.56f
                    val px = cx + (cos(angle) * ptR).toFloat()
                    val py = cy + (sin(angle) * ptR).toFloat()
                    if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                }
                starPath.close()
                drawPath(path = starPath, color = drawColor, style = stroke)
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
 * Soft pulsing golden radial halo for crescent emblems, sanctuary icons, or lanterns.
 */
@Composable
fun RoyalCrescentGlow(
    modifier: Modifier = Modifier,
    glowColor: Color = ChampagneGold,
    maxAlpha: Float = 0.28f
) {
    val vfx = LocalRoyalVfxState.current
    val pulse = if (vfx.enableLightRays) {
        val transition = rememberInfiniteTransition(label = "crescent_glow")
        val anim by transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "crescent_pulse"
        )
        anim
    } else {
        0.82f
    }

    Canvas(modifier = modifier) {
        val radius = size.minDimension * 0.5f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = maxAlpha * pulse),
                    AntiqueGold.copy(alpha = maxAlpha * 0.38f * pulse),
                    Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}

/**
 * Adds a refined diagonal metallic gold sheen sweeping gently across surfaces/banners.
 * Automatically disabled when lifecycle is paused or VFX mode is OFF.
 */
fun Modifier.royalGoldSweep(
    enabled: Boolean = true,
    sweepColor: Color = ChampagneGold,
    alpha: Float = 0.13f,
    durationMillis: Int = 5800
): Modifier = composed {
    val vfx = LocalRoyalVfxState.current
    if (!enabled || !vfx.enableSweep) return@composed this

    val transition = rememberInfiniteTransition(label = "royal_gold_sweep")
    val progress by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_progress"
    )

    val effectiveAlpha = if (vfx.settings.level == RoyalVfxLevel.REDUCED) alpha * 0.6f else alpha

    drawWithContent {
        drawContent()
        if (progress in -0.25f..1.25f) {
            val w = size.width
            val h = size.height
            val startX = w * progress
            val band = (w * 0.28f).coerceAtLeast(48f)
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        sweepColor.copy(alpha = effectiveAlpha),
                        Color.Transparent
                    ),
                    start = Offset(startX - band, 0f),
                    end = Offset(startX + band, h)
                ),
                blendMode = BlendMode.SrcAtop
            )
        }
    }
}

/**
 * Subtle tactile 3D press scale + slight elevation tilt using spring physics.
 * Respects reduced/off VFX preferences.
 */
fun Modifier.royal3dPressTilt(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.978f,
    pressedTiltDeg: Float = 1.8f
): Modifier = composed {
    val vfx = LocalRoyalVfxState.current
    if (!enabled || !vfx.enablePressEffects) return@composed this

    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "royal_press_scale"
    )
    val tiltX by animateFloatAsState(
        targetValue = if (isPressed) pressedTiltDeg else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "royal_press_tilt"
    )

    graphicsLayer {
        scaleX = scale
        scaleY = scale
        rotationX = tiltX
        cameraDistance = 12f * density
    }
}

/**
 * Refined one-shot golden milestone celebration ring & gentle rising luminous sparkles.
 * Trigger by incrementing [triggerKey] (> 0). Stops cleanly after ~1.25s with zero clutter.
 */
@Composable
fun RoyalCelebrationBurst(
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    val vfx = LocalRoyalVfxState.current
    if (triggerKey <= 0 || !vfx.enablePressEffects) return

    val progress = remember { Animatable(0f) }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
        )
    }

    val p = progress.value
    if (p <= 0f || p >= 1f) return

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension * 0.48f
        val fade = (1f - p).coerceIn(0f, 1f)

        // Expanding golden halo ring
        drawCircle(
            color = ChampagneGold.copy(alpha = fade * 0.55f),
            radius = maxR * (0.22f + 0.72f * p),
            center = Offset(cx, cy),
            style = Stroke(width = (3.dp.toPx() * fade).coerceAtLeast(0.8f), cap = StrokeCap.Round)
        )

        // Second inner subtle ring
        drawCircle(
            color = AntiqueGold.copy(alpha = fade * 0.32f),
            radius = maxR * (0.12f + 0.54f * p),
            center = Offset(cx, cy),
            style = Stroke(width = (1.6.dp.toPx() * fade).coerceAtLeast(0.5f))
        )

        // Delicate luminous sparkles radiating outward
        val sparkleCount = if (vfx.settings.level == RoyalVfxLevel.REDUCED) 8 else DefaultBurstSeeds.size
        for (i in 0 until sparkleCount) {
            val seed = DefaultBurstSeeds[i]
            val dist = maxR * seed.distanceFactor * (0.18f + 0.85f * p)
            val sx = cx + cos(seed.angleRad) * dist
            val sy = cy + sin(seed.angleRad) * dist - (18.dp.toPx() * p)
            val tint = if (seed.isGoldBright) ChampagneGold else AntiqueGold
            drawCircle(
                color = tint.copy(alpha = fade * 0.85f),
                radius = (seed.radiusDp * (0.6f + 0.5f * fade)).dp.toPx(),
                center = Offset(sx, sy)
            )
        }
    }
}

/**
 * Convenience container to overlay subtle golden light rays + floating dust inside any banner.
 */
@Composable
fun BoxScope.RoyalBannerVfxOverlay(
    showDust: Boolean = true,
    showRays: Boolean = true,
    rayIntensity: Float = 0.85f
) {
    if (showRays) {
        RoyalGoldenLightRays(
            modifier = Modifier.matchParentSize(),
            intensity = rayIntensity
        )
    }
    if (showDust) {
        RoyalGoldenDustParticles(
            modifier = Modifier.matchParentSize()
        )
    }
}
