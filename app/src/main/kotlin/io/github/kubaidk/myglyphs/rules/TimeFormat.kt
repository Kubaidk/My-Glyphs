package io.github.kubaidk.myglyphs.rules

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Minutes after midnight as a time, following the phone's 12/24-hour setting. */
@Composable
fun formatMinuteOfDay(minute: Int): String {
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "H:mm" else "h:mm a"
    return LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofPattern(pattern))
}
