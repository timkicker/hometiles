package dev.kicker.hometiles.sms

import android.Manifest
import dev.kicker.hometiles.ui.focusBorder
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.os.Build
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Intent
import android.database.ContentObserver
import android.provider.Telephony
import android.os.Bundle
import android.view.WindowManager
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import dev.kicker.hometiles.ui.ClockFormat
import dev.kicker.hometiles.ui.bestDatePattern
import dev.kicker.hometiles.ui.bigSp
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import dev.kicker.hometiles.ui.theme.LocalCornerRadius
import dev.kicker.hometiles.ui.HomeTilesActivity
import dev.kicker.hometiles.ui.currentLocale
import dev.kicker.hometiles.R
import dev.kicker.hometiles.contacts.ContactRepository
import dev.kicker.hometiles.data.ConfigStore
import dev.kicker.hometiles.phone.PhoneNumbers
import dev.kicker.hometiles.actions.SosMessage
import dev.kicker.hometiles.ui.BigHeading
import dev.kicker.hometiles.ui.firstEntryFocus
import dev.kicker.hometiles.ui.keyFirstOn
import dev.kicker.hometiles.actions.Intents
import dev.kicker.hometiles.ui.Notice
import dev.kicker.hometiles.ui.PermissionGate
import dev.kicker.hometiles.ui.PermissionState
import dev.kicker.hometiles.ui.BigRow
import dev.kicker.hometiles.ui.ScrollButtons
import dev.kicker.hometiles.ui.dpSp
import dev.kicker.hometiles.ui.theme.HomeTilesTheme
import dev.kicker.hometiles.ui.theme.LocalBigPalette
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.text.style.TextAlign
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * messages: the list of conversations, one conversation, and writing.
 *
 * reading works with READ_SMS without the default sms role. sending does too, but the sent
 * message then never reaches the database, which only the default app can write. the screen
 * says so instead of showing a message that is gone after a restart.
 */
class SmsActivity : HomeTilesActivity() {

    /**
     * the screen woke for a message by itself (full screen notice). until somebody touches
     * it, nobody has read anything: marking read at once cancelled the notice a second after
     * it began, its sound broke off and the message counted as read on a phone lying alone
     * on the table (issue #26, emulator api 35, 29.11.2026).
     */
    private var cameByItself = false
    private val touched = mutableStateOf(false)

    override fun onUserInteraction() {
        super.onUserInteraction()
        touched.value = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = ConfigStore.get(this)
        val repository = SmsRepository.get(this)
        val contacts = ContactRepository.get(this)

        val prefilledAddress = intent?.data?.schemeSpecificPart?.let(PhoneNumbers::clean)
        // from the notice about a new message: that conversation should open, not the list
        // in which it would have to be found first.
        val announcedNumber = intent?.getStringExtra(EXTRA_ADDRESS)
        // only when the notice itself took the screen. fixed in the manifest it would be a
        // different promise: then every conversation would lie over the lock screen.
        if (intent?.getBooleanExtra(EXTRA_FULL_SCREEN, false) == true) {
            showOverLockScreen()
            cameByItself = true
        }

        setContent {
            val config by store.config.collectAsStateWithLifecycle()
            val changes by SmsRepository.changes.collectAsStateWithLifecycle()
            // listen to the database, not only to ourselves: `changes` ticked only when
            // HomeTiles wrote, so a message deleted elsewhere stayed in this list until the app
            // was restarted.
            DisposableEffect(Unit) {
                val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) = SmsRepository.notifyChanged()
                }
                contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
                onDispose { contentResolver.unregisterContentObserver(observer) }
            }
            // the *system* grants the sms role and sends no result back. read once while
            // drawing, the hint would keep saying HomeTiles is not your messaging app right
            // after it was made one. see `HomeTilesActivity.resumes`.
            val holdsSmsRole = remember(resumes.intValue) { repository.isDefaultSmsApp() }
            var messages by remember { mutableStateOf<List<SmsMessage>>(emptyList()) }
            var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
            // saveable: turning the phone rebuilds the screen, and the open conversation with an
            // unsent draft fell back to the list. issue #1 made turning more common.
            var openThread by rememberSaveable { mutableStateOf<Long?>(null) }
            // who the first message just went to. see the effect further down.
            var justSentTo by rememberSaveable { mutableStateOf<String?>(null) }
            // a conversation with someone there is none with yet. this case used to lead
            // nowhere: the row had no action at all, and an smsto: link landed on the list.
            var openAddress by rememberSaveable { mutableStateOf<String?>(null) }
            // prefilled when another app handed us a message to send (reject a call with a
            // message). see RespondViaMessageService.
            var draft by rememberSaveable { mutableStateOf(intent?.getStringExtra(EXTRA_BODY).orEmpty()) }
            // `resumes` as the key: on a permanently refused permission this screen sends
            // people into the app settings, and nothing comes back from there.
var granted by remember(resumes.intValue) { mutableStateOf(repository.hasReadPermission()) }

