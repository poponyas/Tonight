package com.example.tonight.feature.feed.presentation.activity_form

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId

@Composable
internal fun ActivityDateTimePicker(
    @StringRes title: Int,
    initial: OffsetDateTime,
    zone: ZoneId,
    onDismiss: () -> Unit,
    onSelected: (OffsetDateTime?) -> Unit,
) {
    val context = LocalContext.current
    val initialLocal = initial.atZoneSameInstant(zone)
    var selectedDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val dismiss by rememberUpdatedState(onDismiss)
    val select by rememberUpdatedState(onSelected)
    val day = selectedDay

    if (day == null) {
        DisposableEffect(context, title, initialLocal) {
            val today = LocalDate.now(zone)
            val initialDay = maxOf(initialLocal.toLocalDate(), today)
            val dialog = DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    selectedDay = LocalDate.of(year, month + 1, dayOfMonth).toEpochDay()
                },
                initialDay.year,
                initialDay.monthValue - 1,
                initialDay.dayOfMonth,
            )
            val pickerZone = ZoneId.systemDefault()
            dialog.datePicker.minDate = today.atStartOfDay(pickerZone).toInstant().toEpochMilli()
            dialog.setOnCancelListener { dismiss() }
            dialog.show()
            onDispose { dialog.dismiss() }
        }
    } else {
        DisposableEffect(context, title, day, initialLocal) {
            val dialog = TimePickerDialog(
                context,
                { _, hour, minute ->
                    val localDateTime = LocalDate.ofEpochDay(day).atTime(LocalTime.of(hour, minute))
                    val offset = zone.rules.getValidOffsets(localDateTime).firstOrNull()
                    select(offset?.let { OffsetDateTime.of(localDateTime, it) })
                },
                initialLocal.hour,
                initialLocal.minute,
                true,
            )
            dialog.setTitle(title)
            dialog.setOnCancelListener { dismiss() }
            dialog.show()
            onDispose { dialog.dismiss() }
        }
    }
}
