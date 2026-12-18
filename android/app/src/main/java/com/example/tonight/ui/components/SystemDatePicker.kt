package com.example.tonight.ui.components

import android.app.DatePickerDialog
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@Composable
fun SystemDatePicker(
    @StringRes title: Int,
    initial: LocalDate,
    min: LocalDate?,
    max: LocalDate?,
    onDismiss: () -> Unit,
    onSelected: (LocalDate) -> Unit,
) {
    val baseContext = LocalContext.current
    val currentConfiguration = LocalConfiguration.current
    val context = remember(baseContext, currentConfiguration) {
        val configuration = Configuration(currentConfiguration)
        configuration.setLocale(Locale.forLanguageTag("ru-RU"))
        ContextThemeWrapper(baseContext, baseContext.theme).apply {
            applyOverrideConfiguration(configuration)
        }
    }
    val dismiss by rememberUpdatedState(onDismiss)
    val select by rememberUpdatedState(onSelected)

    DisposableEffect(context, title, initial, min, max) {
        val zone = ZoneId.systemDefault()
        val dialog = DatePickerDialog(
            context,
            { _, year, month, day -> select(LocalDate.of(year, month + 1, day)) },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth,
        )
        min?.let { dialog.datePicker.minDate = it.atStartOfDay(zone).toInstant().toEpochMilli() }
        max?.let { dialog.datePicker.maxDate = it.atStartOfDay(zone).toInstant().toEpochMilli() }
        dialog.setTitle(title)
        dialog.setOnCancelListener { dismiss() }
        dialog.show()
        onDispose { dialog.dismiss() }
    }
}
