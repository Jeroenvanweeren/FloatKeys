package nl.jeroen.floatkeys

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Keys.load(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }

        status = TextView(this).apply { textSize = 16f }
        col.addView(status)
        col.addView(Button(this).apply {
            text = "Open accessibility settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        col.addView(Button(this).apply {
            text = "Pen test"
            setOnClickListener { startActivity(Intent(this@MainActivity, PenTestActivity::class.java)) }
        })

        col.addView(TextView(this).apply {
            text = "\nKeys (comma-separated). Names: SPACE, TAB, ESC, ENTER, BKSP, DEL, UP, DOWN, LEFT, RIGHT, HOME, END, PGUP, PGDN, F1–F12. Anything else (e.g. @, ~, :) is typed as text."
        })
        val keysField = EditText(this).apply { setText(prefs.getString(Keys.K_KEYS, Keys.DEFAULT_KEYS)) }
        col.addView(keysField)

        val sizeLabel = TextView(this)
        val size = SeekBar(this).apply { max = 60; progress = prefs.getInt(Keys.K_SIZE, 48) - 32 }
        fun sizeText() { sizeLabel.text = "\nButton size: ${size.progress + 32} dp" }
        sizeText()
        size.setOnSeekBarChangeListener(simple { sizeText() })
        col.addView(sizeLabel); col.addView(size)

        val alphaLabel = TextView(this)
        val alpha = SeekBar(this).apply { max = 80; progress = prefs.getInt(Keys.K_ALPHA, 90) - 20 }
        fun alphaText() { alphaLabel.text = "\nOpacity: ${alpha.progress + 20}%" }
        alphaText()
        alpha.setOnSeekBarChangeListener(simple { alphaText() })
        col.addView(alphaLabel); col.addView(alpha)

        col.addView(Button(this).apply {
            text = "Save"
            setOnClickListener {
                prefs.edit()
                    .putString(Keys.K_KEYS, keysField.text.toString().ifBlank { Keys.DEFAULT_KEYS })
                    .putInt(Keys.K_SIZE, size.progress + 32)
                    .putInt(Keys.K_ALPHA, alpha.progress + 20)
                    .apply()
                Toast.makeText(this@MainActivity, "Saved", Toast.LENGTH_SHORT).show()
            }
        })
        col.addView(TextView(this).apply {
            text = "\nOn the bar: drag ⠿ to move it, tap ⠿ to fold it away. To hide it completely, switch FloatKeys off in accessibility settings."
        })
        setContentView(ScrollView(this).apply { addView(col) })
    }

    override fun onResume() {
        super.onResume()
        status.text = if (serviceOn()) "✅ FloatKeys is on — the bar is showing." else
            "⚠️ FloatKeys is off. Tap below, find FloatKeys under Installed/Downloaded apps and switch it on.\n" +
            "If the switch is greyed out: App info → ⋮ → Allow restricted settings, then try again."
    }

    private fun serviceOn(): Boolean {
        val list = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = "$packageName/${KeyService::class.java.name}"
        return TextUtils.SimpleStringSplitter(':').apply { setString(list) }.any { it.equals(me, true) || it.equals("$packageName/.KeyService", true) }
    }

    private fun simple(f: () -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) = f()
        override fun onStartTrackingTouch(s: SeekBar?) {}
        override fun onStopTrackingTouch(s: SeekBar?) {}
    }
}
