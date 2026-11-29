package dev.kicker.hometiles.sms

import android.content.ClipData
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kicker.hometiles.R
import dev.kicker.hometiles.actions.Intents
import dev.kicker.hometiles.ui.BigRow
import dev.kicker.hometiles.ui.Notice
import dev.kicker.hometiles.ui.dpSp
import dev.kicker.hometiles.ui.theme.LocalBigPalette
import kotlinx.coroutines.launch

/**
 * what can be done with one message (issue #29: links could not be opened, text not copied,
 * nothing deleted).
 *
 * a tap on the message opens this, not a long press: a long press is a gesture nobody sees
 * and the people this app is for do not find it. each choice is a row of its own.
 */
@Composable
fun MessageChoice(
    message: SmsMessage,
    canDelete: Boolean,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalBigPalette.current
    val scope = rememberCoroutineScope()
    // delete asks once more, the same way sending does: gone is gone.
    var asking by remember(message.id) { mutableStateOf(false) }
    BackHandler(onBack = onClose)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // the message itself on top, so one sees which one the choice is about.
        Text(
            text = message.body,
            color = palette.onBackground,
            fontSize = dpSp(18f),
            maxLines = 4,
            modifier = Modifier.padding(4.dp),
        )
        MessageLinks.find(message.body).forEach { link ->
            BigRow(
                label = stringResource(R.string.sms_open_link),
                secondary = link,
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                modifier = Modifier.heightIn(min = 72.dp),
                onClick = {
                    // without a browser Intents says so itself.
                    Intents.openLink(context, MessageLinks.openable(link))
                    onClose()
                },
            )
        }
        BigRow(
            label = stringResource(R.string.sms_copy),
            icon = Icons.Filled.ContentCopy,
            modifier = Modifier.heightIn(min = 72.dp),
            onClick = {
                copy(context, message.body)
                Notice.show(context, R.string.sms_copied)
                onClose()
            },
        )
        // without the role android does not let HomeTiles delete; a row that does nothing
        // would be worse than none.
        if (canDelete) {
            BigRow(
                label = stringResource(
                    if (asking) R.string.sms_delete_confirm else R.string.sms_delete,
                ),
                icon = Icons.Filled.Delete,
                surface = if (asking) palette.surfaceDanger else null,
                modifier = Modifier.heightIn(min = 72.dp),
                onClick = {
                    if (!asking) {
                        asking = true
                    } else {
                        scope.launch {
                            val gone = SmsRepository.get(context).delete(message.id)
                            if (gone) SmsRepository.notifyChanged()
                            else Notice.show(context, R.string.sms_delete_failed)
                            onClose()
                        }
                    }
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

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText(null, text))
}
