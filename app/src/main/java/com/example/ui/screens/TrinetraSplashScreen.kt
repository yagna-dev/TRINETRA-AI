package com.example.ui.screens

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import com.example.ui.theme.EarthAtmoHalo
import com.example.ui.theme.EarthDesertTan
import com.example.ui.theme.EarthIceWhite
import com.example.ui.theme.EarthLandBright
import com.example.ui.theme.EarthLandDark
import com.example.ui.theme.EarthOceanDeep
import com.example.ui.theme.EarthOceanLight
import com.example.ui.theme.EarthOceanMid
import com.example.ui.theme.EarthShadowDeep
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.SplashCyan
import com.example.ui.theme.SplashCyanSoft
import com.example.ui.theme.SplashEmerald
import com.example.ui.theme.SplashEmeraldSoft
import com.example.ui.theme.SplashIndigo
import com.example.ui.theme.SplashScleraCore
import com.example.ui.theme.SplashScleraEdge
import com.example.ui.theme.SplashSpace
import com.example.ui.theme.SplashTextMuted
import com.example.ui.theme.SplashTextPrimary
import com.example.ui.theme.SplashViolet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Main timeline plays for 4.7s; MainActivity crossfades cleanly during 4.7s–5.0s (300ms).
 */
private const val TIMELINE_DURATION_MS = 4700
private const val TOTAL_TIMELINE_SEC = 4.7f

private data class StarPoint(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val twinklePhase: Float,
    val tint: Color
)

private data class GeoPoint(val lon: Float, val lat: Float)

private data class ContinentPatch(
    val centerLon: Float,
    val points: List<GeoPoint>,
    val color: Color,
    val highlightColor: Color,
    val alpha: Float = 1f
)

private data class CloudWisp(
    val lon: Float,
    val lat: Float,
    val widthDeg: Float,
    val heightDeg: Float,
    val alpha: Float
)

private data class OrbitSample(
    val pos: Offset,
    val sinAngle: Float,
    val depth: Float // 0 = far behind globe, 1 = close in front
)

/**
 * Stylized real-world landmasses split by longitude region so orthographic projection
 * stays smooth with zero horizon wraparound glitches. Centered on India / Eurasia / Africa
 * at lock-on (~74°E).
 */
private val WORLD_CONTINENTS: List<ContinentPatch> = listOf(
    // North America
    ContinentPatch(
        centerLon = -102f,
        color = EarthLandDark,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(-162f, 62f), GeoPoint(-135f, 69f), GeoPoint(-98f, 69f),
            GeoPoint(-76f, 62f), GeoPoint(-60f, 47f), GeoPoint(-75f, 36f),
            GeoPoint(-82f, 26f), GeoPoint(-94f, 21f), GeoPoint(-87f, 14f),
            GeoPoint(-82f, 9f), GeoPoint(-93f, 15f), GeoPoint(-106f, 22f),
            GeoPoint(-114f, 31f), GeoPoint(-124f, 39f), GeoPoint(-128f, 52f),
            GeoPoint(-146f, 60f)
        )
    ),
    // North America desert accent
    ContinentPatch(
        centerLon = -109f,
        color = EarthDesertTan,
        highlightColor = EarthDesertTan,
        alpha = 0.65f,
        points = listOf(
            GeoPoint(-116f, 37f), GeoPoint(-104f, 37f), GeoPoint(-102f, 27f),
            GeoPoint(-110f, 25f), GeoPoint(-115f, 31f)
        )
    ),
    // Greenland
    ContinentPatch(
        centerLon = -42f,
        color = EarthIceWhite,
        highlightColor = EarthIceWhite,
        alpha = 0.85f,
        points = listOf(
            GeoPoint(-54f, 72f), GeoPoint(-32f, 80f), GeoPoint(-20f, 74f),
            GeoPoint(-36f, 61f), GeoPoint(-50f, 63f)
        )
    ),
    // South America
    ContinentPatch(
        centerLon = -60f,
        color = EarthLandDark,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(-78f, 10f), GeoPoint(-62f, 9f), GeoPoint(-48f, 1f),
            GeoPoint(-36f, -7f), GeoPoint(-39f, -18f), GeoPoint(-49f, -29f),
            GeoPoint(-58f, -38f), GeoPoint(-66f, -52f), GeoPoint(-73f, -49f),
            GeoPoint(-74f, -32f), GeoPoint(-71f, -17f), GeoPoint(-80f, -4f)
        )
    ),
    // Europe
    ContinentPatch(
        centerLon = 15f,
        color = EarthLandDark,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(-9f, 37f), GeoPoint(-9f, 43f), GeoPoint(2f, 51f),
            GeoPoint(10f, 58f), GeoPoint(14f, 66f), GeoPoint(30f, 68f),
            GeoPoint(42f, 62f), GeoPoint(40f, 46f), GeoPoint(29f, 41f),
            GeoPoint(20f, 40f), GeoPoint(14f, 45f), GeoPoint(4f, 43f),
            GeoPoint(-5f, 36f)
        )
    ),
    // Africa
    ContinentPatch(
        centerLon = 18f,
        color = EarthLandDark,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(-16f, 15f), GeoPoint(-10f, 32f), GeoPoint(9f, 36f),
            GeoPoint(32f, 31f), GeoPoint(43f, 12f), GeoPoint(50f, 8f),
            GeoPoint(41f, -6f), GeoPoint(36f, -22f), GeoPoint(27f, -33f),
            GeoPoint(18f, -34f), GeoPoint(12f, -17f), GeoPoint(8f, 3f),
            GeoPoint(-3f, 5f), GeoPoint(-14f, 9f)
        )
    ),
    // Sahara Desert accent
    ContinentPatch(
        centerLon = 13f,
        color = EarthDesertTan,
        highlightColor = EarthDesertTan,
        alpha = 0.74f,
        points = listOf(
            GeoPoint(-12f, 20f), GeoPoint(-4f, 30f), GeoPoint(16f, 31f),
            GeoPoint(31f, 28f), GeoPoint(35f, 18f), GeoPoint(18f, 15f),
            GeoPoint(-2f, 16f)
        )
    ),
    // Madagascar
    ContinentPatch(
        centerLon = 46f,
        color = EarthLandDark,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(49f, -13f), GeoPoint(49f, -20f), GeoPoint(45f, -25f),
            GeoPoint(43f, -19f), GeoPoint(46f, -14f)
        )
    ),
    // Arabian Peninsula & Middle East
    ContinentPatch(
        centerLon = 48f,
        color = EarthDesertTan,
        highlightColor = EarthDesertTan,
        alpha = 0.78f,
        points = listOf(
            GeoPoint(34f, 32f), GeoPoint(48f, 34f), GeoPoint(59f, 24f),
            GeoPoint(52f, 15f), GeoPoint(44f, 13f), GeoPoint(37f, 22f)
        )
    ),
    // India & Central/South Asia (hero centerpiece)
    ContinentPatch(
        centerLon = 76f,
        color = EarthLandDark,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(48f, 36f), GeoPoint(56f, 54f), GeoPoint(82f, 56f),
            GeoPoint(96f, 44f), GeoPoint(97f, 22f), GeoPoint(92f, 20f),
            GeoPoint(85f, 21f), GeoPoint(80f, 12f), GeoPoint(77f, 8f),
            GeoPoint(73f, 15f), GeoPoint(69f, 23f), GeoPoint(60f, 25f),
            GeoPoint(50f, 32f)
        )
    ),
    // Sri Lanka accent
    ContinentPatch(
        centerLon = 81f,
        color = EarthLandBright,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(80f, 9f), GeoPoint(82f, 7f), GeoPoint(81f, 6f), GeoPoint(79.5f, 7.5f)
        )
    ),
    // East Asia / China / Siberia
    ContinentPatch(
        centerLon = 112f,
        color = EarthLandDark,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(84f, 56f), GeoPoint(116f, 64f), GeoPoint(144f, 60f),
            GeoPoint(140f, 46f), GeoPoint(129f, 36f), GeoPoint(121f, 30f),
            GeoPoint(114f, 21f), GeoPoint(104f, 10f), GeoPoint(98f, 14f),
            GeoPoint(95f, 28f), GeoPoint(90f, 40f), GeoPoint(82f, 49f)
        )
    ),
    // Indonesia / Maritime SE Asia
    ContinentPatch(
        centerLon = 114f,
        color = EarthLandBright,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(97f, 4f), GeoPoint(106f, -6f), GeoPoint(117f, -7f),
            GeoPoint(119f, 2f), GeoPoint(110f, 3f), GeoPoint(102f, -1f)
        )
    ),
    // Japan accent
    ContinentPatch(
        centerLon = 138f,
        color = EarthLandBright,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(131f, 32f), GeoPoint(137f, 36f), GeoPoint(142f, 42f),
            GeoPoint(140f, 43f), GeoPoint(135f, 36f), GeoPoint(130f, 33f)
        )
    ),
    // Australia
    ContinentPatch(
        centerLon = 134f,
        color = EarthLandDark,
        highlightColor = EarthLandBright,
        points = listOf(
            GeoPoint(114f, -22f), GeoPoint(126f, -14f), GeoPoint(138f, -12f),
            GeoPoint(146f, -18f), GeoPoint(153f, -27f), GeoPoint(149f, -37f),
            GeoPoint(138f, -36f), GeoPoint(128f, -32f), GeoPoint(115f, -34f),
            GeoPoint(113f, -28f)
        )
    ),
    // Australian Outback desert tan accent
    ContinentPatch(
        centerLon = 133f,
        color = EarthDesertTan,
        highlightColor = EarthDesertTan,
        alpha = 0.72f,
        points = listOf(
            GeoPoint(121f, -22f), GeoPoint(134f, -20f), GeoPoint(142f, -24f),
            GeoPoint(140f, -31f), GeoPoint(124f, -30f)
        )
    )
)

