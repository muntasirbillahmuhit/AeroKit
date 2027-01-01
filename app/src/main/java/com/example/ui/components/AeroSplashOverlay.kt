package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lightweight, theme-aware AeroKit launch reveal displayed only on cold start.
 * Uses the restored AeroKit theme colors and honors [AeroTheme.reducedMotion].
 */
@Composable
fun AeroSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion

    val logoAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val logoScale = remember { Animatable(if (reducedMotion) 1f else 0.90f) }
    val textAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val textOffsetY = remember { Animatable(if (reducedMotion) 0f else 18f) }

    LaunchedEffect(visible, reducedMotion) {
        if (!visible) return@LaunchedEffect
        try {
            if (reducedMotion) {
                onFinished()
                return@LaunchedEffect
            }
            launch {
                logoAlpha.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
            }
            launch {
                logoScale.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
            }
            launch {
                delay(120L)
                textAlpha.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
            }
            launch {
                delay(120L)
                textOffsetY.animateTo(0f, tween(durationMillis = 300, easing = FastOutSlowInEasing))
            }
            delay(560L)
        } finally {
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        exit = if (reducedMotion) {
            fadeOut(tween(0))
        } else {
            fadeOut(tween(260, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 1.03f, animationSpec = tween(260, easing = FastOutSlowInEasing))
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp)
                .testTag("aero_splash_overlay"),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = logoAlpha.value
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                        }
                        .size(104.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(c.surface)
                        .border(1.dp, c.divider, RoundedCornerShape(26.dp)),
                ) {
                    Image(
                        painter = painterResource(R.drawable.aerokit_logo),
                        contentDescription = "AeroKit logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(20.dp)),
                    )
                }

                Spacer(Modifier.height(22.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = textAlpha.value
                        translationY = textOffsetY.value
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "AeroKit",
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            letterSpacing = 0.2.sp,
                        )
                        Spacer(Modifier.width(7.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(c.accent),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Your Everyday Utility Toolkit",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
