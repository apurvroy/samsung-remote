package com.example.samsungremote.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.samsungremote.R
import com.example.samsungremote.profile.RemoteCommand

/** Circular key with an icon, e.g. Power, Mute, Home. [tint] colours the icon only (Power is red). */
@Composable
fun RoundIconKey(
    icon: ImageVector,
    contentDescription: String,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
    size: Int = 60,
    tint: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    RemoteKey(
        onPress = onPress,
        contentDescription = contentDescription,
        modifier = modifier.size(size.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = tint,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size((size * 0.42f).dp))
    }
}

/**
 * Circular navigation pad with a central OK key. Arrow keys auto-repeat while held.
 *
 * Left/right are physical TV directions, so they use absolute alignment and non-mirrored
 * icons and stay put in right-to-left layouts.
 */
@Suppress("DEPRECATION") // AutoMirrored arrows would flip in RTL, which is wrong for a D-pad.
@Composable
fun DirectionPad(onCommand: (RemoteCommand) -> Unit, modifier: Modifier = Modifier, size: Dp = 264.dp) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = colors.surfaceContainer,
        contentColor = colors.onSurfaceVariant,
    ) {
        Box(Modifier.fillMaxSize()) {
            @Composable
            fun Arrow(command: RemoteCommand, icon: ImageVector, label: Int, align: Alignment) {
                RemoteKey(
                    onPress = { onCommand(command) },
                    contentDescription = stringResource(label),
                    modifier = Modifier.align(align).size(size * 0.32f),
                    shape = CircleShape,
                    repeatOnHold = true,
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(34.dp))
                }
            }
            Arrow(RemoteCommand.UP, Icons.Filled.KeyboardArrowUp, R.string.btn_up, Alignment.TopCenter)
            Arrow(RemoteCommand.DOWN, Icons.Filled.KeyboardArrowDown, R.string.btn_down, Alignment.BottomCenter)
            Arrow(RemoteCommand.LEFT, Icons.Filled.KeyboardArrowLeft, R.string.btn_left, AbsoluteAlignment.CenterLeft)
            Arrow(RemoteCommand.RIGHT, Icons.Filled.KeyboardArrowRight, R.string.btn_right, AbsoluteAlignment.CenterRight)

            RemoteKey(
                onPress = { onCommand(RemoteCommand.OK) },
                contentDescription = stringResource(R.string.btn_ok),
                modifier = Modifier.align(Alignment.Center).size(size * 0.36f),
                shape = CircleShape,
                color = colors.primary,
                contentColor = colors.onPrimary,
            ) {
                Text(stringResource(R.string.btn_ok), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            }
        }
    }
}

/** Tall pill with "+" on top and "−" below, like the VOL / CH rockers on a real remote. */
@Composable
fun Rocker(
    label: String,
    upDescription: String,
    downDescription: String,
    onUp: () -> Unit,
    onDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.size(width = 64.dp, height = 136.dp),
        shape = RoundedCornerShape(32.dp),
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            RemoteKey(
                onPress = onUp,
                contentDescription = upDescription,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                repeatOnHold = true,
            ) { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(22.dp)) }

            Box(Modifier.width(64.dp).height(28.dp), contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, letterSpacing = 1.sp)
            }

            RemoteKey(
                onPress = onDown,
                contentDescription = downDescription,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp),
                repeatOnHold = true,
            ) { Text("−", fontSize = 24.sp) }
        }
    }
}