private val CLOUD_WISPS: List<CloudWisp> = listOf(
    CloudWisp(lon = -140f, lat = 35f, widthDeg = 42f, heightDeg = 10f, alpha = 0.34f),
    CloudWisp(lon = -75f, lat = 18f, widthDeg = 36f, heightDeg = 8f, alpha = 0.28f),
    CloudWisp(lon = -30f, lat = 48f, widthDeg = 44f, heightDeg = 11f, alpha = 0.36f),
    CloudWisp(lon = 5f, lat = 12f, widthDeg = 32f, heightDeg = 8f, alpha = 0.26f),
    CloudWisp(lon = 42f, lat = -15f, widthDeg = 38f, heightDeg = 9f, alpha = 0.32f),
    CloudWisp(lon = 74f, lat = 26f, widthDeg = 30f, heightDeg = 7f, alpha = 0.28f),
    CloudWisp(lon = 96f, lat = 6f, widthDeg = 40f, heightDeg = 9f, alpha = 0.32f),
    CloudWisp(lon = 122f, lat = 42f, widthDeg = 46f, heightDeg = 10f, alpha = 0.34f),
    CloudWisp(lon = 152f, lat = -22f, widthDeg = 38f, heightDeg = 9f, alpha = 0.28f),
    CloudWisp(lon = -10f, lat = -36f, widthDeg = 48f, heightDeg = 10f, alpha = 0.30f),
    CloudWisp(lon = 82f, lat = -42f, widthDeg = 44f, heightDeg = 9f, alpha = 0.26f),
    CloudWisp(lon = 168f, lat = 22f, widthDeg = 36f, heightDeg = 8f, alpha = 0.25f)
)

/**
 * Computes the eye's rapid multi-axis orbital position at normalized scan progress [u] in [0, 1].
 * Sweeps horizontally first, then transitions smoothly into two crisp diagonal sweeps around
 * the static centered Earth — covering every angle like a real-time high-speed scanner.
 */