            // no explainer screen: after a no, the list stays the place one looks.
            val askForNotices = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { }

            var deniedOnce by remember { mutableStateOf(false) }
            var canAskAgain by remember { mutableStateOf(true) }
            val ask = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { result ->
                granted = result
                if (!result) {
                    deniedOnce = true
                    canAskAgain = shouldShowRequestPermissionRationale(Manifest.permission.READ_SMS)
                }
            }

            // the system asks by itself on the first open, as expected. not after a refusal:
            // then the button stands there and the moment is the user's.
            LaunchedEffect(Unit) {
                if (!granted && !deniedOnce) ask.launch(Manifest.permission.READ_SMS)
            }

            // from android 13 on no notice may appear without this, and a new message would
            // arrive silently. the device runs 11, where installing grants it; asked anyway,
            // because the app should run on newer ones too.
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this@SmsActivity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    askForNotices.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            // while reading, the list does not say no messages yet: the load below fetches
            // the messages *and* all contacts, which takes visibly long at 338 contacts. a
            // true sentence at the wrong moment is a false statement.
            var loading by remember { mutableStateOf(true) }
            LaunchedEffect(granted, changes) {
                if (!granted) {
                    loading = false
                    return@LaunchedEffect
                }
                // filtered messages never reach the list. `PLAN.md` 4.7.
                messages = SmsFilter.apply(
                    repository.load(getString(dev.kicker.hometiles.core.system.R.string.mms_picture)),
                    config.sms.hiddenNumbers,
                    config.sms.hiddenWords,
                )
                names = contacts.load(resources).flatMap { contact ->
                    contact.numbers.map { PhoneNumbers.clean(it.number) to contact.name }
                }.toMap()
                loading = false
            }

            val threads = remember(messages, names) {
                SmsThreads.group(messages) { names[PhoneNumbers.clean(it)] }
            }

            // read is read, or the count beside the name would stand forever. the notice
            // goes with it: an open conversation has been seen. keyed on the unread count
            // too: a message that came in while the conversation stood open stayed unread,
            // and the tile kept counting it (user mail 14.11.2026, probe message on the
            // emulator). only while the screen is in front, or a message arriving behind the
            // home screen would count as read without anybody having seen it.
            val openUnread = threads.firstOrNull { it.threadId == openThread }?.unreadCount ?: 0
            val inFront = lifecycle.currentStateFlow.collectAsState().value.isAtLeast(Lifecycle.State.RESUMED)
            val someoneThere = !cameByItself || touched.value
            LaunchedEffect(openThread, openUnread, inFront, someoneThere) {
                val openId = openThread ?: return@LaunchedEffect
                if (!inFront) return@LaunchedEffect
                if (!someoneThere) return@LaunchedEffect
                if (repository.markRead(openId)) SmsRepository.notifyChanged()
                threads.firstOrNull { it.threadId == openId }?.let {
                    SmsNotifications.clear(this@SmsActivity, it.address)
                }
            }

            // only once the messages are there can the announced number be matched to a
            // conversation.
            /**
             * after the first message the new conversation is a real one.
             *
             * sending the first message to a number emptied the field and left the screen
             * *blank*: the message existed, but in a conversation this screen did not know,
             * because it still hung on the number. someone facing a blank screen after
             * sending sends it again.
             */
            LaunchedEffect(threads, justSentTo) {
                val number = justSentTo ?: return@LaunchedEffect
                val match = threads.firstOrNull {
                    PhoneNumbers.clean(it.address) == PhoneNumbers.clean(number)
                } ?: return@LaunchedEffect
                openThread = match.threadId
                openAddress = null
                justSentTo = null
            }

