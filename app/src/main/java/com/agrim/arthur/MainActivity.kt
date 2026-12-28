package com.agrim.arthur

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val bg = Color.parseColor("#0E1116")
    private val card = Color.parseColor("#171B22")
    private val field = Color.parseColor("#0E1116")
    private val accent = Color.parseColor("#7C9CFF")
    private val textMain = Color.parseColor("#E6E9EF")
    private val textMuted = Color.parseColor("#8A93A3")

    private lateinit var prefs: Prefs
    private lateinit var status: TextView
    private lateinit var toggleBtn: Button
    private val io = Executors.newSingleThreadExecutor()

    private class Perm(val check: () -> Boolean, val button: Button, val tick: TextView)

    private val perms = ArrayList<Perm>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        setContentView(buildUi())
        if (intent.getBooleanExtra("autostart", false)) startArthur()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(code, p, r)
        refresh()
    }

    // ---------- helpers ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun rounded(c: Int, radius: Int): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(c)
        d.cornerRadius = dp(radius).toFloat()
        return d
    }

    private fun has(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun text(t: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val tv = TextView(this)
        tv.text = t
        tv.textSize = size
        tv.setTextColor(color)
        if (bold) tv.setTypeface(null, Typeface.BOLD)
        return tv
    }

    private fun pill(label: String, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = label
        b.isAllCaps = false
        b.setTextColor(bg)
        b.setTypeface(null, Typeface.BOLD)
        b.background = rounded(accent, 24)
        b.setPadding(dp(18), 0, dp(18), 0)
        b.setOnClickListener { onClick() }
        return b
    }

    private fun cardView(title: String): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = rounded(card, 20)
        c.setPadding(dp(18), dp(16), dp(18), dp(16))
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.bottomMargin = dp(14)
        c.layoutParams = lp
        val t = text(title, 13f, textMuted, true)
        t.letterSpacing = 0.08f
        t.setPadding(0, 0, 0, dp(10))
        c.addView(t)
        return c
    }

    private fun input(hint: String, value: String, secret: Boolean = false): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setText(value)
        e.setTextColor(textMain)
        e.setHintTextColor(textMuted)
        e.textSize = 15f
        e.isSingleLine = true
        e.background = rounded(field, 12)
        e.setPadding(dp(14), dp(12), dp(14), dp(12))
        if (secret) e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.bottomMargin = dp(10)
        e.layoutParams = lp
        return e
    }

    private fun label(t: String): TextView {
        val tv = text(t, 12f, textMuted)
        tv.setPadding(dp(2), 0, 0, dp(4))
        return tv
    }

    private fun permRow(parent: LinearLayout, title: String, sub: String, check: () -> Boolean, grant: () -> Unit) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(6), 0, dp(6))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(text(title, 15f, textMain))
        col.addView(text(sub, 12f, textMuted))
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val tick = text("✓", 18f, Color.parseColor("#5FD38D"), true)
        row.addView(tick)

        val btn = pill("Allow", grant)
        row.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)))

        perms.add(Perm(check, btn, tick))
        parent.addView(row)
    }

    private fun accessibilityOn(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.contains(packageName + "/" + WhatsAppSendService::class.java.name)
    }

    // ---------- UI ----------

    private fun buildUi(): View {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(18), dp(28), dp(18), dp(28))

        root.addView(text("JARVIS", 34f, textMain, true))
        status = text("", 14f, textMuted)
        status.setPadding(0, dp(2), 0, dp(16))
        root.addView(status)

        val assistantBtn = pill("Set JARVIS as default assistant", { requestAssistantRole() })
        root.addView(assistantBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { bottomMargin = dp(10) })
        val updateBtn = pill("Check for JARVIS updates", {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/agrim16/arthur/releases/latest")))
            } catch (_: Exception) {
                Toast.makeText(this, "Could not open GitHub Releases", Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(updateBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { bottomMargin = dp(18) })

        toggleBtn = pill("Start", { toggle() })
        val talkBtn = pill("Talk now", {
            if (ArthurService.running) {
                startService(Intent(this, ArthurService::class.java).setAction(ArthurService.ACTION_LISTEN))
            } else {
                Toast.makeText(this, "Start JARVIS first", Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(talkBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { bottomMargin = dp(10) })

        root.addView(
            toggleBtn,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply { bottomMargin = dp(18) }
        )

        // Permissions
        val pc = cardView("PERMISSIONS")
        permRow(pc, "Microphone", "Hear “Hey Jarvis” and your commands",
            { has(Manifest.permission.RECORD_AUDIO) },
            { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) })
        permRow(pc, "Contacts", "Find who you mean by “dad”",
            { has(Manifest.permission.READ_CONTACTS) },
            { requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), 2) })
        permRow(pc, "Phone calls", "Place calls for you",
            { has(Manifest.permission.CALL_PHONE) },
            { requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), 3) })
        permRow(pc, "Notifications", "Shows that JARVIS is listening",
            { Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS) },
            { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4) })
        permRow(pc, "Display over other apps", "Lets Arthur open WhatsApp and calls from the background",
            { Settings.canDrawOverlays(this) },
            { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) })
        permRow(pc, "Unrestricted battery", "Stops Android from killing Arthur",
            { getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName) },
            { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) })
        permRow(pc, "Accessibility (WhatsApp send)", "Turn on “JARVIS” so it can press Send for you",
            { accessibilityOn() },
            { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        root.addView(pc)

        // Settings
        val sc = cardView("SETTINGS")
        sc.addView(label("OpenRouter API key  (paste your key here)"))
        val orKey = input("sk-or-v1-…", prefs.openRouterKey, true)
        sc.addView(orKey)
        sc.addView(label("OpenRouter model"))
        val model = input("meta-llama/llama-3.3-70b-instruct:free", prefs.model)
        sc.addView(model)
        sc.addView(label("ElevenLabs API key  (optional, empty = phone voice)"))
        val elKey = input("optional", prefs.elevenKey, true)
        sc.addView(elKey)
        sc.addView(label("ElevenLabs voice ID"))
        val elVoice = input("voice id", prefs.elevenVoice)
        sc.addView(elVoice)
        sc.addView(label("Default country code (for WhatsApp numbers)"))
        val cc = input("91", prefs.countryCode)
        sc.addView(cc)
        sc.addView(
            pill("Save", {
                prefs.openRouterKey = orKey.text.toString()
                prefs.model = model.text.toString()
                prefs.elevenKey = elKey.text.toString()
                prefs.elevenVoice = elVoice.text.toString()
                prefs.countryCode = cc.text.toString().filter { it.isDigit() }
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
            }),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
        )
        root.addView(sc)

        // Test box
        val tc = cardView("TRY A COMMAND (TYPED)")
        val cmd = input("message dad I'll be late", "")
        tc.addView(cmd)
        val out = text("", 14f, textMain)
        out.setPadding(0, dp(10), 0, 0)
        tc.addView(
            pill("Run", {
                val t = cmd.text.toString()
                if (t.isNotBlank()) {
                    out.text = "Thinking…"
                    io.execute {
                        val c = Brain.ask(prefs, t)
                        runOnUiThread { out.text = Actions.run(this, c, prefs) }
                    }
                }
            }),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
        )
        tc.addView(out)
        root.addView(tc)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(bg)
        scroll.addView(root)
        return scroll
    }

    private fun refresh() {
        for (p in perms) {
            val ok = p.check()
            p.button.visibility = if (ok) View.GONE else View.VISIBLE
            p.tick.visibility = if (ok) View.VISIBLE else View.GONE
        }
        val on = ArthurService.running
        toggleBtn.text = if (on) "Stop" else "Start"
        status.text = when {
            on -> "Listening for “Hey Jarvis”"
            prefs.openRouterKey.isEmpty() -> "Stopped · add your OpenRouter key below"
            else -> "Stopped"
        }
    }

    private fun requestAssistantRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                if (!roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                    startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), 41)
                } else {
                    Toast.makeText(this, "JARVIS is already your default assistant", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "This Android version does not offer the assistant role", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Choose Arthur in Settings > Apps > Default apps > Digital assistant app", Toast.LENGTH_LONG).show()
        }
    }

    private fun toggle() {
        if (ArthurService.running) {
            stopService(Intent(this, ArthurService::class.java))
        } else {
            startArthur()
        }
        toggleBtn.postDelayed({ refresh() }, 600)
    }

    private fun startArthur() {
        if (!has(Manifest.permission.RECORD_AUDIO)) {
            val want = if (Build.VERSION.SDK_INT >= 33)
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            else arrayOf(Manifest.permission.RECORD_AUDIO)
            requestPermissions(want, 1)
            Toast.makeText(this, "Allow the microphone, then tap Start again", Toast.LENGTH_LONG).show()
            return
        }
        startForegroundService(Intent(this, ArthurService::class.java))
    }
}
