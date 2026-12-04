package com.zukydeveloper.kerbshield.ui.session

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zukydeveloper.kerbshield.R
import com.zukydeveloper.kerbshield.domain.CountdownFormatter
import com.zukydeveloper.kerbshield.ui.components.DetailRow
import com.zukydeveloper.kerbshield.ui.components.SecondaryActionButton
import com.zukydeveloper.kerbshield.ui.theme.SystemGreenDark
import com.zukydeveloper.kerbshield.ui.theme.SystemGreenLight
import kotlinx.coroutines.launch

@Composable
fun ActiveSessionScreen(
    onNavigateHome: () -> Unit,
    viewModel: ActiveSessionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.navigateHome.collect { onNavigateHome() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch { viewModel.onResume() }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = stringResource(R.string.active_session_title),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )

            Text(
                text = CountdownFormatter.countdownText(uiState.remaining),
                style = TextStyle(
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )

            Text(
                text = stringResource(R.string.active_session_subtitle),
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val startedAt = CountdownFormatter.startedAtText(uiState.sessionStartDate)
                if (startedAt != null) {
                    DetailRow(
                        label = stringResource(R.string.active_session_started_label),
                        value = startedAt,
                        icon = Icons.Outlined.Schedule,
                    )
                }

                DetailRow(
                    label = stringResource(R.string.active_session_notifications_label),
                    value = uiState.reminder.text,
                    icon = if (uiState.reminder.isOn) {
                        Icons.Filled.NotificationsActive
                    } else {
                        Icons.Filled.NotificationsOff
                    },
                    valueColor = if (uiState.reminder.isOn) {
                        if (isSystemInDarkTheme()) SystemGreenDark else SystemGreenLight
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )

                uiState.reminder.hint?.let { hint ->
                    Text(
                        text = hint,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            SecondaryActionButton(
                text = stringResource(R.string.active_session_cancel_button),
                onClick = viewModel::cancelSession,
            )
        }
    }
}
