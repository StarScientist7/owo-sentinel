@file:Suppress("DEPRECATION")

package com.owo.sentinel

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var seal: Guilloche
    private lateinit var stateLine: TextView
    private lateinit var warn: LinearLayout
    private lateinit var warnText: TextView
    private lateinit var sims: LinearLayout
    private lateinit var rows: LinearLayout
    private lateinit var trusted: EditText
    private lateinit var pin: EditText
    private lateinit var armBtn: TextView
    private lateinit var mrz: TextView

    private val perms = arrayOf(
        Manifest.permission.READ_PHONE_STATE, Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS,
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Pal.load(this); Fonts.load(this)
        sealWindow()
        val frame = FrameLayout(this)
        frame.addView(PaperBg(this), FrameLayout.LayoutParams(MATCH, MATCH))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        frame.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipToPadding = false; addView(col) },
            FrameLayout.LayoutParams(MATCH, MATCH))
        val scrim = scrim(); frame.addView(scrim, FrameLayout.LayoutParams(MATCH, 0))
        frame.setOnApplyWindowInsetsListener { _, ins ->
            col.setPadding(dpi(20), dpi(22) + ins.systemWindowInsetTop, dpi(20), dpi(36))
            scrim.layoutParams = scrim.layoutParams.apply { height = ins.systemWindowInsetTop + dpi(16) }
            ins
        }

        // header, like the cover of a document
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(caps("OWO · Anti-theft · SIM watch"), lin(0, WRAP, 1f))
        top.addView(label("i", 16f, Pal.muted, Fonts.serifIt).apply {
            gravity = Gravity.CENTER; contentDescription = "About"
            background = ripple(shape(0, dp(17f), dpi(1), Pal.line), dp(17f)); setOnClickListener { about() }
        }, lin(dpi(34), dpi(34)))
        col.addView(top, lin(MATCH, WRAP))
        col.addView(label("Sentinel", 40f, Pal.ink, Fonts.serifMed), lin(WRAP, WRAP).apply { topMargin = dpi(4) })
        col.addView(label("Guards your SIM cards. Finds your phone.", 15.5f, Pal.muted, Fonts.serifIt))

        warn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        page(warn, 16, Pal.red)
        warn.addView(caps("Access needed", Pal.red))
        warnText = label("", 14f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.25f) }
        warn.addView(warnText, lin(MATCH, WRAP).apply { topMargin = dpi(4) })
        col.addView(warn, lin(MATCH, WRAP).apply { topMargin = dpi(14) })

        // the seal
        seal = Guilloche(this)
        col.addView(seal, lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        stateLine = label("", 15f, Pal.muted, Fonts.serifIt).apply { gravity = Gravity.CENTER }
        col.addView(stateLine, lin(MATCH, WRAP))

        // SIM cards
        col.addView(caps("Cards in this phone"), lin(MATCH, WRAP).apply { topMargin = dpi(22); bottomMargin = dpi(8) })
        sims = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(sims, lin(MATCH, WRAP))
        armBtn = btn("Arm: learn these SIM cards") { arm() }
        col.addView(armBtn, lin(MATCH, WRAP).apply { topMargin = dpi(12) })

        // the details page
        col.addView(caps("Particulars"), lin(MATCH, WRAP).apply { topMargin = dpi(24); bottomMargin = dpi(8) })
        rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page(rows, 18)
        col.addView(rows, lin(MATCH, WRAP))

        // passport-style fields
        col.addView(caps("Holder's settings"), lin(MATCH, WRAP).apply { topMargin = dpi(24); bottomMargin = dpi(8) })
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page(form, 18)
        form.addView(caps("Trusted number · gets the alert SMS"))
        trusted = field("+256 …", InputType.TYPE_CLASS_PHONE)
        form.addView(trusted, lin(MATCH, WRAP))
        form.addView(caps("Locate PIN · text  OWO LOCATE <PIN>  to this phone"), lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        pin = field("4 or more digits", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        form.addView(pin, lin(MATCH, WRAP))
        form.addView(btn("Save") { save() }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        col.addView(form, lin(MATCH, WRAP))

        col.addView(btn("Send a test alert", Btn.OUTLINE) { testAlert() }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        col.addView(label("Checks the SIM cards at every restart and about every 15 minutes. A new SIM (or no SIM twice) " +
            "means an alert by SMS and an encrypted push, then the location every 15 minutes for 24 hours.",
            13f, Pal.muted, Fonts.serifIt).apply { setLineSpacing(0f, 1.3f) }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })

        // machine-readable line at the foot of the page
        mrz = label("", 12.5f, alpha(Pal.ink, 0.7f), Fonts.mono).apply { letterSpacing = 0.06f; gravity = Gravity.CENTER }
        col.addView(mrz, lin(MATCH, WRAP).apply { topMargin = dpi(22) })

        setContentView(frame)
        Jobs.schedulePeriodic(this)
    }

    override fun onResume() {
        super.onResume()
        Updater.resume(this); Love.resume(this)
        Updater.check(this, "owo-sentinel", false) { it?.let { r -> offerUpdate(r) } }
        refresh()
    }

    private fun haptic() = window.decorView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)

    private fun field(hint: String, type: Int) = EditText(this).apply {
        this.hint = hint; inputType = type; isSingleLine = true; typeface = Fonts.monoMed; textSize = 18f
        setTextColor(Pal.ink); setHintTextColor(alpha(Pal.muted, 0.7f)); letterSpacing = 0.06f
        setPadding(0, dpi(8), 0, dpi(8))
        // a printed underline, like the line on a form
        background = android.graphics.drawable.LayerDrawable(arrayOf(shape(Pal.line, 0f))).apply {
            setLayerGravity(0, Gravity.BOTTOM); setLayerHeight(0, dpi(1)) }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun arm() {
        haptic()
        val s = Guard.arm(this)
        toast(if (s == null) "Needs the phone permission first" else "Armed: ${Guard.pretty(s).joinToString(", ").ifEmpty { "no SIM" }}")
        refresh()
    }

    private fun testAlert() {
        val sms = !Store.p(this).getString("trusted", "").isNullOrBlank()
        ask("Send a test alert?", "An encrypted push to the laptop" + (if (sms) " and an SMS to the trusted number (uses airtime)." else "."),
            "Send test", "Cancel") { Jobs.runNow(this, "test"); toast("Sending… check the laptop") }
    }

    private fun save() {
        val t = trusted.text.toString().trim()
        val p = pin.text.toString().trim()
        if (p.isNotEmpty() && p.length < 4) { toast("PIN must be at least 4 digits"); return }
        Store.p(this).edit().putString("trusted", t).apply { if (p.isNotEmpty()) putString("pin", p) }.commit()
        pin.setText(""); haptic()
        toast("Saved")
        refresh()
    }

    private fun missing(): List<String> {
        val m = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }.toMutableList()
        if (checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED)
            m.add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        return m
    }

    private fun fixPermissions() {
        val m = missing()
        val normal = m.filter { it != Manifest.permission.ACCESS_BACKGROUND_LOCATION }
        if (normal.isNotEmpty()) requestPermissions(normal.toTypedArray(), 1)
        else startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun row(k: String, v: String, color: Int = Pal.ink) {
        if (rows.childCount > 0) rows.addView(View(this).apply { setBackgroundColor(Pal.line) }, lin(MATCH, dpi(1)))
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(10), 0, dpi(10)) }
        r.addView(caps(k), lin(dpi(96), WRAP))
        r.addView(label(v, 14.5f, color, Fonts.monoMed), lin(0, WRAP, 1f))
        rows.addView(r)
    }

    private fun refresh() {
        val p = Store.p(this)
        val m = missing()
        // phone-wide Location off = no app can find the phone, so a theft report would say "location unknown"
        val locOn = getSystemService(android.location.LocationManager::class.java)?.isLocationEnabled == true
        warn.visibility = if (m.isEmpty() && locOn) View.GONE else View.VISIBLE
        if (m.isNotEmpty()) {
            warnText.text = "Missing: " + m.joinToString(", ") { it.substringAfterLast('.').lowercase().replace('_', ' ') } + ". Tap to grant" +
                (if (m.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) " (location → Allow all the time)." else ".")
            warn.setOnClickListener { fixPermissions() }
        } else if (!locOn) {
            warnText.text = "Location is off on this phone, so Sentinel can't say where it is. Tap and switch Location on, and leave it on."
            warn.setOnClickListener { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
        }
        trusted.setText(p.getString("trusted", ""))

        val base = Guard.baseline(this)
        val lostUntil = p.getLong("lostUntil", 0)
        val lost = lostUntil > System.currentTimeMillis()
        seal.armed = base != null; seal.alert = lost
        stateLine.text = when {
            lost -> "Lost mode: reporting until ${Guard.stamp(lostUntil)}"
            base != null -> "Armed · watching ${base.size} SIM card${if (base.size == 1) "" else "s"}"
            else -> "Not armed yet. Learn your SIM cards below."
        }
        stateLine.setTextColor(when { lost -> Pal.red; base != null -> Pal.green; else -> Pal.muted })
        armBtn.text = if (base == null) "Arm: learn these SIM cards" else "Re-learn SIM cards"

        sims.removeAllViews()
        val now = Guard.sims(this)
        if (now == null) sims.addView(label("Allow the phone permission to see the SIM cards.", 14f, Pal.muted, Fonts.serifIt))
        else if (now.isEmpty()) sims.addView(label("No SIM card in the phone.", 14f, Pal.muted, Fonts.serifIt))
        else for (s in now) {
            val parts = s.split("|")
            val known = base == null || base.contains(s)
            sims.addView(SimCard(this, parts.getOrElse(0) { "?" }, parts.getOrElse(1) { "SIM" }, known), lin(MATCH, WRAP).apply { bottomMargin = dpi(10) })
        }

        rows.removeAllViews()
        val paired = p.getString("topic", null) != null
        row("Channel", if (paired) "Paired ✓ · encrypted" else "Not paired · run: sentinel pair", if (paired) Pal.green else Pal.red)
        val pinSet = (p.getString("pin", "") ?: "").length >= 4
        row("Locate PIN", if (pinSet) "Set ✓" else "Not set", if (pinSet) Pal.green else Pal.red)
        val last = p.getLong("lastCheck", 0)
        row("Checked", if (last == 0L) "Not yet" else Guard.stamp(last))
        row("Lost mode", if (lost) "On until ${Guard.stamp(lostUntil)}" else "Off", if (lost) Pal.red else Pal.ink)
        row("Last event", p.getString("lastEvent", "—") ?: "—")

        val n = now?.size ?: 0
        fun pad(s: String) = (s + "<".repeat(30)).take(30)
        mrz.text = pad("OWO<SENTINEL<<${if (lost) "ALERT" else if (base != null) "ARMED" else "STANDBY"}") + "\n" +
            pad("${n}SIM<<${if (paired) "PAIRED" else "UNPAIRED"}<<V${packageManager.getPackageInfo(packageName, 0).versionName}")
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        refresh()
        if (missing() == listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) fixPermissions()
    }

    override fun onPause() { Love.pause(this); super.onPause() }

    // ---------------------------------------------------------------- about, support, updates
    private fun about() = aboutSheet("OWO Sentinel", "Guards your SIM cards. Finds your phone.",
        "If someone swaps your SIM card, Sentinel texts your trusted number with the phone's location, and keeps reporting for a day. " +
            "Text OWO LOCATE and your PIN to the phone to find it.",
        listOf(), "StarScientist7/owo-sentinel", onUpdate = { checkUpdates() }, onSupport = { supportSheet() }, love = true)

    private fun supportSheet() {
        val (dlg, box) = openSheet()
        box.addView(label("Support OWO", 28f, Pal.ink, Fonts.serifMed))
        box.addView(label(Support.NOTE, 14.5f, alpha(Pal.ink, 0.8f)).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.3f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(caps(Support.NETWORK, Pal.teal), lin(WRAP, WRAP).apply { topMargin = dpi(20) })
        box.addView(label(Support.NUMBER, 30f, Pal.ink, Fonts.monoMed), lin(WRAP, WRAP).apply { topMargin = dpi(2) })
        box.addView(btn("Send with MTN MoMo") { Support.dial(this) }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        box.addView(btn("Copy number", Btn.OUTLINE) { Support.copy(this) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    private fun offerUpdate(r: Updater.Release) {
        val (dlg, box) = openSheet()
        box.addView(caps("Update available", Pal.teal))
        box.addView(label("Sentinel ${r.version}", 28f, Pal.ink, Fonts.serifMed), lin(WRAP, WRAP).apply { topMargin = dpi(6) })
        box.addView(label("You have ${Updater.current(this)}", 14.5f, Pal.muted, Fonts.serifIt))
        if (r.notes.isNotBlank()) box.addView(label(r.notes.replace("**", "").take(600), 14f, alpha(Pal.ink, 0.8f)).apply {
            setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        val info = label("%.1f MB".format(r.size / 1048576.0) + if (Updater.metered(this)) " · on mobile data" else " · on Wi-Fi",
            13.5f, Pal.muted, Fonts.mono).apply { gravity = Gravity.CENTER }
        box.addView(info, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        box.addView(btn("Update now") { Updater.start(this, r) { info.text = it } }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(btn("Later", Btn.OUTLINE) { Updater.later(this, r); dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    private fun checkUpdates() {
        if (!Updater.online(this)) { toast("No internet right now"); return }
        Updater.check(this, "owo-sentinel", true) { r -> if (r != null) offerUpdate(r) else toast("You're up to date (v${Updater.current(this)})") }
    }
}