private fun sampleHighSpeedOrbit(
    u: Float,
    center: Offset,
    orbitRx: Float,
    orbitRy: Float
): OrbitSample {
    val clamped = u.coerceIn(0f, 1f)
    // 3 full rapid revolutions during the 2.2s scan window (0.8s – 3.0s)
    val totalAngle = (clamped * 3.0 * 2.0 * PI) - (PI * 0.15)

    // Smoothly sweep orbital plane tilt: horizontal (~0°) -> diagonal (+38°) -> counter-diagonal (-38°)
    val tiltDeg = when {
        clamped < 0.34f -> lerpFloat(-3f, 2f, clamped / 0.34f)
        clamped < 0.67f -> lerpFloat(2f, 38f, easeInOutCubic((clamped - 0.34f) / 0.33f))
        else -> lerpFloat(38f, -38f, easeInOutCubic((clamped - 0.67f) / 0.33f))
    }
    val tiltRad = tiltDeg * (PI / 180.0)

    val cosA = cos(totalAngle).toFloat()
    val sinA = sin(totalAngle).toFloat()
    val lx = cosA * orbitRx
    val ly = sinA * orbitRy

    val cosT = cos(tiltRad).toFloat()
    val sinT = sin(tiltRad).toFloat()
    val rx = lx * cosT - ly * sinT
    val ry = lx * sinT + ly * cosT

    return OrbitSample(
        pos = Offset(center.x + rx, center.y + ry),
        sinAngle = sinA,
        depth = (sinA + 1f) * 0.5f
    )
}

/**
 * 5-second splash screen with a static centered real-color Earth, high-speed multi-angle
 * Trinetra Eye orbital scanning with cyan motion trail + pulsing scan beam, emerald pulse wave
 * lock-on, and glowing green check ring SAFE reveal.
 * Runs as a non-blocking overlay so WorkManager, Auth, Firestore sync, and EmailJS continue
 * initializing immediately underneath.
 */
