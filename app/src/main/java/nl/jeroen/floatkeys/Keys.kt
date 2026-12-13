package nl.jeroen.floatkeys

import android.content.Context
import android.view.KeyEvent

/** One button on the bar: either a real key code or literal text. */
data class KeyDef(val label: String, val keyCode: Int?, val text: String?)

object Keys {
    const val PREFS = "floatkeys"
    const val K_KEYS = "keys"
    const val K_SIZE = "size"
    const val K_ALPHA = "alpha"
    const val DEFAULT_KEYS = "SPACE, @, TAB, ESC, ENTER"

    private val named = mapOf(
        "SPACE" to ("␣" to KeyEvent.KEYCODE_SPACE),
        "TAB" to ("Tab" to KeyEvent.KEYCODE_TAB),
        "ESC" to ("Esc" to KeyEvent.KEYCODE_ESCAPE),
        "ESCAPE" to ("Esc" to KeyEvent.KEYCODE_ESCAPE),
        "ENTER" to ("⏎" to KeyEvent.KEYCODE_ENTER),
        "BKSP" to ("⌫" to KeyEvent.KEYCODE_DEL),
        "BACKSPACE" to ("⌫" to KeyEvent.KEYCODE_DEL),
        "DEL" to ("Del" to KeyEvent.KEYCODE_FORWARD_DEL),
        "UP" to ("↑" to KeyEvent.KEYCODE_DPAD_UP),
        "DOWN" to ("↓" to KeyEvent.KEYCODE_DPAD_DOWN),
        "LEFT" to ("←" to KeyEvent.KEYCODE_DPAD_LEFT),
        "RIGHT" to ("→" to KeyEvent.KEYCODE_DPAD_RIGHT),
        "HOME" to ("Home" to KeyEvent.KEYCODE_MOVE_HOME),
        "END" to ("End" to KeyEvent.KEYCODE_MOVE_END),
        "PGUP" to ("PgUp" to KeyEvent.KEYCODE_PAGE_UP),
        "PGDN" to ("PgDn" to KeyEvent.KEYCODE_PAGE_DOWN),
    ) + (1..12).associate { "F$it" to ("F$it" to (KeyEvent.KEYCODE_F1 + it - 1)) }

    /** Comma-separated list; known names become key presses, anything else is typed as text. */
    fun parse(spec: String): List<KeyDef> = spec.split(",").mapNotNull { raw ->
        val t = raw.trim()
        if (t.isEmpty()) return@mapNotNull null
        named[t.uppercase()]?.let { (label, code) -> KeyDef(label, code, null) } ?: KeyDef(t, null, t)
    }

    fun load(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
