package app.pwhs.blockads.ui.firewall.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pwhs.blockads.R
import app.pwhs.blockads.data.entities.FirewallRule
import app.pwhs.blockads.ui.component.LiquidGlassSwitch
import app.pwhs.blockads.ui.theme.TextSecondary
import app.pwhs.blockads.utils.FirewallScheduleTimes
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

private val scheduleDayOptions = listOf(
    Calendar.MONDAY to FirewallRule.DAY_MONDAY,
    Calendar.TUESDAY to FirewallRule.DAY_TUESDAY,
    Calendar.WEDNESDAY to FirewallRule.DAY_WEDNESDAY,
    Calendar.THURSDAY to FirewallRule.DAY_THURSDAY,
    Calendar.FRIDAY to FirewallRule.DAY_FRIDAY,
    Calendar.SATURDAY to FirewallRule.DAY_SATURDAY,
    Calendar.SUNDAY to FirewallRule.DAY_SUNDAY
)

private data class ScheduleTimeEdit(val calendarDay: Int, val isStart: Boolean)

@Composable
internal fun FirewallScheduleEditor(
    rule: FirewallRule,
    onEnabledChange: (Boolean) -> Unit,
    onDayChange: (Int, Boolean) -> Unit,
    onTimeChange: (Int, Boolean, Int, Int) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.firewall_schedule),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = stringResource(R.string.firewall_schedule_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                LiquidGlassSwitch(
                    checked = rule.scheduleEnabled,
                    onCheckedChange = onEnabledChange,
                )
            }

            AnimatedVisibility(visible = rule.scheduleEnabled) {
                var editingTime by remember(rule.packageName) {
                    mutableStateOf<ScheduleTimeEdit?>(null)
                }
                val locale = LocalConfiguration.current.locales[0]
                val fullDayNames = remember(locale) { DateFormatSymbols.getInstance(locale).weekdays }

                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.firewall_schedule_days),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val fullDayNames = DateFormatSymbols.getInstance(locale).weekdays
                    scheduleDayOptions.forEach { (calendarDay, dayMask) ->
                        val dayName = fullDayNames.getOrNull(calendarDay).orEmpty()
                        val window = FirewallScheduleTimes.getForDay(rule, calendarDay)
                        val startTime = String.format(Locale.US, "%02d:%02d", window.startHour, window.startMinute)
                        val endTime = String.format(Locale.US, "%02d:%02d", window.endHour, window.endMinute)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = (rule.scheduleDays and dayMask) != 0,
                                onCheckedChange = { onDayChange(dayMask, it) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .scale(1.2f)
                                    .semantics {
                                        contentDescription = dayName
                                    }
                            )
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ScheduleTimeValue(
                                time = startTime,
                                description = stringResource(
                                    R.string.firewall_schedule_start_for,
                                    dayName,
                                    startTime
                                ),
                                onClick = {
                                    editingTime = ScheduleTimeEdit(calendarDay, isStart = true)
                                }
                            )
                            Text(
                                text = "–",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            ScheduleTimeValue(
                                time = endTime,
                                description = stringResource(
                                    R.string.firewall_schedule_end_for,
                                    dayName,
                                    endTime
                                ),
                                onClick = {
                                    editingTime = ScheduleTimeEdit(calendarDay, isStart = false)
                                }
                            )
                        }
                    }
                }

                editingTime?.let { edit ->
                    val dayName = fullDayNames.getOrNull(edit.calendarDay).orEmpty()
                    val window = FirewallScheduleTimes.getForDay(rule, edit.calendarDay)
                    ScheduleTimePickerDialog(
                        initialHour = if (edit.isStart) window.startHour else window.endHour,
                        initialMinute = if (edit.isStart) window.startMinute else window.endMinute,
                        title = stringResource(
                            R.string.firewall_schedule_edit_time_title,
                            stringResource(
                                if (edit.isStart) R.string.firewall_schedule_from
                                else R.string.firewall_schedule_to
                            ),
                            dayName
                        ),
                        onConfirm = { hour, minute ->
                            onTimeChange(edit.calendarDay, edit.isStart, hour, minute)
                            editingTime = null
                        },
                        onDismiss = { editingTime = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleTimeValue(
    time: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Text(
            text = time,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    title: String,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            TimePicker(state = timePickerState)
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(timePickerState.hour, timePickerState.minute) }) {
                Text(
                    text = stringResource(android.R.string.ok),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel))
            }
        }
    )
}

internal fun FirewallRule.withTime(day: Int, isStart: Boolean, hour: Int, minute: Int): FirewallRule {
    val current = FirewallScheduleTimes.getForDay(this, day)
    val window = if (isStart) {
        current.copy(startHour = hour, startMinute = minute)
    } else {
        current.copy(endHour = hour, endMinute = minute)
    }
    return copy(scheduleDayOverrides = FirewallScheduleTimes.setForDay(scheduleDayOverrides, day, window))
}
