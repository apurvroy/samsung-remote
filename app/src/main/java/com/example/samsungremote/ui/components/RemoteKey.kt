package com.example.samsungremote.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val REPEAT_INITIAL_DELAY_MS = 400L
private const val REPEAT_INTERVAL_MS = 150L

/**
 * A physical-feeling remote button with haptic feedback.
 *
 * With [repeatOnHold] the key fires as soon as it is pressed and then keeps firing while held,
 * like volume keys on a real remote; otherwise it fires once on click.
 */
@Composable
fun RemoteKey(
    onPress: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = Color.Transparent,
    contentColor: Color = LocalContentColor.current,
    repeatOnHold: Boolean = false,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val currentOnPress by rememberUpdatedState(onPress)
    val fire = {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        currentOnPress()
    }
    val interactionSource = remember { MutableInteractionSource() }

    if (repeatOnHold) {
        LaunchedEffect(interactionSource) {
            var repeatJob: Job? = null
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        fire() // synchronously, so even a very quick tap sends once
                        repeatJob?.cancel()
                        repeatJob = launch {
                            delay(REPEAT_INITIAL_DELAY_MS)
                            while (true) {
                                fire()
                                delay(REPEAT_INTERVAL_MS)
                            }
                        }
                    }
                    is PressInteraction.Release, is PressInteraction.Cancel -> repeatJob?.cancel()
                }
            }
        }
    }

    Surface(
        onClick = { if (!repeatOnHold) fire() },
        modifier = modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Button
        },
        shape = shape,
        color = color,
        contentColor = contentColor,
        interactionSource = interactionSource,
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
