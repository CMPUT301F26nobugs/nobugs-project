// Purpose: Displays the lottery-win dialog and replayable confetti animation.
// Known outstanding issues: None recorded.
package com.example.dascamp.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.dascamp.controllers.NotificationsController
import com.example.dascamp.model.Notification
import kotlin.math.sin
import kotlin.random.Random

/**
 * Displays pending lottery-win celebrations above the current screen.
 * Dismissal is persisted separately from the inbox notification.
 */
@Composable
fun LotteryWinCelebrationHost(controller: NotificationsController) {
    var dismissedInSession by remember(controller) {
        mutableStateOf(emptySet<String>())
    }
    val celebration = controller.pendingWinCelebrations()
        .firstOrNull { it.id !in dismissedInSession }

    if (celebration != null) {
        key(celebration.id) {
            LotteryWinCelebrationDialog(
                notification = celebration,
                onDismiss = {
                    dismissedInSession = dismissedInSession + celebration.id
                    controller.acknowledgeWinCelebration(celebration)
                }
            )
        }
    }
}

@Composable
private fun LotteryWinCelebrationDialog(
    notification: Notification,
    onDismiss: () -> Unit
) {
    var replayKey by remember(notification.id) { mutableStateOf(0) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            ConfettiCanvas(
                replayKey = replayKey,
                modifier = Modifier.fillMaxSize()
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("You won!", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        notification.message,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { replayKey++ }) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = "Replay confetti"
                            )
                        }
                        Button(onClick = onDismiss) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }
    }
}

private data class ConfettiPiece(
    val x: Float,
    val sway: Float,
    val speed: Float,
    val size: Float,
    val color: Color
)

@Composable
private fun ConfettiCanvas(replayKey: Int, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val colors = listOf(
        Color(0xFFE85D75),
        Color(0xFFFFC857),
        Color(0xFF53B98B),
        Color(0xFF4D96FF),
        Color(0xFF9B72CF)
    )
    val pieces = remember(replayKey) {
        List(90) { index ->
            val random = Random(index + replayKey * 101)
            ConfettiPiece(
                x = random.nextFloat(),
                sway = random.nextFloat() * 0.08f - 0.04f,
                speed = 0.7f + random.nextFloat() * 0.7f,
                size = 5f + random.nextFloat() * 7f,
                color = colors[random.nextInt(colors.size)]
            )
        }
    }

    LaunchedEffect(replayKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2600, easing = LinearEasing)
        )
    }

    Canvas(modifier = modifier) {
        val t = progress.value
        pieces.forEach { piece ->
            val y = (t * piece.speed - 0.08f) * size.height
            val wave = sin((t * 6f + piece.x * 12f).toDouble()).toFloat()
            val x = (piece.x + wave * piece.sway) * size.width
            val alpha = (1f - ((t - 0.8f) / 0.2f).coerceIn(0f, 1f))
            drawRect(
                color = piece.color.copy(alpha = alpha),
                topLeft = Offset(x, y),
                size = Size(piece.size, piece.size * 1.6f)
            )
        }
    }
}