            LaunchedEffect(threads, announcedNumber) {
                val number = announcedNumber ?: return@LaunchedEffect
                if (openThread != null) return@LaunchedEffect
                val match = threads.firstOrNull {
                    PhoneNumbers.clean(it.address) == PhoneNumbers.clean(number)
                }
                if (match != null) {
                    openThread = match.threadId
                    // tapped, the notice has done its work. woken by itself, it is still
                    // ringing: the read effect takes it away once somebody touches the screen.
                    if (!cameByItself) SmsNotifications.clear(this@SmsActivity, number)
                } else {
                    // no conversation with this number yet, so a new one.
                    openAddress = number
                }
            }

            HomeTilesTheme(
                config.appearance.theme,
                config.appearance.textScale,
                haptics = config.behaviour.haptics,
                font = config.appearance.font,
                labelScale = config.appearance.labelScale,
                iconPercent = config.appearance.iconPercent,
                icons = config.appearance.icons,
                hideCutLabels = config.appearance.hideCutLabels,
                cornerRadiusDp = config.appearance.cornerRadiusDp,
            ) {
                val palette = LocalBigPalette.current
                // back closes the new conversation too, or it would lead out of the app
                // while something is visibly open.
                BackHandler(enabled = openThread != null || openAddress != null) {
                    openThread = null
                    openAddress = null
                }

                Box(
                    Modifier
                        .fillMaxSize()
                        .background(palette.background)
                        .safeDrawingPadding()
                        .padding(horizontal = 8.dp),
                ) {
                    val thread = openThread
                    val newNumber = openAddress
                    when {
                        !granted -> PermissionGate(
                            title = stringResource(R.string.messages),
                            explanation = stringResource(R.string.sms_permission),
                            blocked = PermissionState.blocked(deniedOnce, canAskAgain),
                            onAsk = { ask.launch(Manifest.permission.READ_SMS) },
                            onSettings = { Intents.appSettings(this@SmsActivity) },
                        )

                        thread != null -> Conversation(
                            messages = SmsThreads.conversation(messages, thread),
                            title = threads.firstOrNull { it.threadId == thread }
                                ?.titleOr(stringResource(R.string.call_unknown))
                                .orEmpty(),
                            draft = draft,
                            isDefaultApp = holdsSmsRole,
                            onDraft = { draft = it },
                            onSend = {
                                val address = messages.firstOrNull { it.threadId == thread }?.address
                                if (address != null) send(address, draft) { draft = "" }
                            },
                            conversationScale = config.sms.conversationScale,
                            confirmBeforeSending = config.sms.confirmBeforeSending,
                            sendButtonAbove = config.sms.sendButtonAbove,
                            sendButtonLarge = config.sms.sendButtonLarge,
                            showCost = config.sms.showCost,
                        )

                        newNumber != null -> Conversation(
                            messages = emptyList(),
                            title = PhoneNumbers.forDisplay(newNumber)
                                .ifBlank { stringResource(R.string.call_unknown) },
                            draft = draft,
                            isDefaultApp = holdsSmsRole,
                            onDraft = { draft = it },
                            onSend = {
                                send(newNumber, draft) {
                                    draft = ""
                                    justSentTo = newNumber
                                }
                            },
                            conversationScale = config.sms.conversationScale,
                            confirmBeforeSending = config.sms.confirmBeforeSending,
                            sendButtonAbove = config.sms.sendButtonAbove,
                            sendButtonLarge = config.sms.sendButtonLarge,
                            showCost = config.sms.showCost,
                        )

                        else -> ThreadList(
                            loading = loading,
                            threads = threads,
                            // once the conversation exists, this row is a second entry for
                            // the same person, one carrying the contact name and the other
                            // the number.
                            prefilled = prefilledAddress?.takeIf { number ->
                                threads.none { PhoneNumbers.clean(it.address) == PhoneNumbers.clean(number) }
                            },
                            scrollButtons = config.behaviour.accessibility.scrollButtons,
                            onOpen = { openThread = it },
                            keyFirst = keyFirstOn(config.behaviour.keyFirst),
                            onCompose = { number ->
                                val match = threads.firstOrNull {
                                    PhoneNumbers.clean(it.address) == PhoneNumbers.clean(number)
                                }
                                if (match != null) openThread = match.threadId
                                else openAddress = number
                            },
                        )
                    }
                }
            }
        }
    }

    companion object {
        /** the number whose conversation should open. see [dev.kicker.hometiles.notify.SmsNotifications]. */
        const val EXTRA_ADDRESS = "hometiles.sms.address"

        /** as a full-screen notice the message may show over the lock screen. */
        const val EXTRA_FULL_SCREEN = "hometiles.sms.fullscreen"

        /** prefilled text in the field. see [dev.kicker.hometiles.sms.RespondViaMessageService]. */
        const val EXTRA_BODY = "hometiles.sms.body"
    }

    private fun send(address: String, body: String, onSent: () -> Unit) {
        if (body.isBlank()) return
        val manager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            getSystemService(SmsManager::class.java)
        } else {
            // as in `Sos.smsManager`: before android 12 there is only `getDefault()`.
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        // write first, then send: the network receipt arrives seconds later and must say
        // *which* message failed, which needs the row to exist already. with the role,
        // android no longer stores the sent message itself.
        val row = if (SmsDelivery.mayWrite(Telephony.Sms.getDefaultSmsPackage(this), packageName)) {
            runCatching {
                contentResolver.insert(
                    Telephony.Sms.Sent.CONTENT_URI,
                    ContentValues().apply {
                        SmsOutbox.values(address, body, System.currentTimeMillis())
                            .forEach { (spalte, wert) ->
                                when (wert) {
                                    is Long -> put(spalte, wert)
                                    is Int -> put(spalte, wert)
                                    else -> put(spalte, wert.toString())
                                }
                            }
                    },
                )
            }.getOrNull()
        } else {
            null
        }

        // the receipt: without it, sent only meant the call had not thrown. also without the
        // role: then android files the message itself and marks a failure where this app
        // cannot read it, since without the role the provider shows only inbox and sent. such
        // a message vanished while the screen said sent (user mail 14.11.2026, emulator in
        // flight mode). only the last part says sent, or a long message says it three times.
        val stamp = row?.hashCode() ?: System.nanoTime().toInt()
        fun receipt(last: Boolean): PendingIntent = PendingIntent.getBroadcast(
            this,
            stamp * 2 + if (last) 1 else 0,
            Intent(this, SmsSentReceiver::class.java)
                .apply { row?.let { setData(it) } }
                .putExtra(SmsSentReceiver.EXTRA_LAST, last),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val sent = runCatching {
            val parts = manager.divideMessage(body)
            if (parts.size > 1) {
                // one receipt per part: a single refused part makes the message incomplete.
                manager.sendMultipartTextMessage(
                    address,
                    null,
                    parts,
                    ArrayList(List(parts.size) { receipt(it == parts.lastIndex) }),
                    null,
                )
            } else {
                manager.sendTextMessage(address, null, body, receipt(last = true), null)
            }
            true
        }.getOrDefault(false)

        if (sent) {
            SmsRepository.notifyChanged()
            onSent()
            // not sent yet: that is for the receipt to say.
            Notice.show(this, R.string.sms_sending)
        } else {
            // the call itself failed, so the row stands there for nothing.
            row?.let { runCatching { contentResolver.delete(it, null, null) } }
            SmsRepository.notifyChanged()
            // `runCatching` swallows every reason. the one that can be fixed is the missing
            // permission, where `sendTextMessage` throws a `SecurityException`; could not be
            // sent would be half an answer, since it does not say it hangs on something
            // grantable.
            //
            // no permission dialog from here: this place sends, it should not also procure
            // the right to. the sentence names the place, the person decides.
            val maySend = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.SEND_SMS,
            ) == PackageManager.PERMISSION_GRANTED
            Notice.show(
                this,
                if (maySend) R.string.sms_send_failed else R.string.sms_send_no_permission,
            )
        }
    }

    /**
     * let this conversation lie over the lock screen and wake the screen for it.
     *
     * the two methods arrived with android 8.1. on android 8.0 the same thing is asked for
     * with the two window flags they replaced, which are deprecated but still obeyed.
     */
    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            // deprecated since 8.1 in favour of the two methods above, and the only way
            // left on 8.0, which is the oldest android the app promises.
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
    }
}

