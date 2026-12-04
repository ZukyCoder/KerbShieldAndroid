package com.zukydeveloper.kerbshield.ui.permission

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zukydeveloper.kerbshield.R
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionState
import com.zukydeveloper.kerbshield.ui.components.PrimaryActionButton
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionSheet(
    onDecision: (NotificationPermissionState) -> Unit,
    onDismiss: () -> Unit,
    onClose: () -> Unit,
    viewModel: PermissionViewModel = hiltViewModel(),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val isRequesting by viewModel.isRequesting.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        scope.launch { onDecision(viewModel.completeRequest(granted)) }
    }

    LaunchedEffect(Unit) {
        val resolved = viewModel.refreshStatus()
        if (resolved != NotificationPermissionState.NotDetermined) onDecision(resolved)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            // While the system dialog is in flight the launcher callback is authoritative.
            if (isRequesting) return@launch
            val resolved = viewModel.refreshStatus()
            if (resolved != NotificationPermissionState.NotDetermined) onDecision(resolved)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            val titleRes = when (status) {
                NotificationPermissionState.NotDetermined -> R.string.permission_title
                NotificationPermissionState.Denied -> R.string.alert_title_notifications_off
                NotificationPermissionState.Authorized -> R.string.permission_title_enabled
            }
            val messageRes = when (status) {
                NotificationPermissionState.NotDetermined -> R.string.permission_message
                NotificationPermissionState.Denied -> R.string.alert_message
                NotificationPermissionState.Authorized -> R.string.permission_message_enabled
            }

            Text(
                text = stringResource(titleRes),
                modifier = Modifier.fillMaxWidth(),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(messageRes),
                modifier = Modifier.fillMaxWidth(),
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (status) {
                NotificationPermissionState.NotDetermined -> {
                    PrimaryActionButton(
                        text = stringResource(R.string.button_enable),
                        enabled = !isRequesting,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                viewModel.setRequesting(true)
                                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                scope.launch { onDecision(viewModel.refreshStatus()) }
                            }
                        },
                    )
                    TextAction(
                        text = stringResource(R.string.button_dismiss),
                        onClick = onDismiss,
                    )
                }

                NotificationPermissionState.Denied -> {
                    PrimaryActionButton(
                        text = stringResource(R.string.button_open_settings),
                        onClick = viewModel::openSettings,
                    )
                    TextAction(
                        text = stringResource(R.string.button_dismiss),
                        onClick = onDismiss,
                    )
                }

                NotificationPermissionState.Authorized -> {
                    PrimaryActionButton(
                        text = stringResource(R.string.button_done),
                        onClick = onClose,
                    )
                }
            }
        }
    }
}

@Composable
private fun TextAction(text: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        Text(
            text = text,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
