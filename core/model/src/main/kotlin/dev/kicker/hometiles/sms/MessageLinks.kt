package dev.kicker.hometiles.sms

/**
 * the web addresses in a message, for the rows that open them (issue #29: links in a
 * message could not be opened at all).
 *
 * a row per address instead of tappable words: on a three inch screen a word is too small a
 * target, and a link opened by an accidental touch costs data.
 */
object MessageLinks {

    /** more rows would push copy and delete off the small screen. */
    const val MAX = 3

    private val address = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"']+""")

    /** trailing punctuation belongs to the sentence, not to the address. */
    private const val TRAILING = ".,;:!?)]}'\""

    fun find(body: String): List<String> =
        address.findAll(body)
            .map { it.value.trimEnd { c -> c in TRAILING } }
            .filter { it.length > 4 }
            .distinct()
            .take(MAX)
            .toList()

    /** what the browser gets: "www.example.org" alone is no address it can open. */
    fun openable(link: String): String =
        if (link.startsWith("www.", ignoreCase = true)) "https://$link" else link
}
