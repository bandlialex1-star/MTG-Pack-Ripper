package com.mtgpacksim.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Scryfall's image of the standard Magic card back. */
const val CARD_BACK_URL = "https://backs.scryfall.io/large/0/a/0aeebaf5-8c7d-4636-9e82-8c27447861f7.jpg"

/** Real card back from Scryfall, with the drawn back underneath as a fallback while loading / offline. */
@Composable
fun MtgCardBack(modifier: Modifier = Modifier) {
    Box(modifier.clip(CardShape)) {
        CardBack(Modifier.fillMaxSize())
        AsyncImage(
            model = CARD_BACK_URL,
            contentDescription = "Card back",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun RevealView(o: OpeningState, onNext: () -> Unit) {
    val pulled = o.pack[o.index]
    val remainingBelow = o.pack.size - o.index - 1
    var revealed by remember(o.packId, o.index) { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "${o.index + 1} / ${o.pack.size}  ·  ${pulled.slot}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(progress = { (o.index + 1f) / o.pack.size }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(20.dp))

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.widthIn(max = 400.dp).fillMaxWidth(0.84f).aspectRatio(CARD_RATIO),
                contentAlignment = Alignment.Center,
            ) {
                // The rest of the pack, stacked underneath.
                val layers = min(remainingBelow, 4)
                for (i in layers downTo 1) {
                    MtgCardBack(
                        Modifier.matchParentSize().graphicsLayer {
                            translationY = i * 7.dp.toPx()
                            scaleX = 1f - i * 0.025f
                            scaleY = 1f - i * 0.025f
                            alpha = 1f - i * 0.12f
                        },
                    )
                }
                key(o.packId, o.index) {
                    TopCard(pulled, onRevealed = { revealed = true }, onTossed = onNext)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Column(Modifier.heightIn(min = 84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedVisibility(visible = revealed, enter = fadeIn() + slideInVertically { it / 3 }) {
                CardInfo(pulled)
            }
        }
        Text(
            if (revealed) "Flick it away (or tap) for the next card" else "Flick the card up to flip it",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )
    }
}

@Composable
private fun CardInfo(pulled: PulledCard) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            pulled.card.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(pulled.tags.uppercase(), style = MaterialTheme.typography.labelMedium, color = rarityColor(pulled), textAlign = TextAlign.Center)
        Text(
            formatUsd(pulled.price),
            style = MaterialTheme.typography.titleMedium,
            color = if ((pulled.price ?: 0.0) >= 5.0) Gold else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * The top card of the stack.
 * Face down: drag up and the card lifts and turns over with your finger; let go past the
 * halfway point (or flick) and it finishes flipping. Face up: flick it off the top of the screen
 * (or tap) to move on to the next card.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.TopCard(
    pulled: PulledCard,
    onRevealed: () -> Unit,
    onTossed: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val liftPx = with(density) { 200.dp.toPx() }
    val tossPx = with(density) { 900.dp.toPx() }
    val flingVelocity = with(density) { 900.dp.toPx() } // px per second

    val offsetY = remember { Animatable(0f) }
    val flip = remember { Animatable(0f) } // 0 = face down, 1 = face up
    var faceUp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun finishFlip() {
        if (busy || faceUp) return
        busy = true
        scope.launch {
            launch { offsetY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)) }
            flip.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
            faceUp = true
            busy = false
            onRevealed()
            if (pulled.isHit) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun toss() {
        if (busy || !faceUp) return
        busy = true
        scope.launch {
            offsetY.animateTo(-tossPx, tween(260, easing = FastOutSlowInEasing))
            onTossed()
        }
    }

    fun settleBack() {
        scope.launch {
            launch { offsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
            if (!faceUp) flip.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
        }
    }

    val accent = rarityColor(pulled)
    val pulse = rememberInfiniteTransition(label = "glow")
    val glow by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "glowAlpha",
    )

    if (faceUp && pulled.isHit) {
        Box(
            Modifier.matchParentSize()
                .graphicsLayer {
                    translationY = offsetY.value
                    scaleX = 1.22f
                    scaleY = 1.16f
                    alpha = glow
                }
                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.75f), Color.Transparent))),
        )
    }

    val velocity = remember { VelocityTracker() }
    Box(
        Modifier
            .matchParentSize()
            .graphicsLayer {
                val f = flip.value
                translationY = offsetY.value
                rotationX = 180f * f
                val lift = 1f + 0.1f * sin(PI * f).toFloat()
                scaleX = lift
                scaleY = lift
                cameraDistance = 14f * density.density
            }
            .pointerInput(Unit) {
                detectTapGestures { if (faceUp) toss() else finishFlip() }
            }
            .pointerInput(Unit) {
                var y = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        velocity.resetTracking()
                        y = offsetY.value
                    },
                    onVerticalDrag = { change, dy ->
                        if (!busy) {
                            change.consume()
                            // Dragging down is allowed a little, with resistance.
                            y += if (y + dy > 0f) dy * 0.25f else dy
                            val next = y
                            // Track the card's travel (the finger stays put relative to the moving card).
                            velocity.addPosition(change.uptimeMillis, Offset(0f, next))
                            scope.launch {
                                offsetY.snapTo(next)
                                if (!faceUp) flip.snapTo((-next / liftPx).coerceIn(0f, 0.95f))
                            }
                        }
                    },
                    onDragEnd = {
                        if (!busy) {
                            val flicked = velocity.calculateVelocity().y < -flingVelocity
                            if (!faceUp) {
                                if (flicked || flip.value > 0.45f) finishFlip() else settleBack()
                            } else {
                                if (flicked || offsetY.value < -liftPx * 0.6f) toss() else settleBack()
                            }
                        }
                    },
                    onDragCancel = { if (!busy) settleBack() },
                )
            },
    ) {
        if (flip.value < 0.5f) {
            MtgCardBack(Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationX = 180f }) {
                CardFace(
                    pulled,
                    Modifier.fillMaxSize().then(if (pulled.isHit) Modifier.border(3.dp, accent, CardShape) else Modifier),
                )
            }
        }
    }
}
