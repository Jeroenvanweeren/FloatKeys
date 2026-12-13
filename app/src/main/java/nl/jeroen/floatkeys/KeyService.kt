package nl.jeroen.floatkeys

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView

class KeyService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var wm: WindowManager
    private var bar: LinearLayout? = null
    private var collapsed = false
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        // Never take focus, so the app you are typing in keeps its keyboard and cursor.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START; x = 40; y = 400 }

    override fun onServiceConnected() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val prefs = Keys.load(this)
        params.x = prefs.getInt("x", 40); params.y = prefs.getInt("y", 400)
        prefs.registerOnSharedPreferenceChangeListener(this)
        buildBar()
    }

    override fun onSharedPreferenceChanged(p: SharedPreferences?, key: String?) {
        if (key == Keys.K_KEYS || key == Keys.K_SIZE || key == Keys.K_ALPHA) buildBar()
    }

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun bg(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(10).toFloat() }

    private fun buildBar() {
        bar?.let { runCatching { wm.removeView(it) } }
        val prefs = Keys.load(this)
        val size = prefs.getInt(Keys.K_SIZE, 48)
        val alpha = prefs.getInt(Keys.K_ALPHA, 90) / 100f
        val keys = Keys.parse(prefs.getString(Keys.K_KEYS, Keys.DEFAULT_KEYS) ?: Keys.DEFAULT_KEYS)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = bg(Color.argb(200, 30, 30, 30))
            setPadding(dp(4), dp(4), dp(4), dp(4))
            this.alpha = alpha
        }
        // Drag handle: drag to move, tap to collapse/expand.
        val handle = TextView(this).apply {
            text = "⠿"; setTextColor(Color.LTGRAY); textSize = size / 2.6f
            gravity = Gravity.CENTER; minWidth = dp(size * 2 / 3); minHeight = dp(size)
        }
        handle.setOnTouchListener(DragListener())
        layout.addView(handle)

        val buttons = keys.map { k ->
            TextView(this).apply {
                text = k.label; setTextColor(Color.WHITE); textSize = size / 3.2f
                gravity = Gravity.CENTER; minWidth = dp(size); minHeight = dp(size)
                setPadding(dp(8), 0, dp(8), 0)
                background = bg(Color.argb(255, 70, 70, 70))
                setOnClickListener { send(k) }
            }
        }
        buttons.forEach { b ->
            layout.addView(b, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { marginStart = dp(4) })
            b.visibility = if (collapsed) View.GONE else View.VISIBLE
        }
        bar = layout
        wm.addView(layout, params)
    }

    private inner class DragListener : View.OnTouchListener {
        private var sx = 0f; private var sy = 0f; private var px = 0; private var py = 0; private var moved = false
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; px = params.x; py = params.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - sx; val dy = e.rawY - sy
                    if (Math.abs(dx) + Math.abs(dy) > dp(6)) moved = true
                    if (moved) { params.x = px + dx.toInt(); params.y = py + dy.toInt(); bar?.let { wm.updateViewLayout(it, params) } }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) Keys.load(this@KeyService).edit().putInt("x", params.x).putInt("y", params.y).apply()
                    else { collapsed = !collapsed; buildBar() }
                }
            }
            return true
        }
    }

    /** Send one key to whatever app currently has the text cursor. */
    private fun send(k: KeyDef) {
        // Android 13+: talk to the focused editor directly, like a keyboard does.
        if (Build.VERSION.SDK_INT >= 33) {
            val ic = inputMethod?.currentInputConnection
            if (ic != null) {
                if (k.text != null) { ic.commitText(k.text, 1, null); return }
                val code = k.keyCode!!
                val now = SystemClock.uptimeMillis()
                ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
                ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
                return
            }
        }
        // Fallbacks when no text field is active (or on older Android).
        val node = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        when {
            k.keyCode == KeyEvent.KEYCODE_ESCAPE -> performGlobalAction(GLOBAL_ACTION_BACK)
            node == null -> Unit
            k.keyCode == KeyEvent.KEYCODE_ENTER && Build.VERSION.SDK_INT >= 30 ->
                node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            k.text != null || k.keyCode == KeyEvent.KEYCODE_SPACE -> insertText(node, k.text ?: " ")
            k.keyCode == KeyEvent.KEYCODE_TAB -> insertText(node, "\t")
        }
    }

    private fun insertText(node: AccessibilityNodeInfo, s: String) {
        val cur = node.text?.toString() ?: ""
        val start = node.textSelectionStart.takeIf { it >= 0 } ?: cur.length
        val end = node.textSelectionEnd.takeIf { it >= 0 } ?: cur.length
        val new = cur.substring(0, minOf(start, end)) + s + cur.substring(maxOf(start, end))
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,
            Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, new) })
        val pos = minOf(start, end) + s.length
        node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, pos)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, pos)
        })
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        Keys.load(this).unregisterOnSharedPreferenceChangeListener(this)
        bar?.let { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }
}
