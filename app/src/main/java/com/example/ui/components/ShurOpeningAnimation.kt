package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline
import com.example.ui.theme.shurScreenBackground
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Brief (< 1s) theme-matched handoff overlay drawn immediately after the Android SplashScreen API
 * exits. It never blocks data loading, app initialization, or touch events.
 */
@Composable
fun ShurOpeningAnimationOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = ShurDesign.spec
    val colors = ShurDesign.colors
    val type = ShurDesign.type

    val vinylRotation = remember { Animatable(240f) }
    val vinylScale = remember { Animatable(0.94f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(12f) }
    val overlayAlpha = remember { Animatable(1f) }
    val overlayScale = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                vinylRotation.animateTo(
                    targetValue = 600f,
                    animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
                )
            }
            launch {
                vinylScale.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(100L)
                titleAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(100L)
                titleOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(620L)
                coroutineScope {
                    launch {
                        overlayAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                        )
                    }
                    launch {
                        overlayScale.animateTo(
                            targetValue = 1.03f,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                        )
                    }
                }
            }
        }
        onFinished()
    }

    val discColor = remember(spec.flags.isDark) {
        if (spec.flags.isDark) Color(0xFF1F1D1C) else Color(0xFF1C1917)
    }
    val grooveColor = remember(spec.flags.isDark) {
        if (spec.flags.isDark) Color(0xFF363331) else Color(0xFF332E2B)
    }
    val sheenColor = remember(spec.flags.isDark) {
        if (spec.flags.isDark) Color(0xFF57534F) else Color(0xFF4F4944)
    }
    val rimColor = remember(colors.onBackground, spec.flags.isDark) {
        colors.onBackground.copy(alpha = if (spec.flags.isDark) 0.16f else 0.08f)
    }
    val labelRingColor = remember(colors.onAccent) {
        colors.onAccent.copy(alpha = 0.72f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("opening_animation_overlay")
            .graphicsLayer {
                alpha = overlayAlpha.value
                scaleX = overlayScale.value
                scaleY = overlayScale.value
            }
            .shurScreenBackground(spec = spec, colors = colors),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(120.dp)
                    .graphicsLayer {
                        rotationZ = vinylRotation.value
                        scaleX = vinylScale.value
                        scaleY = vinylScale.value
                    }
            ) {
                val diameter = size.minDimension
                val radius = diameter / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer vinyl disc
                drawCircle(
                    color = discColor,
                    radius = radius,
                    center = center
                )

                // Outer rim accent border for crisp separation on both light and dark themes
                drawCircle(
                    color = rimColor,
                    radius = radius * 0.985f,
                    center = center,
                    style = Stroke(width = radius * 0.03f)
                )

                // Concentric micro-groove rings
                val grooveRatios = floatArrayOf(0.84f, 0.73f, 0.62f, 0.51f)
                val grooveStroke = radius * 0.022f
                grooveRatios.forEach { ratio ->
                    drawCircle(
                        color = grooveColor,
                        radius = radius * ratio,
                        center = center,
                        style = Stroke(width = grooveStroke)
                    )
                }

                // Specular highlight arcs so the spin reads clearly
                val arcRadius = radius * 0.76f
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val sheenStroke = Stroke(width = radius * 0.08f, cap = StrokeCap.Round)
                drawArc(
                    color = sheenColor,
                    startAngle = 205f,
                    sweepAngle = 42f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = sheenStroke
                )
                drawArc(
                    color = sheenColor,
                    startAngle = 25f,
                    sweepAngle = 42f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = sheenStroke
                )

                // Theme-matched center record label
                drawCircle(
                    color = colors.accent,
                    radius = radius * 0.39f,
                    center = center
                )

                // Crisp inner label ring
                drawCircle(
                    color = labelRingColor,
                    radius = radius * 0.305f,
                    center = center,
                    style = Stroke(width = radius * 0.024f)
                )

                // Off-center registration dot to accentuate rotation
                drawCircle(
                    color = labelRingColor,
                    radius = radius * 0.038f,
                    center = Offset(center.x, center.y - radius * 0.23f)
                )

                // Center spindle hole matching active background
                drawCircle(
                    color = colors.background,
                    radius = radius * 0.08f,
                    center = center
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.app_name).asShurHeadline(spec),
                fontFamily = type.displayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                letterSpacing = if (spec.typography.uppercaseHeadlines) 2.sp else (-0.4).sp,
                color = colors.onBackground,
                modifier = Modifier
                    .testTag("opening_animation_wordmark")
                    .graphicsLayer {
                        alpha = titleAlpha.value
                        translationY = titleOffsetY.value.dp.toPx()
                    }
            )
        }
    }
}