@Composable
fun TrinetraSplashScreen(
    showSkipButton: Boolean,
    onFinished: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Keep status and navigation bar icons crisp light against deep space (#05070D).
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            val previousLightStatus = controller?.isAppearanceLightStatusBars
            val previousLightNav = controller?.isAppearanceLightNavigationBars
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
            onDispose {
                if (previousLightStatus != null) {
                    controller.isAppearanceLightStatusBars = previousLightStatus
                }
                if (previousLightNav != null) {
                    controller.isAppearanceLightNavigationBars = previousLightNav
                }
            }
        }
    }

    val masterProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        masterProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = TIMELINE_DURATION_MS,
                easing = LinearEasing
            )
        )
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "space_twinkle")
    val twinkleTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "twinkle_phase"
    )

    // Deterministic starfield generated once so stars never jitter across recompositions.
    val stars = remember {
        val rng = Random(20261224L)
        List(80) {
            val tintPick = rng.nextFloat()
            val color = when {
                tintPick < 0.22f -> SplashCyanSoft
                tintPick < 0.34f -> SplashViolet
                else -> SplashTextPrimary
            }
            StarPoint(
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat(),
                radiusDp = 0.65f + rng.nextFloat() * 1.4f,
                baseAlpha = 0.22f + rng.nextFloat() * 0.56f,
                twinklePhase = rng.nextFloat() * (2f * PI).toFloat(),
                tint = color
            )
        }
    }

    val elapsedSec = masterProgress.value * TOTAL_TIMELINE_SEC

    // Phase 1: 0.0s – 0.8s — Gentle center reveal of static realistic Earth
    val earthFadeIn = easeOutCubic(segment(elapsedSec, 0.0f, 0.55f))
    val earthEntranceScale = 0.84f + easeOutQuart(segment(elapsedSec, 0.0f, 0.8f)) * 0.16f

    // Continuous calm rotation landing squarely on India / Eurasia / Africa (~74°E)
    val earthSpinLonDeg = -86f + easeOutCubic(segment(elapsedSec, 0.0f, 3.8f)) * 160f +
        segment(elapsedSec, 3.8f, 4.7f) * 8f
    val cloudDriftLonDeg = earthSpinLonDeg + elapsedSec * 14f

    // Phase 2: 0.8s – 3.0s — Fast-moving Trinetra Eye multi-angle orbital scan
    val scanActiveAlpha = easeOutCubic(segment(elapsedSec, 0.72f, 0.90f))
    val scanProgress = segment(elapsedSec, 0.8f, 3.0f)

    // Phase 3: 3.0s – 3.8s — Crisp snap lock-on above Earth + fast emerald pulse wave wash
    val snapLockProgress = easeOutExpo(segment(elapsedSec, 3.00f, 3.28f))
    val emeraldWaveProgress = segment(elapsedSec, 3.06f, 3.74f)
    val verifyMix = easeOutCubic(segment(elapsedSec, 3.12f, 3.72f))
    val lockPulseRaw = segment(elapsedSec, 3.12f, 3.68f)
    val eyeLockPulse = if (lockPulseRaw in 0f..1f) {
        1f + sin(lockPulseRaw * PI).toFloat() * 0.24f
    } else {
        1f
    }

    // Phase 4: 3.8s – 4.7s — Glowing green check ring around globe + bold SAFE reveal
    val checkRingProgress = easeOutCubic(segment(elapsedSec, 3.72f, 4.18f))
    val checkMarkProgress = easeOutQuart(segment(elapsedSec, 3.88f, 4.30f))
    val safeDimOverlay = easeOutCubic(segment(elapsedSec, 3.76f, 4.14f))
    val safeTitleProgress = easeOutCubic(segment(elapsedSec, 3.88f, 4.34f))
    val safeSubtitleProgress = easeOutCubic(segment(elapsedSec, 4.06f, 4.52f))

    val haloColor = lerp(EarthAtmoHalo, SplashEmerald, verifyMix * 0.85f)
    val eyePrimaryColor = lerp(SplashCyan, SplashEmerald, verifyMix)

    // Pulsing scan beam rhythm during 0.8s – 3.0s
    val beamPulse = 0.72f + 0.28f * sin(elapsedSec * 22f)

    // Pre-allocated reusable paths
    val globeClipPath = remember { Path() }
    val polyPath = remember { Path() }
    val eyePath = remember { Path() }
    val upperLidPath = remember { Path() }
    val lowerLidPath = remember { Path() }
    val checkPath = remember { Path() }
    val checkPartialPath = remember { Path() }
    val checkMeasure = remember { PathMeasure() }
    val ringPath = remember { Path() }
    val ringPartialPath = remember { Path() }
    val ringMeasure = remember { PathMeasure() }

    val logoDescription = stringResource(R.string.splash_logo_content_desc)
    val safeTitle = stringResource(R.string.splash_safe_title)
    val safeSubtitle = stringResource(R.string.splash_safe_subtitle)
    val skipLabel = stringResource(R.string.splash_skip)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SplashSpace)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {} // Consume taps while splash is visible.
            )
            .testTag("trinetra_splash_screen")
    ) {
        // Layer 1: Calm deep space starfield
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        haloColor.copy(alpha = 0.09f + earthFadeIn * 0.05f),
                        SplashIndigo.copy(alpha = 0.05f),
                        SplashSpace
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.45f),
                    radius = size.maxDimension * 0.62f
                )
            )

            for (star in stars) {
                val twinkle = 0.55f + 0.45f * sin(twinkleTime + star.twinklePhase)
                val alpha = (star.baseAlpha * twinkle).coerceIn(0.08f, 0.90f)
                drawCircle(
                    color = star.tint.copy(alpha = alpha),
                    radius = star.radiusDp.dp.toPx(),
                    center = Offset(star.xFraction * size.width, star.yFraction * size.height)
                )
            }
        }

        // Layer 2: Static Centered Earth + Fast Multi-Angle Eye Scanner + SAFE Reveal
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(4.2f)
                    .semantics { contentDescription = logoDescription }
                    .testTag("splash_orbital_canvas"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Static dead-center Earth anchor (no chase camera panning)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.50f
                    val center = Offset(cx, cy)
                    val baseGlobeRadius = size.minDimension * 0.275f
                    val globeRadius = baseGlobeRadius * earthEntranceScale

                    val orbitRx = baseGlobeRadius * 1.48f
                    val orbitRy = baseGlobeRadius * 0.46f

                    val orbitSample = sampleHighSpeedOrbit(
                        u = scanProgress,
                        center = center,
                        orbitRx = orbitRx,
                        orbitRy = orbitRy
                    )

                    val lockedEyePos = Offset(cx, cy - baseGlobeRadius - 42.dp.toPx())
                    val eyePos = lerpOffset(orbitSample.pos, lockedEyePos, snapLockProgress)

                    val orbitEyeScale = 0.68f + orbitSample.depth * 0.52f
                    val eyeScale = lerpFloat(orbitEyeScale, 1.18f, snapLockProgress) * eyeLockPulse
                    val orbitEyeAlpha = (0.56f + orbitSample.depth * 0.44f) * scanActiveAlpha
                    val eyeAlpha = lerpFloat(orbitEyeAlpha, 1f, snapLockProgress)
                    val isBehindGlobe = snapLockProgress < 0.05f && orbitSample.sinAngle < 0f

                    // Faint ghosted orbital guide planes that illuminate as each sweep occurs
                    if (scanActiveAlpha > 0f && verifyMix < 0.96f) {
                        val guideFade = (1f - verifyMix) * scanActiveAlpha
                        drawGhostOrbitRing(center, orbitRx, orbitRy, 0f, guideFade * 0.22f)
                        if (scanProgress > 0.34f) {
                            drawGhostOrbitRing(center, orbitRx, orbitRy, 38f, guideFade * 0.16f)
                        }
                        if (scanProgress > 0.67f) {
                            drawGhostOrbitRing(center, orbitRx, orbitRy, -38f, guideFade * 0.16f)
                        }
                    }

                    // 1. Atmospheric halo around static centered Earth (#4FC3F7 -> emerald on verify)
                    if (earthFadeIn > 0f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    haloColor.copy(alpha = 0.36f * earthFadeIn),
                                    haloColor.copy(alpha = 0.15f * earthFadeIn),
                                    EarthOceanDeep.copy(alpha = 0.07f * earthFadeIn),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = globeRadius * 1.42f
                            ),
                            radius = globeRadius * 1.42f,
                            center = center
                        )
                    }

                    // 2. Back half of sleek cyan motion trail (behind the Earth)
                    if (scanProgress > 0.005f && snapLockProgress < 0.65f) {
                        val trailFade = (1f - snapLockProgress / 0.65f) * scanActiveAlpha
                        drawParametricMotionTrail(
                            currentU = scanProgress,
                            center = center,
                            orbitRx = orbitRx,
                            orbitRy = orbitRy,
                            drawBackLayer = true,
                            color = SplashCyan,
                            alpha = trailFade
                        )
                    }

                    // 3. Eye + scan beam when orbiting BEHIND the Earth globe
                    if (isBehindGlobe && scanActiveAlpha > 0.02f) {
                        drawPulsingScanBeam(
                            eyePos = eyePos,
                            globeCenter = center,
                            globeRadius = globeRadius,
                            color = SplashCyan,
                            alpha = eyeAlpha * 0.35f * beamPulse,
                            isFront = false
                        )
                        drawTrinetraDroneEye(
                            center = eyePos,
                            halfW = 22.dp.toPx() * eyeScale,
                            halfH = 11.5.dp.toPx() * eyeScale,
                            primaryColor = eyePrimaryColor,
                            accentColor = SplashViolet,
                            alpha = eyeAlpha,
                            irisRotationDeg = elapsedSec * 140f,
                            eyePath = eyePath,
                            upperLidPath = upperLidPath,
                            lowerLidPath = lowerLidPath
                        )
                    }

                    // 4. Static Centered Realistic Earth (Oceans, Continents, Deserts, Clouds, 3D Shading,
                    //    plus Emerald Pulse Wave wash when locked on!)
                    if (earthFadeIn > 0f) {
                        val showFrontImpact = !isBehindGlobe &&
                            scanActiveAlpha > 0.05f &&
                            snapLockProgress < 0.3f
                        drawRealisticEarth(
                            center = center,
                            radius = globeRadius,
                            centerLonDeg = earthSpinLonDeg,
                            cloudLonDeg = cloudDriftLonDeg,
                            alpha = earthFadeIn,
                            haloColor = haloColor,
                            globeClipPath = globeClipPath,
                            polyPath = polyPath,
                            scanImpactPos = if (showFrontImpact) {
                                lerpOffset(orbitSample.pos, center, 0.56f)
                            } else {
                                null
                            },
                            scanImpactAlpha = scanActiveAlpha * (1f - snapLockProgress / 0.3f) * beamPulse,
                            emeraldWaveProgress = emeraldWaveProgress,
                            verifyDimOverlay = safeDimOverlay * 0.36f
                        )
                    }

                    // 5. Fast expanding emerald shockwave ring out through the atmosphere (3.06s – 3.74s)
                    if (emeraldWaveProgress > 0f && emeraldWaveProgress < 1f) {
                        val easedWave = easeOutCubic(emeraldWaveProgress)
                        val waveRadius = globeRadius * (0.98f + easedWave * 0.68f)
                        drawCircle(
                            color = SplashEmerald.copy(alpha = (1f - easedWave) * 0.85f),
                            radius = waveRadius,
                            center = center,
                            style = Stroke(width = (4.2f * (1f - easedWave * 0.5f)).dp.toPx())
                        )
                        drawCircle(
                            color = SplashEmeraldSoft.copy(alpha = (1f - easedWave) * 0.36f),
                            radius = waveRadius * 0.92f,
                            center = center,
                            style = Stroke(width = 10.dp.toPx())
                        )
                    }

                    // 6. Front half of sleek cyan motion trail (in front of the Earth)
                    if (scanProgress > 0.005f && snapLockProgress < 0.65f) {
                        val trailFade = (1f - snapLockProgress / 0.65f) * scanActiveAlpha
                        drawParametricMotionTrail(
                            currentU = scanProgress,
                            center = center,
                            orbitRx = orbitRx,
                            orbitRy = orbitRy,
                            drawBackLayer = false,
                            color = SplashCyan,
                            alpha = trailFade
                        )
                    }

                    // 7. Eye + pulsing scan beam when orbiting IN FRONT of the Earth or snapped locked-on
                    if (!isBehindGlobe && scanActiveAlpha > 0.02f) {
                        if (snapLockProgress < 0.32f) {
                            val beamFade = (1f - snapLockProgress / 0.32f) * scanActiveAlpha
                            drawPulsingScanBeam(
                                eyePos = eyePos,
                                globeCenter = center,
                                globeRadius = globeRadius,
                                color = SplashCyan,
                                alpha = beamFade * 0.82f * beamPulse,
                                isFront = true
                            )
                        }

                        // Crisp top-down emerald lock-on beam onto the Earth's atmosphere
                        if (snapLockProgress > 0.25f && checkRingProgress < 0.95f) {
                            val lockBeamAlpha = sin(segment(elapsedSec, 3.05f, 3.80f) * PI).toFloat()
                            drawLine(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        SplashEmeraldSoft.copy(alpha = 0.92f * lockBeamAlpha),
                                        SplashEmerald.copy(alpha = 0.42f * lockBeamAlpha),
                                        Color.Transparent
                                    ),
                                    startY = eyePos.y + 8.dp.toPx(),
                                    endY = cy
                                ),
                                start = Offset(eyePos.x, eyePos.y + 8.dp.toPx()),
                                end = Offset(cx, cy),
                                strokeWidth = 3.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // Snap lock-on pulse ring around the eye
                        if (lockPulseRaw > 0f && lockPulseRaw < 1f) {
                            val p = easeOutCubic(lockPulseRaw)
                            drawCircle(
                                color = SplashEmeraldSoft.copy(alpha = (1f - p) * 0.78f),
                                radius = 20.dp.toPx() + p * 52.dp.toPx(),
                                center = eyePos,
                                style = Stroke(width = (2.6f * (1f - p * 0.5f)).dp.toPx())
                            )
                        }

                        drawTrinetraDroneEye(
                            center = eyePos,
                            halfW = 24.dp.toPx() * eyeScale,
                            halfH = 12.5.dp.toPx() * eyeScale,
                            primaryColor = eyePrimaryColor,
                            accentColor = if (verifyMix > 0.45f) SplashEmeraldSoft else SplashViolet,
                            alpha = eyeAlpha,
                            irisRotationDeg = elapsedSec * 140f + snapLockProgress * 40f,
                            eyePath = eyePath,
                            upperLidPath = upperLidPath,
                            lowerLidPath = lowerLidPath
                        )
                    }

                    // 8. Phase 4: Glowing Emerald Check Ring AROUND the Earth Globe (3.8s – 4.7s)
                    if (checkRingProgress > 0f) {
                        val ringRadius = baseGlobeRadius * 1.13f
                        val ringRect = Rect(
                            left = cx - ringRadius,
                            top = cy - ringRadius,
                            right = cx + ringRadius,
                            bottom = cy + ringRadius
                        )
                        ringPath.reset()
                        ringPath.addArc(ringRect, -90f, 360f)
                        ringPartialPath.reset()
                        ringMeasure.setPath(ringPath, false)
                        ringMeasure.getSegment(
                            0f,
                            ringMeasure.length * checkRingProgress,
                            ringPartialPath,
                            true
                        )

                        drawPath(
                            path = ringPartialPath,
                            color = SplashEmerald.copy(alpha = 0.24f),
                            style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = ringPartialPath,
                            color = SplashEmerald.copy(alpha = 0.62f),
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = ringPartialPath,
                            color = SplashEmeraldSoft,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Crisp glowing emerald checkmark inside the verified globe
                    if (checkMarkProgress > 0f) {
                        val r = baseGlobeRadius * 0.38f
                        checkPath.reset()
                        checkPath.moveTo(cx - r * 0.72f, cy + r * 0.04f)
                        checkPath.lineTo(cx - r * 0.16f, cy + r * 0.56f)
                        checkPath.lineTo(cx + r * 0.78f, cy - r * 0.50f)

                        checkPartialPath.reset()
                        checkMeasure.setPath(checkPath, false)
                        checkMeasure.getSegment(
                            0f,
                            checkMeasure.length * checkMarkProgress,
                            checkPartialPath,
                            true
                        )

                        drawPath(
                            path = checkPartialPath,
                            color = SplashEmerald.copy(alpha = 0.32f),
                            style = Stroke(
                                width = 14.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        drawPath(
                            path = checkPartialPath,
                            color = SplashEmerald,
                            style = Stroke(
                                width = 6.8.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        drawPath(
                            path = checkPartialPath,
                            color = Color.White.copy(alpha = 0.96f),
                            style = Stroke(
                                width = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }

            // Bold SAFE headline & subtitle beneath the glowing globe
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .height(90.dp)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = safeTitle,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    letterSpacing = 11.sp,
                    color = SplashEmeraldSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = safeTitleProgress
                            translationY = (1f - safeTitleProgress) * 16.dp.toPx()
                        }
                        .testTag("splash_safe_title")
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = safeSubtitle,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.6.sp,
                    color = SplashTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = safeSubtitleProgress
                            translationY = (1f - safeSubtitleProgress) * 10.dp.toPx()
                        }
                        .testTag("splash_safe_subtitle")
                )
            }

            Spacer(modifier = Modifier.weight(0.95f))
        }

        // Top-right subtle "Skip" button for returning users (minimum 48.dp touch target)
        AnimatedVisibility(
            visible = showSkipButton,
            enter = fadeIn(animationSpec = tween(durationMillis = 320)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(top = 8.dp, end = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onSkip)
                    .padding(horizontal = 4.dp)
                    .testTag("splash_skip_button"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SplashSpace.copy(alpha = 0.68f),
                    border = BorderStroke(1.dp, SplashCyan.copy(alpha = 0.30f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = skipLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            color = SplashTextPrimary.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawGhostOrbitRing(
    center: Offset,
    rx: Float,
    ry: Float,
    tiltDeg: Float,
    alpha: Float
) {
    rotate(degrees = tiltDeg, pivot = center) {
        drawOval(
            color = SplashCyan.copy(alpha = alpha),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 10f), 0f)
            )
        )
    }
}

/**
 * Draws the sleek glowing cyan motion trail following the exact high-speed multi-angle orbit,
 * split cleanly into back and front depth passes around the Earth globe.
 */
private fun DrawScope.drawParametricMotionTrail(
    currentU: Float,
    center: Offset,
    orbitRx: Float,
    orbitRy: Float,
    drawBackLayer: Boolean,
    color: Color,
    alpha: Float
) {
    val trailSpanU = 0.145f // ~0.32s of rapid whip-around motion trail
    val startU = (currentU - trailSpanU).coerceAtLeast(0f)
    val steps = 34
    if (currentU <= startU) return

    var prev = sampleHighSpeedOrbit(startU, center, orbitRx, orbitRy)
    for (i in 1..steps) {
        val f = i.toFloat() / steps
        val u = startU + (currentU - startU) * f
        val next = sampleHighSpeedOrbit(u, center, orbitRx, orbitRy)
        val isBackSeg = (prev.sinAngle + next.sinAngle) * 0.5f < 0f
        if (isBackSeg == drawBackLayer) {
            val depthMul = if (drawBackLayer) 0.52f else 1.0f
            val segAlpha = f * f * 0.88f * alpha * depthMul
            val segWidth = (0.9f + f * 3.4f) * (if (drawBackLayer) 0.72f else 1.0f)
            drawLine(
                color = color.copy(alpha = segAlpha),
                start = prev.pos,
                end = next.pos,
                strokeWidth = segWidth.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Bright white-cyan core filament near the eye head
            if (f > 0.65f && !drawBackLayer) {
                drawLine(
                    color = SplashCyanSoft.copy(alpha = ((f - 0.65f) / 0.35f) * 0.85f * alpha),
                    start = prev.pos,
                    end = next.pos,
                    strokeWidth = (1.3f * f).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        prev = next
    }
}

/**
 * Draws the pulsing cyan scan beam pointing straight from the fast-moving eye toward Earth.
 */
private fun DrawScope.drawPulsingScanBeam(
    eyePos: Offset,
    globeCenter: Offset,
    globeRadius: Float,
    color: Color,
    alpha: Float,
    isFront: Boolean
) {
    val dx = globeCenter.x - eyePos.x
    val dy = globeCenter.y - eyePos.y
    val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val nx = -dy / dist
    val ny = dx / dist
    val spread = globeRadius * (if (isFront) 0.34f else 0.24f)
    val hitCenter = lerpOffset(eyePos, globeCenter, 0.58f)

    val conePath = Path().apply {
        moveTo(eyePos.x, eyePos.y)
        lineTo(hitCenter.x + nx * spread, hitCenter.y + ny * spread)
        lineTo(hitCenter.x - nx * spread, hitCenter.y - ny * spread)
        close()
    }

    drawPath(
        path = conePath,
        brush = Brush.linearGradient(
            colors = listOf(
                color.copy(alpha = 0.58f * alpha),
                color.copy(alpha = 0.18f * alpha),
                Color.Transparent
            ),
            start = eyePos,
            end = hitCenter
        )
    )

    // Sharp laser centerline for instant-scan precision
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(
                SplashCyanSoft.copy(alpha = 0.90f * alpha),
                color.copy(alpha = 0.24f * alpha),
                Color.Transparent
            ),
            start = eyePos,
            end = hitCenter
        ),
        start = eyePos,
        end = hitCenter,
        strokeWidth = 1.6.dp.toPx(),
        cap = StrokeCap.Round
    )
}

/**
 * Draws a realistic spherical Earth globe with deep ocean radial gradients, rotating green/tan
 * continents, drifting translucent white cloud wisps, 3D shadow shading, and an emerald green
 * verification pulse wave that washes cleanly across the planet at lock-on.
 */
private fun DrawScope.drawRealisticEarth(
    center: Offset,
    radius: Float,
    centerLonDeg: Float,
    cloudLonDeg: Float,
    alpha: Float,
    haloColor: Color,
    globeClipPath: Path,
    polyPath: Path,
    scanImpactPos: Offset?,
    scanImpactAlpha: Float,
    emeraldWaveProgress: Float,
    verifyDimOverlay: Float
) {
    if (radius <= 2f) return

    globeClipPath.reset()
    globeClipPath.addOval(
        Rect(
            left = center.x - radius,
            top = center.y - radius,
            right = center.x + radius,
            bottom = center.y + radius
        )
    )

    val axialTiltRad = 14.0 * PI / 180.0
    val cosTilt = cos(axialTiltRad).toFloat()
    val sinTilt = sin(axialTiltRad).toFloat()

    clipPath(globeClipPath) {
        // 1. Deep ocean blue radial gradient (#0B3D91 -> #0E6BA8 -> #1982C4)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    EarthOceanLight.copy(alpha = alpha),
                    EarthOceanMid.copy(alpha = alpha),
                    EarthOceanDeep.copy(alpha = alpha)
                ),
                center = Offset(center.x - radius * 0.28f, center.y - radius * 0.26f),
                radius = radius * 1.38f
            ),
            radius = radius,
            center = center
        )

        // Subtle polar ice caps
        drawOval(
            color = EarthIceWhite.copy(alpha = 0.26f * alpha),
            topLeft = Offset(center.x - radius * 0.48f, center.y - radius * 1.04f),
            size = Size(radius * 0.96f, radius * 0.26f)
        )
        drawOval(
            color = EarthIceWhite.copy(alpha = 0.28f * alpha),
            topLeft = Offset(center.x - radius * 0.56f, center.y + radius * 0.80f),
            size = Size(radius * 1.12f, radius * 0.28f)
        )

        // 2. Rotating stylized green/tan real-world continents
        for (patch in WORLD_CONTINENTS) {
            val deltaCenter = normalizeLonDeg(patch.centerLon - centerLonDeg)
            if (abs(deltaCenter) > 108f) continue

            polyPath.reset()
            var started = false
            for (pt in patch.points) {
                val proj = projectSpherePoint(
                    lonDeg = pt.lon,
                    latDeg = pt.lat,
                    centerLonDeg = centerLonDeg,
                    cosTilt = cosTilt,
                    sinTilt = sinTilt,
                    center = center,
                    radius = radius
                )
                if (!started) {
                    polyPath.moveTo(proj.x, proj.y)
                    started = true
                } else {
                    polyPath.lineTo(proj.x, proj.y)
                }
            }
            if (started) {
                polyPath.close()
                val edgeFade = (1f - ((abs(deltaCenter) - 68f) / 40f).coerceIn(0f, 1f))
                val drawAlpha = patch.alpha * edgeFade * alpha
                if (drawAlpha > 0.01f) {
                    if (patch.color == patch.highlightColor) {
                        drawPath(path = polyPath, color = patch.color.copy(alpha = drawAlpha))
                    } else {
                        drawPath(
                            path = polyPath,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    patch.highlightColor.copy(alpha = drawAlpha),
                                    patch.color.copy(alpha = drawAlpha)
                                ),
                                start = Offset(center.x - radius * 0.6f, center.y - radius * 0.6f),
                                end = Offset(center.x + radius * 0.6f, center.y + radius * 0.6f)
                            )
                        )
                    }
                }
            }
        }

        // 3. Drifting translucent white cloud wisps
        for (wisp in CLOUD_WISPS) {
            val deltaLon = normalizeLonDeg(wisp.lon - cloudLonDeg)
            if (abs(deltaLon) > 98f) continue

            val wispCenter = projectSpherePoint(
                lonDeg = wisp.lon,
                latDeg = wisp.lat,
                centerLonDeg = cloudLonDeg,
                cosTilt = cosTilt,
                sinTilt = sinTilt,
                center = center,
                radius = radius
            )
            val edgeFade = (1f - ((abs(deltaLon) - 60f) / 38f).coerceIn(0f, 1f))
            val foreshorten = cos(deltaLon * PI / 180.0).toFloat().coerceIn(0.18f, 1f)
            val w = (wisp.widthDeg / 180f) * radius * 2.15f * foreshorten
            val h = (wisp.heightDeg / 90f) * radius * 1.15f
            val cAlpha = wisp.alpha * edgeFade * alpha
            if (cAlpha > 0.01f) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = cAlpha),
                            Color.White.copy(alpha = cAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = wispCenter,
                        radius = (w * 0.65f).coerceAtLeast(1f)
                    ),
                    topLeft = Offset(wispCenter.x - w / 2f, wispCenter.y - h / 2f),
                    size = Size(w, h)
                )
            }
        }

        // 4. Rapid surface scan impact glow while the eye zips across the front
        if (scanImpactPos != null && scanImpactAlpha > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SplashCyanSoft.copy(alpha = 0.50f * scanImpactAlpha),
                        SplashCyan.copy(alpha = 0.20f * scanImpactAlpha),
                        Color.Transparent
                    ),
                    center = scanImpactPos,
                    radius = radius * 0.38f
                ),
                radius = radius * 0.38f,
                center = scanImpactPos
            )
            drawCircle(
                color = SplashCyanSoft.copy(alpha = 0.65f * scanImpactAlpha),
                radius = radius * 0.14f,
                center = scanImpactPos,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        // 5. Fast emerald green pulse wave washing top-to-bottom across the whole planet!
        if (emeraldWaveProgress > 0f && emeraldWaveProgress < 1f) {
            val eased = easeOutCubic(emeraldWaveProgress)
            val waveY = (center.y - radius * 1.2f) + (radius * 2.6f) * eased
            val waveAlpha = sin(emeraldWaveProgress * PI).toFloat()
            val bandHeight = radius * 0.72f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        SplashEmerald.copy(alpha = 0.26f * waveAlpha),
                        SplashEmeraldSoft.copy(alpha = 0.68f * waveAlpha),
                        SplashEmerald.copy(alpha = 0.18f * waveAlpha),
                        Color.Transparent
                    ),
                    startY = waveY - bandHeight,
                    endY = waveY + bandHeight * 0.25f
                ),
                topLeft = Offset(center.x - radius, waveY - bandHeight),
                size = Size(radius * 2f, bandHeight * 1.25f)
            )
        }

        // 6. Soft sunlight limb highlight (upper-left) & 3D shadow shading (lower-right)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    EarthAtmoHalo.copy(alpha = 0.22f * alpha),
                    Color.Transparent
                ),
                center = Offset(center.x - radius * 0.44f, center.y - radius * 0.42f),
                radius = radius * 0.90f
            ),
            radius = radius,
            center = center
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    EarthShadowDeep.copy(alpha = 0.25f * alpha),
                    EarthShadowDeep.copy(alpha = 0.70f * alpha),
                    EarthShadowDeep.copy(alpha = 0.86f * alpha)
                ),
                center = Offset(center.x - radius * 0.34f, center.y - radius * 0.30f),
                radius = radius * 1.48f
            ),
            radius = radius,
            center = center
        )

        // Inner atmospheric Fresnel edge rim
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.78f to Color.Transparent,
                    0.94f to haloColor.copy(alpha = 0.22f * alpha),
                    1.0f to haloColor.copy(alpha = 0.58f * alpha)
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )

        // Gentle dark scrim so the glowing emerald checkmark pops cleanly over continents
        if (verifyDimOverlay > 0f) {
            drawCircle(
                color = SplashSpace.copy(alpha = verifyDimOverlay),
                radius = radius,
                center = center
            )
        }
    }

    // Crisp glowing outer atmospheric edge (#4FC3F7 -> emerald)
    drawCircle(
        color = haloColor.copy(alpha = 0.68f * alpha),
        radius = radius,
        center = center,
        style = Stroke(width = 1.6.dp.toPx())
    )
}

