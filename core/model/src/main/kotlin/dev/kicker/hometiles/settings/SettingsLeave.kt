package dev.kicker.hometiles.settings

/**
 * whether the settings were left for another task, or only covered inside their own.
 *
 * [top] is the class at the top of the settings' task once they stop. still the settings
 * themselves ([self]): the whole task went back (home, recent apps). something else: a picker
 * or a dialog this screen opened. unknown: closed, because a pin that can be walked past is
 * worse than one asked again.
 */
object SettingsLeave {
    fun taskLeft(top: String?, self: String): Boolean = top == null || top == self
}
