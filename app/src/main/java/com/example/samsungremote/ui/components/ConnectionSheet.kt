package com.example.samsungremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.samsungremote.R
import com.example.samsungremote.network.TvConnectionState
import com.example.samsungremote.network.TvDeviceInfo
import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.ui.TvSearchState
import com.example.samsungremote.ui.label
import com.example.samsungremote.ui.userMessage

val TvConnectionState.hostOrNull: String?
    get() = when (this) {
        TvConnectionState.NotSetUp -> null
        is TvConnectionState.Disconnected -> host
        is TvConnectionState.Connecting -> host
        is TvConnectionState.WaitingForApproval -> host
        is TvConnectionState.Connected -> host
        is TvConnectionState.Failed -> host
    }

/** Colour of the status dot in the header and in the connection sheet. */
fun TvConnectionState.statusColor(): Color = when (this) {
    is TvConnectionState.Connected -> Color(0xFF34C759)
    is TvConnectionState.Connecting, is TvConnectionState.WaitingForApproval -> Color(0xFFFFB300)
    else -> Color(0xFF9E9E9E)
}

/**
 * Bottom sheet for everything about the Wi-Fi connection: the current TV, searching, choosing
 * between several TVs, typing an address, and help when no TV is found.
 *
 * [error] is shown inside the sheet, because a snackbar would be hidden behind it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionSheet(
    state: TvConnectionState,
    tvName: String?,
    search: TvSearchState,
    error: RemoteError?,
    onChooseTv: (TvDeviceInfo) -> Unit,
    onSearchAgain: () -> Unit,
    onConnectAddress: (String) -> Unit,
    onForget: () -> Unit,
    onDismiss: () -> Unit,
) {
    var address by rememberSaveable { mutableStateOf("") }
    val busy = search == TvSearchState.Searching ||
        state is TvConnectionState.Connecting || state is TvConnectionState.WaitingForApproval
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.conn_title), style = MaterialTheme.typography.titleLarge)

            // The TV and its state
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(48.dp).background(colors.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(ImageVector.vectorResource(R.drawable.ic_tv), contentDescription = null, tint = colors.onSecondaryContainer)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        tvName ?: stringResource(if (state is TvConnectionState.NotSetUp) R.string.status_not_connected else R.string.status_default_tv),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(8.dp).background(state.statusColor(), CircleShape))
                        Text(
                            state.hostOrNull?.let { stringResource(R.string.conn_details, state.label(), it) } ?: state.label(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state is TvConnectionState.WaitingForApproval) {
                Surface(shape = RoundedCornerShape(12.dp), color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                    Text(
                        stringResource(R.string.setup_allow),
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            when (search) {
                TvSearchState.Searching -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.conn_searching), style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                is TvSearchState.Choose -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.conn_choose, search.network), style = MaterialTheme.typography.bodyMedium)
                    search.tvs.forEach { tv -> TvRow(tv, onClick = { onChooseTv(tv) }) }
                }
                TvSearchState.Idle -> Unit
            }

            if (error != null && !busy) {
                Text(error.userMessage(), style = MaterialTheme.typography.bodyMedium, color = colors.error)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onSearchAgain, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.conn_search_again))
                }
                if (state !is TvConnectionState.NotSetUp) {
                    OutlinedButton(onClick = onForget, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.conn_forget), color = colors.error)
                    }
                }
            }

            HorizontalDivider()

            Text(stringResource(R.string.conn_manual), style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(stringResource(R.string.conn_address)) },
                placeholder = { Text("192.168.1.20") },
                supportingText = { Text(stringResource(R.string.conn_manual_hint)) },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (address.isNotBlank()) onConnectAddress(address) }),
                trailingIcon = {
                    TextButton(onClick = { onConnectAddress(address) }, enabled = !busy && address.isNotBlank()) {
                        Text(stringResource(R.string.conn_connect))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (state !is TvConnectionState.Connected) {
                HorizontalDivider()
                Text(stringResource(R.string.conn_help_title), style = MaterialTheme.typography.labelLarge)
                listOf(R.string.conn_help_1, R.string.conn_help_2, R.string.conn_help_3, R.string.conn_help_4).forEach { tip ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        Text(stringResource(tip), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }

            Text(stringResource(R.string.conn_how), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun TvRow(tv: TvDeviceInfo, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(tv.name, style = MaterialTheme.typography.titleSmall)
            Text(listOfNotNull(tv.host, tv.model).joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
