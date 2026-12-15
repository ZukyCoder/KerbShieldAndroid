package com.zukydeveloper.kerbshield.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zukydeveloper.kerbshield.R
import com.zukydeveloper.kerbshield.ui.components.ParkingStatusCard
import com.zukydeveloper.kerbshield.ui.components.PrimaryActionButton
import com.zukydeveloper.kerbshield.ui.components.SecondaryActionButton
import com.zukydeveloper.kerbshield.ui.permission.PermissionSheet
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onCheckRules: () -> Unit,
    onOpenActiveSession: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.runRefreshLoop()
    }
    // LifecycleEventEffect also fires for the initial resume, so one handler covers both
    // entering the screen and returning to the app.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch { viewModel.onResume() }
    }
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                HomeEvent.OpenActiveSession -> onOpenActiveSession()
            }
        }
    }

    val session = uiState.session
    if (session == null) {
        // Hydration gate: never flash the "no rule" state before restored data arrives.
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }

    Scaffold { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val cardHeight = maxHeight * 0.35f
            val iconSize = maxHeight * 0.12f

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_title),
                    modifier = Modifier.padding(16.dp),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(Modifier.weight(1f))

                ParkingStatusCard(
                    canPark = session.canPark,
                    height = cardHeight,
                    iconSize = iconSize,
                )

                Spacer(Modifier.weight(1f))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrimaryActionButton(
                        text = stringResource(R.string.button_check_rules),
                        onClick = onCheckRules,
                    )

                    if (session.isSessionActive) {
                        PrimaryActionButton(
                            text = stringResource(R.string.button_resume),
                            onClick = viewModel::resumeSession,
                        )
                    } else {
                        PrimaryActionButton(
                            text = stringResource(R.string.button_start),
                            onClick = viewModel::startParking,
                            enabled = session.canPark == true &&
                                session.restrictionStartDate != null,
                        )
                    }

                    if (session.rule != null) {
                        SecondaryActionButton(
                            text = stringResource(R.string.button_clear_rule),
                            onClick = viewModel::clearRule,
                            fontSize = 16.sp,
                        )
                    }
                }

                Spacer(Modifier.weight(1f))
            }
        }
    }

    if (uiState.showPermissionSheet) {
        PermissionSheet(
            onDecision = viewModel::onPermissionDecision,
            onDismiss = viewModel::onPermissionDismissed,
            onClose = viewModel::onPermissionClosed,
        )
    }

    if (uiState.showDeniedAlert) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeniedAlert,
            title = { Text(stringResource(R.string.alert_title_notifications_off)) },
            text = { Text(stringResource(R.string.alert_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissDeniedAlert()
                        viewModel.openSettings()
                    },
                ) {
                    Text(stringResource(R.string.button_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeniedAlert) {
                    Text(stringResource(R.string.button_dismiss))
                }
            },
        )
    }

    if (uiState.showNoRestrictionAlert) {
        AlertDialog(
            onDismissRequest = viewModel::dismissNoRestrictionAlert,
            title = { Text(stringResource(R.string.alert_title_no_restrictions)) },
            text = { Text(stringResource(R.string.alert_message_no_restrictions)) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissNoRestrictionAlert) {
                    Text(stringResource(R.string.button_ok))
                }
            },
        )
    }
}