@Composable
private fun ThreadList(
    threads: List<SmsThread>,
    /** still reading? then no messages yet is not true, only not there yet. */
    loading: Boolean,
    prefilled: String?,
    onCompose: (String) -> Unit,
    scrollButtons: Boolean,
    onOpen: (Long) -> Unit,
    /** see KeyFirst: no page title, the focus on the first entry. */
    keyFirst: Boolean = false,
) {
    val palette = LocalBigPalette.current
    val firstFocus = firstEntryFocus(keyFirst, prefilled != null || threads.isNotEmpty(), loading = loading)
    val locale = currentLocale()
    val format = remember(locale) {
        // parts instead of a fixed pattern; see bestDatePattern. "j" is the hour *in the
        // language's own spelling*, while "H" forces 24 hours: the same minute read
        // "5:39 PM" in the header and "17:39" in the list.
        SimpleDateFormat(bestDatePattern("EEEdMMMjmm", locale), locale)
    }
    val listState = rememberLazyListState()

    Column(modifier = firstFocus.screen) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            if (!keyFirst) item { BigHeading(stringResource(R.string.messages)) }
            if (prefilled != null) {
                item {
                    BigRow(
                        label = stringResource(R.string.sms_new_to, PhoneNumbers.forDisplay(prefilled)),
                        modifier = firstFocus.entry,
                        surface = palette.surfaceAccent,
                        onClick = { onCompose(prefilled) },
                    )
                }
            }
            if (threads.isEmpty()) {
                item {
                    Text(
                        text = stringResource(if (loading) R.string.sms_loading else R.string.sms_empty),
                        color = palette.onBackground,
                        fontSize = bigSp(17f),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
                    )
                }
            }
            itemsIndexed(threads, key = { _, it -> it.threadId }) { index, thread ->
                BigRow(
                    label = thread.titleOr(stringResource(R.string.call_unknown)) +
                        if (thread.hasUnread) " (${thread.unreadCount})" else "",
                    modifier = if (index == 0 && prefilled == null) firstFocus.entry else Modifier,
                    // without the bracketed count: it stands as a sentence in the state.
                    labelSpeech = thread.titleOr(stringResource(R.string.call_unknown)),
                    secondary = SmsThreads.preview(thread.lastMessage) + " · " +
                        format.format(Date(thread.lastMessage.timestamp)),
                    secondaryMaxLines = 1,
                    surface = if (thread.hasUnread) palette.surfaceAccent else palette.surfaceDefault,
                    // a bare (2) hung on the name, which read aloud is a number without a
                    // thing. the home screen tile long said two are unread.
                    state = if (thread.hasUnread) {
                        pluralStringResource(
                            R.plurals.a11y_unread,
                            thread.unreadCount,
                            thread.unreadCount,
                        )
                    } else {
                        null
                    },
                    onClick = { onOpen(thread.threadId) },
                )
            }
        }
        if (scrollButtons) {
            ScrollButtons(listState, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun Conversation(
    messages: List<SmsMessage>,
    title: String,
    draft: String,
    isDefaultApp: Boolean,
    onDraft: (String) -> Unit,
    onSend: () -> Unit,
    conversationScale: Float,
    confirmBeforeSending: Boolean,
    sendButtonAbove: Boolean,
    sendButtonLarge: Boolean,
    showCost: Boolean,
) {
    // the confirmation lives here and not in the config: it holds for this one draft.
    var asking by remember(draft) { mutableStateOf(false) }
    // a tap on a message opens what can be done with it (issue #29).
    var chosen by remember { mutableStateOf<SmsMessage?>(null) }
    chosen?.let { picked ->
        MessageChoice(message = picked, canDelete = isDefaultApp, onClose = { chosen = null })
        return
    }
    val scale = ConversationText.scale(conversationScale)
    val palette = LocalBigPalette.current
    val locale = currentLocale()
    // the same clock as in the header: a fixed "HH:mm" here put "2:30 PM" above and
    // "14:30" below on a phone set to twelve hours.
    val twelveHour = !android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    val timeFormat = remember(locale, twelveHour) {
        SimpleDateFormat(ClockFormat.timePattern(!twelveHour), locale)
    }
    val tagFormat = remember(locale) { SimpleDateFormat(bestDatePattern("EEEEdMMMM", locale), locale) }
    // the heading goes while the keyboard is open. measured at 200 % system font: heading
    // 63, field 92, send row 90 pixels, together more than is left above the keyboard, and
    // the send button was half covered. of the three the heading is the most dispensable:
    // one has just chosen whom to write to.
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!keyboardOpen) BigHeading(title)
        // a conversation starts at the bottom: opening at the top would mean scrolling to
        // the newest message, which is the reason for opening it.
        val listState = rememberLazyListState()
        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!isDefaultApp) {
                // honest instead of showing a message that is gone after a restart, but
                // *inside* the scroll and not above it: fixed, the hint took five lines at
                // 200 % and left two pixels of the conversation.
                item {
                    Text(
                        text = stringResource(R.string.sms_not_default),
                        color = palette.dangerText,
                        fontSize = bigSp(15f),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }
            itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                // the day over the first message of the day, not on every row.
                if (MessageStamps.startsNewDay(messages.getOrNull(index - 1)?.timestamp, message.timestamp)) {
                    Text(
                        text = tagFormat.format(Date(message.timestamp)),
                        color = palette.onBackground,
                        fontSize = dpSp(14f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                    )
                }
                // who wrote a message stands nowhere in the bubble: it hangs left or right
                // and carries one colour or the other, and read aloud both are nothing. "on
                // my way" without a sender is the opposite of itself.
                val who = stringResource(
                    if (message.incoming) R.string.a11y_message_in else R.string.a11y_message_out,
                )
                val stamp = if (message.failed) {
                    stringResource(R.string.sms_not_sent)
                } else {
                    timeFormat.format(Date(message.timestamp))
                }
                Box(
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$who: ${message.body}. $stamp"
                        }
                        .fillMaxWidth()
                        .padding(
                            start = if (message.incoming) 0.dp else 40.dp,
                            end = if (message.incoming) 40.dp else 0.dp,
                        )
                        .clip(RoundedCornerShape(LocalCornerRadius.current))
                        .focusBorder(RoundedCornerShape(LocalCornerRadius.current))
                        .clickable { chosen = message }
                        .background(
                            when {
                                // a message that did not arrive must not look like one that
                                // did: otherwise the only difference is that no answer comes.
                                message.failed -> palette.surfaceDanger.fill
                                message.incoming -> palette.emptyTile
                                else -> palette.surfaceAccent.fill
                            },
                        )
                        .padding(12.dp),
                ) {
                    Column {
                        // the picture goes through coil, like the caller photo: it scales to
                        // the box instead of holding the full sized bitmap.
                        message.imageUri?.let { picture ->
                            AsyncImage(
                                model = picture,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .clip(RoundedCornerShape(LocalCornerRadius.current))
                                    .padding(bottom = 8.dp),
                            )
                        }
                        Text(
                            text = message.body,
                            color = when {
                                message.failed -> palette.surfaceDanger.ink
                                message.incoming -> palette.onBackground
                                else -> palette.surfaceAccent.ink
                            },
                            fontSize = dpSp(18f * scale),
                        )
                        // the time under each message: just now or last week is the whole
                        // difference for "on my way". for one that never went out, that
                        // stands instead: the time of a message that never was says nothing.
                        Text(
                            text = if (message.failed) {
                                stringResource(R.string.sms_not_sent)
                            } else {
                                timeFormat.format(Date(message.timestamp))
                            },
                            color = when {
                                message.failed -> palette.surfaceDanger.ink
                                message.incoming -> palette.onBackground
                                else -> palette.surfaceAccent.ink
                            },
                            fontSize = dpSp(13f * scale),
                        )
                    }
                }
            }
        }
        val field = @Composable {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraft,
                textStyle = TextStyle(fontSize = bigSp(18f)),
                modifier = Modifier.fillMaxWidth().focusBorder(RoundedCornerShape(LocalCornerRadius.current)),
            )
        }
        val sendButton = @Composable {
            BigRow(
                label = if (asking) {
                    stringResource(R.string.sms_send_confirm)
                } else {
                    stringResource(R.string.sms_send)
                },
                secondary = when {
                    asking -> stringResource(R.string.sms_send_confirm_hint)
                    // the cost line can be switched off (issue #22).
                    draft.isNotBlank() && showCost -> pluralStringResource(
                        R.plurals.sms_parts,
                        SosMessage.partsNeeded(draft),
                        SosMessage.partsNeeded(draft),
                    )
                    else -> null
                },
                icon = Icons.AutoMirrored.Filled.Send,
                // with nothing written, this is not a button.
                //
                // `send` refuses an empty message, which was right but invisible: the button
                // stood in full accent colour, one tapped, and *nothing happened silently*.
                // see `BigRow` on rows with an empty action.
                surface = when {
                    asking -> palette.surfaceDanger
                    draft.isBlank() -> palette.surfaceDefault
                    else -> palette.surfaceAccent
                },
                modifier = if (sendButtonLarge) Modifier.height(96.dp) else Modifier,
                onClick = if (draft.isBlank()) {
                    null
                } else {
                    {
                        // ask first, then send. a question about an empty message would be
                        // one without a consequence, and cannot arise here.
                        if (confirmBeforeSending && !asking) {
                            asking = true
                        } else {
                            asking = false
                            onSend()
                        }
                    }
                },
            )
        }
        if (sendButtonAbove) {
            sendButton()
            field()
        } else {
            field()
            sendButton()
        }
    }

}