private fun projectSpherePoint(
    lonDeg: Float,
    latDeg: Float,
    centerLonDeg: Float,
    cosTilt: Float,
    sinTilt: Float,
    center: Offset,
    radius: Float
): Offset {
    val lonRad = normalizeLonDeg(lonDeg - centerLonDeg) * (PI / 180.0)
    val latRad = latDeg * (PI / 180.0)

    val cosLat = cos(latRad).toFloat()
    val sinLat = sin(latRad).toFloat()
    val x0 = sin(lonRad).toFloat() * cosLat
    val y0 = sinLat
    val z0 = cos(lonRad).toFloat() * cosLat

    val yTilted = y0 * cosTilt - z0 * sinTilt
    val zTilted = y0 * sinTilt + z0 * cosTilt

    var px = x0
    var py = -yTilted
    if (zTilted < 0f) {
        val len = sqrt(px * px + py * py).coerceAtLeast(0.001f)
        px /= len
        py /= len
    }

    return Offset(
        x = center.x + px * radius,
        y = center.y + py * radius
    )
}

private fun normalizeLonDeg(deg: Float): Float {
    var d = deg % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}

private fun DrawScope.drawTrinetraDroneEye(
    center: Offset,
    halfW: Float,
    halfH: Float,
    primaryColor: Color,
    accentColor: Color,
    alpha: Float,
    irisRotationDeg: Float,
    eyePath: Path,
    upperLidPath: Path,
    lowerLidPath: Path
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primaryColor.copy(alpha = 0.45f * alpha),
                accentColor.copy(alpha = 0.16f * alpha),
                Color.Transparent
            ),
            center = center,
            radius = halfW * 1.48f
        ),
        radius = halfW * 1.48f,
        center = center
    )

    val ctrlOffsetX = halfW * 0.46f
    val ctrlOffsetY = halfH * 1.46f

    eyePath.reset()
    eyePath.moveTo(center.x - halfW, center.y)
    eyePath.cubicTo(
        center.x - ctrlOffsetX, center.y - ctrlOffsetY,
        center.x + ctrlOffsetX, center.y - ctrlOffsetY,
        center.x + halfW, center.y
    )
    eyePath.cubicTo(
        center.x + ctrlOffsetX, center.y + ctrlOffsetY,
        center.x - ctrlOffsetX, center.y + ctrlOffsetY,
        center.x - halfW, center.y
    )
    eyePath.close()

    upperLidPath.reset()
    upperLidPath.moveTo(center.x - halfW, center.y)
    upperLidPath.cubicTo(
        center.x - ctrlOffsetX, center.y - ctrlOffsetY,
        center.x + ctrlOffsetX, center.y - ctrlOffsetY,
        center.x + halfW, center.y
    )

    lowerLidPath.reset()
    lowerLidPath.moveTo(center.x - halfW, center.y)
    lowerLidPath.cubicTo(
        center.x - ctrlOffsetX, center.y + ctrlOffsetY,
        center.x + ctrlOffsetX, center.y + ctrlOffsetY,
        center.x + halfW, center.y
    )

    clipPath(eyePath) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    SplashScleraCore.copy(alpha = alpha),
                    SplashScleraEdge.copy(alpha = alpha)
                ),
                center = center,
                radius = halfW
            ),
            topLeft = Offset(center.x - halfW, center.y - halfH),
            size = Size(halfW * 2f, halfH * 2f)
        )

        val irisR = halfH * 0.84f
        rotate(degrees = irisRotationDeg, pivot = center) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = alpha),
                        accentColor.copy(alpha = alpha),
                        primaryColor.copy(alpha = alpha)
                    ),
                    center = center
                ),
                radius = irisR,
                center = center,
                style = Stroke(width = irisR * 0.34f)
            )
        }

        drawCircle(
            color = SplashSpace.copy(alpha = alpha),
            radius = irisR * 0.44f,
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.96f * alpha),
            radius = irisR * 0.24f,
            center = center
        )
    }

    drawPath(
        path = upperLidPath,
        color = primaryColor.copy(alpha = 0.95f * alpha),
        style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
    )
    drawPath(
        path = lowerLidPath,
        color = primaryColor.copy(alpha = 0.95f * alpha),
        style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun lerpOffset(start: Offset, stop: Offset, fraction: Float): Offset {
    return Offset(
        start.x + (stop.x - start.x) * fraction,
        start.y + (stop.y - start.y) * fraction
    )
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float {
    return start + (stop - start) * fraction
}

private fun segment(t: Float, start: Float, end: Float): Float {
    if (end <= start) return 1f
    return ((t - start) / (end - start)).coerceIn(0f, 1f)
}

private fun easeOutCubic(x: Float): Float {
    val inv = 1f - x
    return 1f - inv * inv * inv
}

private fun easeOutQuart(x: Float): Float {
    val inv = 1f - x
    return 1f - inv * inv * inv * inv
}

private fun easeOutExpo(x: Float): Float {
    return if (x >= 1f) 1f else 1f - 2f.pow(-10f * x)
}

private fun easeInOutCubic(x: Float): Float {
    return if (x < 0.5f) {
        4f * x * x * x
    } else {
        val inv = -2f * x + 2f
        1f - (inv * inv * inv) / 2f
    }
}
