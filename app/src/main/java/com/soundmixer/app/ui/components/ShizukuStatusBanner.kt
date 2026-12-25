package com.soundmixer.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.soundmixer.app.R
import com.soundmixer.app.shizuku.ShizukuStatus

@Composable
fun ShizukuStatusBanner(
    status: ShizukuStatus,
    onRequestPermission: () -> Unit,
    onOpenShizuku: () -> Unit,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (status) {
        is ShizukuStatus.Connected -> MaterialTheme.colorScheme.secondaryContainer
        is ShizukuStatus.Connecting -> MaterialTheme.colorScheme.surfaceVariant
        is ShizukuStatus.PermissionRequired -> MaterialTheme.colorScheme.tertiaryContainer
        is ShizukuStatus.NotRunning,
        is ShizukuStatus.NotInstalled,
        is ShizukuStatus.Error,
        -> MaterialTheme.colorScheme.errorContainer
    }

    val contentColor = when (status) {
        is ShizukuStatus.Connected -> MaterialTheme.colorScheme.onSecondaryContainer
        is ShizukuStatus.Connecting -> MaterialTheme.colorScheme.onSurfaceVariant
        is ShizukuStatus.PermissionRequired -> MaterialTheme.colorScheme.onTertiaryContainer
        is ShizukuStatus.NotRunning,
        is ShizukuStatus.NotInstalled,
        is ShizukuStatus.Error,
        -> MaterialTheme.colorScheme.onErrorContainer
    }

    val message = when (status) {
        is ShizukuStatus.Connected -> stringResource(R.string.shizuku_status_connected, status.serviceUid)
        is ShizukuStatus.Connecting -> stringResource(R.string.shizuku_status_connecting)
        is ShizukuStatus.PermissionRequired -> stringResource(R.string.shizuku_status_permission_needed)
        is ShizukuStatus.NotRunning -> stringResource(R.string.shizuku_status_not_running)
        is ShizukuStatus.NotInstalled -> stringResource(R.string.shizuku_status_not_installed)
        is ShizukuStatus.Error -> stringResource(R.string.shizuku_status_error, status.message)
    }

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                when (status) {
                    is ShizukuStatus.Connected -> Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    is ShizukuStatus.Connecting -> CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                    is ShizukuStatus.PermissionRequired -> Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            when (status) {
                is ShizukuStatus.PermissionRequired -> {
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(stringResource(R.string.action_grant_shizuku))
                    }
                }
                is ShizukuStatus.NotRunning,
                is ShizukuStatus.NotInstalled,
                -> {
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onOpenShizuku,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(stringResource(R.string.action_open_shizuku))
                    }
                }
                is ShizukuStatus.Error -> {
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onReconnect,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(stringResource(R.string.action_reconnect))
                    }
                }
                else -> Unit
            }
        }
    }
}
