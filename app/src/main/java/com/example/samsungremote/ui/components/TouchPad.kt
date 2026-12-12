package com.example.samsungremote.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.samsungremote.R
import com.example.samsungremote.profile.RemoteCommand
import kotlin.math.abs

/** How far a finger travels for one arrow-key step. */
private val SWIPE_STEP = 44.dp

/**
 * Swipe to move the TV's cursor, tap to press OK.
 *
 * A swipe sends one arrow key for every [SWIPE_STEP] travelled, so a long swipe moves several
 * steps and a slow drag moves one at a time. Each step follows the swipe's main direction.
 */
@Suppress("DEPRECATION") // Non-mirrored arrows: left and right are physical directions.
@Composable
fun TouchPad(onCommand: (RemoteCommand) -> Unit, modifier: Modifier = Modifier) {
    val view = LocalView.current
    val currentOnCommand by rememberUpdatedState(onCommand)
    val stepPx = with(LocalDensity.current) { SWIPE_STEP.toPx() }
    val description = stringResource(R.string.touchpad_description)
    val fire = { command: RemoteCommand ->
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        currentOnCommand(command)
    }

    Surface(
        modifier = modifier.semantics { contentDescription = description },
        shape = RoundedCornerShape(36.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { fire(RemoteCommand.OK) }) }
                .pointerInput(stepPx) {
                    var x = 0f
                    var y = 0f
                    detectDragGestures(onDragStart = { x = 0f; y = 0f }) { change, drag ->
                        change.consume()
                        x += drag.x
                        y += drag.y
                        if (abs(x) >= abs(y)) {
                            while (abs(x) >= stepPx) {
                                fire(if (x > 0) RemoteCommand.RIGHT else RemoteCommand.LEFT)
                                x -= if (x > 0) stepPx else -stepPx
                                y = 0f
                            }
                        } else {
                            while (abs(y) >= stepPx) {
                                fire(if (y > 0) RemoteCommand.DOWN else RemoteCommand.UP)
                                y -= if (y > 0) stepPx else -stepPx
                                x = 0f
                            }
                        }
                    }
                },
        ) {
            @Composable
            fun Hint(icon: ImageVector, align: Alignment) {
                Icon(icon, contentDescription = null, modifier = Modifier.align(align).padding(10.dp).size(22.dp).alpha(0.5f))
            }
            Hint(Icons.Filled.KeyboardArrowUp, Alignment.TopCenter)
            Hint(Icons.Filled.KeyboardArrowDown, Alignment.BottomCenter)
            Hint(Icons.Filled.KeyboardArrowLeft, AbsoluteAlignment.CenterLeft)
            Hint(Icons.Filled.KeyboardArrowRight, AbsoluteAlignment.CenterRight)
            Text(
                stringResource(R.string.touchpad_hint),
                modifier = Modifier.align(Alignment.Center).alpha(0.8f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
