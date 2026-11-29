package dev.kicker.hometiles.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.kicker.hometiles.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * "Sunday afternoon", the top line of a dementia clock (issue #28). the weekday comes from
 * the locale, the part of the day from a string of its own: german joins the two into one
 * word, russian puts a comma between them.
 */
@Composable
fun dayLine(now: Long, locale: Locale): String {
    val calendar = Calendar.getInstance().apply { timeInMillis = now }
    val weekday = SimpleDateFormat("EEEE", locale).format(Date(now))
    val text = stringResource(
        when (ClockFormat.dayPart(calendar.get(Calendar.HOUR_OF_DAY))) {
            DayPart.MORNING -> R.string.day_part_morning
            DayPart.AFTERNOON -> R.string.day_part_afternoon
            DayPart.EVENING -> R.string.day_part_evening
            DayPart.NIGHT -> R.string.day_part_night
        },
        weekday,
    )
    // french, italian and russian write the weekday small; at the head of a line it is not.
    return text.replaceFirstChar { it.titlecase(locale) }
}
