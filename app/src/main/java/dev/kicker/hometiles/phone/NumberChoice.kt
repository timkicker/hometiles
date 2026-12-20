package dev.kicker.hometiles.phone

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.kicker.hometiles.R
import dev.kicker.hometiles.ui.BigRow
import dev.kicker.hometiles.ui.Notice
import dev.kicker.hometiles.ui.dpSp
import dev.kicker.hometiles.ui.theme.LocalBigPalette

/**
 * copy the typed number or paste one (issue #36). a screen of rows like [MessageChoice],
 * opened by the button beside the number: a long press on the number is a gesture nobody
 * sees.
 */
@Composable
fun NumberChoice(
    typed: String,
    canPaste: Boolean,
    onPaste: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalBigPalette.current
    BackHandler(onBack = onClose)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // the number itself on top, so one sees what the choice is about.
        if (typed.isNotEmpty()) {
            Text(
                text = PhoneNumbers.forTyping(typed),
                color = palette.onBackground,
                fontSize = dpSp(28f),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(4.dp),
            )
            BigRow(
                label = stringResource(R.string.dialer_copy),
                icon = Icons.Filled.ContentCopy,
                modifier = Modifier.heightIn(min = 72.dp),
                onClick = {
                    NumberClipboard.copy(context, typed)
                    Notice.show(context, R.string.dialer_copied)
                    onClose()
                },
            )
        }
        if (canPaste) {
            BigRow(
                label = stringResource(R.string.dialer_paste),
                icon = Icons.Filled.ContentPaste,
                modifier = Modifier.heightIn(min = 72.dp),
                onClick = {
                    pasteInto(context, onPaste)
                    onClose()
                },
            )
        }
        BigRow(
            label = stringResource(R.string.prev_screen),
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            modifier = Modifier.heightIn(min = 72.dp),
            onClick = onClose,
        )
    }
}

/** reads the clip only on the tap: android 12 and later say so every time it is read. */
fun pasteInto(context: Context, onPaste: (String) -> Unit) {
    val number = NumberClipboard.number(context)
    if (number == null) Notice.show(context, R.string.dialer_paste_none)
    else onPaste(number)
}

object NumberClipboard {
    private fun manager(context: Context) = context.getSystemService(ClipboardManager::class.java)

    fun copy(context: Context, number: String) {
        manager(context)?.setPrimaryClip(ClipData.newPlainText(null, number))
    }

    /**
     * whether there is text to paste, from the description alone: reading the clip itself
     * would make android 12 and later announce a paste nobody asked for, on every resume.
     */
    fun hasText(context: Context): Boolean {
        val description = manager(context)?.primaryClipDescription ?: return false
        return description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
            description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
    }

    fun number(context: Context): String? {
        val text = manager(context)?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(context)?.toString() ?: return null
        return PhoneNumbers.fromPasted(text)
    }
}
