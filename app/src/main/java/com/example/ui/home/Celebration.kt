package com.example.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.HomeEvent
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Completion feedback: a "+XP" badge that floats up, and for big moments (routine finished,
 * daily goal reached) a short burst of confetti. Purely visual; lasts about 1.6 seconds.
 */
@Composable
fun BoxScope.CelebrationOverlay(event: HomeEvent.Celebrate, nowMinutes: Int, onFinished: () -> Unit) {
    val rise = remember(event) { Animatable(0f) }
    val fade = remember(event) { Animatable(1f) }
    val confetti = remember(event) { Animatable(0f) }
    val pieces = remember(event) { List(if (event.big) 48 else 0) { ConfettiPiece.random() } }

    LaunchedEffect(event) {
        launch { rise.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
        launch { if (event.big) confetti.animateTo(1f, tween(1600, easing = LinearEasing)) }
        fade.animateTo(1f, tween(900))
        fade.animateTo(0f, tween(600))
        onFinished()
    }

    if (event.big) {
        Canvas(Modifier.fillMaxSize()) {
            val t = confetti.value
            pieces.forEach { p ->
                val x = size.width * p.x + p.drift * t * size.width * 0.15f
                val y = -40f + (size.height * 0.75f) * t * p.speed
                drawRect(
                    color = p.color.copy(alpha = (1f - t).coerceIn(0f, 1f)),
                    topLeft = Offset(x, y),
                    size = Size(p.size, p.size * 0.6f)
                )
            }
        }
    }

    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 300.dp)
            .graphicsLayer {
                translationY = -140f * rise.value
                alpha = fade.value
                scaleX = 0.8f + 0.2f * rise.value
                scaleY = 0.8f + 0.2f * rise.value
            }
            .clip(CircleShape)
            .background(Brush.horizontalGradient(HomePalette.sky(nowMinutes)))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            "+${event.xp} XP · ${event.message}",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

private data class ConfettiPiece(val x: Float, val speed: Float, val drift: Float, val size: Float, val color: Color) {
    companion object {
        private val colors = listOf(
            Color(0xFFFF7A59), Color(0xFFFFB457), Color(0xFF34D399),
            Color(0xFF3E7BFA), Color(0xFF7B5CFF), Color(0xFFFF5C93)
        )

        fun random() = ConfettiPiece(
            x = Random.nextFloat(),
            speed = 0.6f + Random.nextFloat() * 0.8f,
            drift = Random.nextFloat() - 0.5f,
            size = 14f + Random.nextFloat() * 14f,
            color = colors.random()
        )
    }
}
