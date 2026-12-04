package com.zukydeveloper.kerbshield.ui.rules

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zukydeveloper.kerbshield.R
import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.Weekday
import com.zukydeveloper.kerbshield.ui.components.InlineValidationError
import com.zukydeveloper.kerbshield.ui.components.PrimaryActionButton
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private enum class TimeField { START, END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleSetupScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: RuleSetupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf<TimeField?>(null) }

    LaunchedEffect(Unit) {
        viewModel.saved.collect { onSaved() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.rule_setup_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            SectionHeader(stringResource(R.string.rule_setup_section_days))

            Weekday.entries.forEach { day ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.toggleDay(day) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(day.labelRes),
                        modifier = Modifier.weight(1f),
                        fontSize = 16.sp,
                    )
                    Switch(
                        checked = day in state.selectedDays,
                        onCheckedChange = null,
                    )
                }
            }

            if (state.validationError == ParkingRule.ValidationError.NoSelectedDays) {
                InlineValidationError(
                    text = stringResource(R.string.rule_setup_error_no_days),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            HorizontalDivider()
            SectionHeader(stringResource(R.string.rule_setup_section_times))

            TimeRow(
                label = stringResource(R.string.rule_setup_from),
                minutes = state.startMinutes,
                onClick = { picker = TimeField.START },
            )
            TimeRow(
                label = stringResource(R.string.rule_setup_to),
                minutes = state.endMinutes,
                onClick = { picker = TimeField.END },
            )

            if (state.validationError == ParkingRule.ValidationError.EmptyTimeWindow) {
                InlineValidationError(
                    text = stringResource(R.string.rule_setup_error_same_time),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            HorizontalDivider()

            PrimaryActionButton(
                text = stringResource(R.string.rule_setup_review_button),
                onClick = viewModel::submit,
                enabled = !state.isSubmitting,
                fontSize = 16.sp,
                modifier = Modifier.padding(16.dp),
            )
        }
    }

    picker?.let { field ->
        val initial = if (field == TimeField.START) state.startMinutes else state.endMinutes
        TimePickerDialog(
            initialMinutes = initial,
            onDismiss = { picker = null },
            onConfirm = { minutes ->
                if (field == TimeField.START) {
                    viewModel.setStartMinutes(minutes)
                } else {
                    viewModel.setEndMinutes(minutes)
                }
                picker = null
            },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun TimeRow(label: String, minutes: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 16.sp)
        Text(
            text = formatMinutes(minutes),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val pickerState = rememberTimePickerState(
        initialHour = initialMinutes / 60,
        initialMinute = initialMinutes % 60,
        is24Hour = android.text.format.DateFormat.is24HourFormat(
            androidx.compose.ui.platform.LocalContext.current,
        ),
    )

    Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TimePicker(state = pickerState)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.button_cancel))
                    }
                    TextButton(
                        onClick = { onConfirm(pickerState.hour * 60 + pickerState.minute) },
                    ) {
                        Text(stringResource(R.string.button_ok))
                    }
                }
            }
        }
    }
}

private fun formatMinutes(minutes: Int): String =
    LocalTime.of(minutes / 60, minutes % 60).format(
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()),
    )

private val Weekday.labelRes: Int
    @StringRes get() = when (this) {
        Weekday.SUNDAY -> R.string.weekday_sunday
        Weekday.MONDAY -> R.string.weekday_monday
        Weekday.TUESDAY -> R.string.weekday_tuesday
        Weekday.WEDNESDAY -> R.string.weekday_wednesday
        Weekday.THURSDAY -> R.string.weekday_thursday
        Weekday.FRIDAY -> R.string.weekday_friday
        Weekday.SATURDAY -> R.string.weekday_saturday
    }
