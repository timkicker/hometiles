package dev.kicker.hometiles.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import dev.kicker.hometiles.ui.theme.LocalCornerRadius
import dev.kicker.hometiles.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kicker.hometiles.info.BatteryInfo
import dev.kicker.hometiles.info.BatteryReading
import dev.kicker.hometiles.ui.theme.LocalBigPalette
import dev.kicker.hometiles.ui.theme.LocalTextScale
import java.text.SimpleDateFormat
import dev.kicker.hometiles.data.ClockDisplay
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.filled.Call
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import dev.kicker.hometiles.phone.CallActions
import dev.kicker.hometiles.phone.CallView
import kotlinx.coroutines.delay

/**
 * a bar over the grid with time, date and battery.
 *
 * one wants these permanently, but two whole tiles for them is a third of a 2x3 home
 * screen; as a row they cost about 70 dp. both blocks are left-aligned inside themselves,
 * so the row has the same reading edge as the tiles below (`PLAN.md` 3.0).
 */
@Composable
fun HomeHeader(
    battery: BatteryReading?,
    clock: ClockDisplay,
    clockScale: Float = 1.0f,
    modifier: Modifier = Modifier,
    call: CallView? = null,
    onCall: () -> Unit = {},
) {
    val palette = LocalBigPalette.current
    val scale = LocalTextScale.current
    val context = LocalContext.current
    val now = rememberNow()

    val locale = currentLocale()
    val twentyFourHour = remember(context) { DateFormat.is24HourFormat(context) }
    val timeFormat = remember(twentyFourHour, locale) {
        SimpleDateFormat(ClockFormat.timePattern(twentyFourHour), locale)
    }
    val datePattern = bestDatePattern(ClockFormat.dateSkeleton(clock, onTile = false), locale)
    val dateFormat = remember(locale, datePattern) {
        datePattern?.let { SimpleDateFormat(it, locale) }
    }

    val percent = battery?.let { BatteryInfo.percent(it) }
    val charging = battery?.let { BatteryInfo.isCharging(it) } ?: false
    val fraction = BatteryInfo.fraction(percent)
    val low = BatteryInfo.isLow(percent)

    // what the left column really keeps: screen minus outer and inner padding minus the
    // battery display on the right.
    val leftWidth = (
        LocalConfiguration.current.screenWidthDp - 2 * 8f - 2 * 12f -
            ClockFormat.batteryWidthDp(scale)
        ).coerceAtLeast(40f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            // the height grows with both the text size and the clock's own scale, or the
            // header cuts off its own line.
            .height(
                ClockFormat.headerHeightDp(
                    hasDate = ClockFormat.dateSkeleton(clock, onTile = false) != null,
                    textScale = scale,
                    clockScale = clockScale,
                ).dp,
            )
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            // a running call takes the header's place and size. a bar of its own above it
            // squeezed the whole grid (Tim, 14.12.2026).
            .then(
                if (call == null) {
                    Modifier.background(palette.emptyTile)
                } else {
                    Modifier
                        .background(palette.surfaceAccent.fill)
                        .focusBorder(RoundedCornerShape(LocalCornerRadius.current))
                        .clickable(onClick = onCall)
                },
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (call != null) {
            CallInHeader(call, leftWidth, scale, fraction)
            return@Row
        }
        Column(modifier = Modifier.weight(1f)) {
            if (ClockFormat.showsTime(clock, onTile = false)) {
                val time = timeFormat.format(Date(now))
                // the wish comes from the arithmetic, the measurement has the last word:
                // `clockSizeSp` estimates with an average character width, and that estimate
                // cut off the AM on the clock tile at 200 %.
                val clockStyle = tabularFigures().copy(fontWeight = FontWeight.Bold)
                Text(
                    text = time,
                    color = palette.onBackground,
                    fontSize = dpSp(
                        fittedSingleLineDp(
                            text = time,
                            style = clockStyle,
                            desiredDp = ClockFormat.clockSizeSp(
                                text = time,
                                availableDp = leftWidth,
                                textScale = scale,
                                clockScale = clockScale,
                            ),
                            maxWidth = leftWidth.dp,
                            minDp = 14f,
                        ),
                    ),
                    style = clockStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (dateFormat != null) {
                val date = dateFormat.format(Date(now))
                Text(
                    // the day clock puts "Sunday afternoon" before the short date.
                    text = if (ClockFormat.showsDayPart(clock)) "${dayLine(now, locale)}, $date" else date,
                    color = palette.onBackground,
                    fontSize = dpSp(14f * scale * ClockFormat.scale(clockScale)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // measured here too: the space on the right is reserved with the same
                // average character width as everywhere (`batteryWidthDp`), and 100 % is the
                // longest case. cut off, a number is no longer a number.
                val levelText = if (percent == null) "?" else "$percent %"
                val levelStyle = tabularFigures().copy(fontWeight = FontWeight.Bold)
                Text(
                    text = levelText,
                    color = if (low) palette.dangerText else palette.onBackground,
                    fontSize = dpSp(
                        fittedSingleLineDp(
                            text = levelText,
                            style = levelStyle,
                            desiredDp = 20f * scale,
                            maxWidth = (ClockFormat.batteryWidthDp(scale) - 20f * scale - 8f).dp,
                        ),
                    ),
                    style = levelStyle,
                    maxLines = 1,
                    softWrap = false,
                )
                // the bolt used to be an emoji and came from the system emoji font: a second
                // typeface in the middle of the header, in a colour of its own.
                if (charging) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = stringResource(R.string.battery_charging),
                        tint = if (low) palette.dangerText else palette.onBackground,
                        modifier = Modifier.padding(start = 4.dp).size(dpSp(20f * scale).value.dp),
                    )
                }
            }
            if (fraction != null) {
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .width(72.dp)
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        // from the tokens and not a fixed black, which would be a foreign
                        // body in the light theme.
                        .background(palette.onBackground.copy(alpha = 0.25f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction)
                            .clip(RoundedCornerShape(50))
                            .background(if (low) palette.danger else palette.onBackground),
                    )
                }
            }
        }
    }
}

/** who is on the line and for how long, where the clock and the battery stand otherwise. */
@Composable
private fun RowScope.CallInHeader(call: CallView, leftWidth: Float, scale: Float, fraction: Float?) {
    val palette = LocalBigPalette.current
    val ink = palette.surfaceAccent.ink
    // the clock above ticks by the minute, a call is counted in seconds.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(call.startedAtMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }
    Icon(
        imageVector = Icons.Filled.Call,
        contentDescription = null,
        tint = ink,
        modifier = Modifier.padding(end = 12.dp).size(dpSp(32f * scale).value.dp),
    )
    Column(modifier = Modifier.weight(1f)) {
        val title = stringResource(R.string.call_return)
        val titleStyle = TextStyle(fontWeight = FontWeight.Bold)
        Text(
            text = title,
            color = ink,
            fontSize = dpSp(
                fittedSingleLineDp(
                    text = title,
                    style = titleStyle,
                    desiredDp = 22f * scale,
                    maxWidth = (leftWidth - 44f * scale).coerceAtLeast(40f).dp,
                    minDp = 14f,
                ),
            ),
            style = titleStyle,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = CallActions.headline(call, stringResource(R.string.call_unknown)),
            color = ink,
            fontSize = dpSp(16f * scale),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Column(horizontalAlignment = Alignment.End) {
        val seconds = CallActions.durationSeconds(call, now)
        if (seconds != null) {
            val duration = CallActions.formatDuration(seconds)
            val durationStyle = tabularFigures().copy(fontWeight = FontWeight.Bold)
            Text(
                text = duration,
                color = ink,
                // the battery's room on the right, measured like the percent that stands there.
                fontSize = dpSp(
                    fittedSingleLineDp(
                        text = duration,
                        style = durationStyle,
                        desiredDp = 20f * scale,
                        maxWidth = ClockFormat.batteryWidthDp(scale).dp,
                    ),
                ),
                style = durationStyle,
                maxLines = 1,
                softWrap = false,
            )
        }
        // the battery stays in sight during a long call, as a bar only.
        if (fraction != null) {
            Box(
                Modifier
                    .padding(top = 4.dp)
                    .width(72.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ink.copy(alpha = 0.25f)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .clip(RoundedCornerShape(50))
                        .background(ink),
                )
            }
        }
    }
}
