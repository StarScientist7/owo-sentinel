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
    private lateinit var owo: Owo
    private lateinit var scroll: ScrollView
    private lateinit var aboutView: TextView
    private lateinit var form: LinearLayout
    private lateinit var updSlot: FrameLayout
    private lateinit var tipSlot: FrameLayout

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
        scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipToPadding = false; addView(col) }
        frame.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))
        val scrim = scrim(); frame.addView(scrim, FrameLayout.LayoutParams(MATCH, 0))
        frame.setOnApplyWindowInsetsListener { _, ins ->
            col.setPadding(dpi(20), dpi(22) + ins.systemWindowInsetTop, dpi(20), dpi(36))
            scrim.layoutParams = scrim.layoutParams.apply { height = ins.systemWindowInsetTop + dpi(16) }
            ins
        }

        // header, like the cover of a document
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val kicker = caps("OWO · Anti-theft · SIM watch")
        top.addView(kicker, lin(0, WRAP, 1f))
        aboutView = label("i", 16f, Pal.muted, Fonts.serifIt).apply {
            gravity = Gravity.CENTER; contentDescription = "About"
            background = ripple(shape(0, dp(17f), dpi(1), Pal.line), dp(17f)); setOnClickListener { about() }
        }
        top.addView(aboutView, lin(dpi(34), dpi(34)))
        // OWO's stage: the cover line, the title and the tagline, with OWO on a see-through layer on top
        val head = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        head.addView(top, lin(MATCH, WRAP))
        val title = label("Sentinel", 40f, Pal.ink, Fonts.serifMed)
        head.addView(title, lin(MATCH, WRAP).apply { topMargin = dpi(4) })
        val tag = label("Guards your SIM cards. Finds your phone.", 15.5f, Pal.muted, Fonts.serifIt)
        head.addView(tag, lin(MATCH, WRAP))
        val stage = FrameLayout(this).apply { clipChildren = false; clipToPadding = false; translationZ = 1f }
        stage.addView(head, FrameLayout.LayoutParams(MATCH, WRAP))
        owo = Owo(this); stage.addView(owo, FrameLayout.LayoutParams(MATCH, MATCH))
        col.clipChildren = false; col.clipToPadding = false
        col.addView(stage, lin(MATCH, WRAP))
        fun inStage(v: View) = android.graphics.Rect(0, 0, v.width, v.height).also { stage.offsetDescendantRectToMyCoords(v, it) }
        fun lastRight(v: TextView): Float { val l = v.layout ?: return inStage(v).right.toFloat()
            return inStage(v).left + v.paddingLeft + l.getLineRight(l.lineCount - 1) }
        fun lastBase(v: TextView): Float { val l = v.layout ?: return inStage(v).bottom.toFloat()
            return inStage(v).top + v.paddingTop + l.getLineBaseline(l.lineCount - 1) + dp(3f) }
        fun textBox(v: TextView): android.graphics.RectF { val r = inStage(v); val l = v.layout
            var w = 0f; if (l != null) for (i in 0 until l.lineCount) w = maxOf(w, l.getLineRight(i))
            return android.graphics.RectF(r.left.toFloat(), r.top.toFloat(), r.left + v.paddingLeft + (if (l != null) w else r.width().toFloat()), r.bottom.toFloat()) }
        owo.scene(
            floors = {
                val gap = dp(14f); val end = stage.width - dp(2f)
                listOf(android.graphics.RectF(lastRight(title) + gap, 0f, end, lastBase(title)),                 // after "Sentinel"
                       android.graphics.RectF(lastRight(tag) + gap, 0f, end, lastBase(tag)))                     // after the tagline (if it fits)
            },
            hide = { android.graphics.RectF(inStage(aboutView)) },
            avoid = { listOf(textBox(kicker), textBox(title), textBox(tag)) })
        owo.talk = { if (it.isNotEmpty()) owoSay(it) }
        updSlot = FrameLayout(this); col.addView(updSlot, lin(MATCH, WRAP))
        tipSlot = FrameLayout(this); col.addView(tipSlot, lin(MATCH, WRAP))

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
        form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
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
        Updater.check(this, "owo-sentinel", false) { r -> updStrip(); r?.let { offerUpdate(it) } }
        refresh()
        owoTest(intent)
        lastTouch = System.currentTimeMillis(); factsThisVisit = 0; owo.removeCallbacks(idle); owo.postDelayed(idle, 5_000)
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
        if (s != null) { owo.react("arm"); owoSay(OwoLines.armed(s.size), true) }
        refresh()
    }

    private fun testAlert() {
        val sms = !Store.p(this).getString("trusted", "").isNullOrBlank()
        ask("Send a test alert?", "An encrypted push to the laptop" + (if (sms) " and an SMS to the trusted number (uses airtime)." else "."),
            "Send test", "Cancel") { Jobs.runNow(this, "test"); toast("Sending… check the laptop"); owo.react("test"); owoSay(OwoLines.test(), true) }
    }

    private fun save() {
        val t = trusted.text.toString().trim()
        val p = pin.text.toString().trim()
        if (p.isNotEmpty() && p.length < 4) { toast("PIN must be at least 4 digits"); return }
        Store.p(this).edit().putString("trusted", t).apply { if (p.isNotEmpty()) putString("pin", p) }.commit()
        pin.setText(""); haptic()
        toast("Saved"); owo.react("save"); owoSay(OwoLines.saved(), true)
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
        warn.visibility = if ((m.isEmpty() && locOn) || BuildConfig.DEBUG) View.GONE else View.VISIBLE   // the test copy has no permissions by design
        if (m.isNotEmpty()) {
            warnText.text = "Missing: " + m.joinToString(", ") { it.substringAfterLast('.').lowercase().replace('_', ' ') } + ". Tap to grant" +
                (if (m.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) " (location → Allow all the time)." else ".")
            warn.setOnClickListener { fixPermissions() }
        } else if (!locOn) {
            warnText.text = "Location is off on this phone, so Sentinel can't say where it is. Tap and switch Location on, and leave it on."
            warn.setOnClickListener { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
        }
        trusted.setText(p.getString("trusted", ""))

        // test copy only: made-up SIM cards for screenshots (no real carrier names, no permissions needed)
        val demo = if (BuildConfig.DEBUG && p.getBoolean("demo", false)) listOf("1|Home", "2|Work") else null
        val base = demo ?: Guard.baseline(this)
        val lostUntil = p.getLong("lostUntil", 0)
        val lost = lostUntil > System.currentTimeMillis()
        seal.armed = base != null; seal.alert = lost
        owo.alert = lost || testLost
        if (lastLost == false && lost) owoSay(OwoLines.lost(), true)
        if (lastLost == true && !lost) { owo.react("clear"); owoSay(OwoLines.clear(), true) }
        lastLost = lost
        stateLine.text = when {
            lost -> "Lost mode: reporting until ${Guard.stamp(lostUntil)}"
            base != null -> "Armed · watching ${base.size} SIM card${if (base.size == 1) "" else "s"}"
            else -> "Not armed yet. Learn your SIM cards below."
        }
        stateLine.setTextColor(when { lost -> Pal.red; base != null -> Pal.green; else -> Pal.muted })
        armBtn.text = if (base == null) "Arm: learn these SIM cards" else "Re-learn SIM cards"

        sims.removeAllViews()
        val now = demo ?: Guard.sims(this)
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

    override fun onPause() { owo.removeCallbacks(idle); Love.pause(this); super.onPause() }

    // ---------------------------------------------------------------- about, support, updates
    private fun about() = aboutSheet("OWO Sentinel", "Guards your SIM cards. Finds your phone.",
        "If someone swaps your SIM card, Sentinel texts your trusted number with the phone's location, and keeps reporting for a day. " +
            "Text OWO LOCATE and your PIN to the phone to find it.",
        listOf(), "StarScientist7/owo-sentinel", onUpdate = { checkUpdates() }, onSupport = { supportSheet() }, onTour = { tour() })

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
        val ready = Updater.ready(this, r)
        val info = label(if (ready) "Already downloaded · installs in seconds"
            else "%.1f MB".format(r.size / 1048576.0) + if (Updater.metered(this)) " · on mobile data" else " · on Wi-Fi",
            13.5f, Pal.muted, Fonts.mono).apply { gravity = Gravity.CENTER }
        box.addView(info, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        box.addView(btn(if (ready) "Install now" else "Update now") { Updater.start(this, r) { info.text = it } }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(btn("Later", Btn.OUTLINE) { Updater.later(this, r); dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.setOnDismissListener { updStrip() }
        dlg.show()
    }

    /** after "Later": a small strip stays until they update (says "ready" once it's pre-downloaded on Wi-Fi) */
    private fun updStrip() {
        updSlot.removeAllViews()
        val r = Updater.available(this) ?: return
        val ready = Updater.ready(this, r)
        updSlot.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dpi(16), dpi(12), dpi(14), dpi(12))
            background = ripple(shape(alpha(Pal.teal, 0.08f), dp(10f), dpi(1), alpha(Pal.teal, 0.5f)), dp(10f))
            addView(label("Sentinel ${r.version} is " + (if (ready) "ready to install" else "out"), 14.5f, Pal.ink, Fonts.serifMed), lin(0, WRAP, 1f))
            addView(label(if (ready) "Install →" else "Update →", 14f, Pal.teal, Fonts.serifMed))
            setOnClickListener { offerUpdate(r) }
        }, FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(14) })
    }

    private fun checkUpdates() {
        if (!Updater.online(this)) { toast("No internet right now"); return }
        Updater.check(this, "owo-sentinel", true) { r -> if (r != null) offerUpdate(r) else toast("You're up to date (v${Updater.current(this)})") }
    }

    // ---------------------------------------------------------------- OWO
    private var lastLost: Boolean? = null; private var testLost = false     // testLost: test copy only
    private var entered = false
    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        if (!f || entered) return
        entered = true
        owo.postDelayed({ owo.enter() }, 700)
        owo.postDelayed({ if (Tour.welcomed(this)) greetLine() }, 2800)
        scroll.postDelayed({ welcomeOrTip() }, 1400)
    }
    private var lastSay = 0L; private var lastTouch = 0L; private var lastFact = 0L; private var factsThisVisit = 0
    private fun owoSay(text: String, force: Boolean = false) {
        if (!::owo.isInitialized) return
        val now = System.currentTimeMillis()
        if (!force && now - lastSay < 20_000) return
        lastSay = now; owo.say(text)
    }
    /** a hello on opening, at most every 30 min; anything that needs doing comes first */
    private fun greetLine() {
        val pr = getSharedPreferences("owo", MODE_PRIVATE)
        if (System.currentTimeMillis() - pr.getLong("greeted", 0) < 30 * 60_000) return
        val h = java.time.LocalTime.now().hour
        val line = when {
            warn.visibility == View.VISIBLE -> { owo.react("need"); OwoLines.need() }
            lastLost == true -> OwoLines.lost()
            Guard.baseline(this) == null -> OwoLines.unarmed()
            h >= 22 || h < 5 -> OwoLines.late()
            h in 5..10 -> OwoLines.morning()
            else -> OwoLines.fine()
        }
        pr.edit().putLong("greeted", System.currentTimeMillis()).apply()
        owoSay(line, force = true)
    }
    override fun dispatchTouchEvent(e: android.view.MotionEvent): Boolean { lastTouch = System.currentTimeMillis(); return super.dispatchTouchEvent(e) }
    /** idle for 45 s: a short fact (at most every 3 minutes, 3 per visit) */
    private val idle = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            if (now - lastTouch > 45_000 && now - lastFact > 180_000 && factsThisVisit < 3 && hasWindowFocus()) {
                lastFact = now; factsThisVisit++; owoSay(OwoLines.fact())
            }
            owo.postDelayed(this, 5_000)
        }
    }
    /** test copies only: adb shell am start -f 0x20000000 -n com.owo.sentinel.test/com.owo.sentinel.MainActivity --es owo_act inspect */
    private fun owoTest(i: Intent?) {
        if (!BuildConfig.DEBUG) return
        val a = i?.getStringExtra("owo_act") ?: return
        i.removeExtra("owo_act")
        owo.postDelayed({
            when (a) {
                "arm" -> { owo.react("arm"); owoSay(OwoLines.armed(2), true) }
                "save" -> { owo.react("save"); owoSay(OwoLines.saved(), true) }
                "test" -> { owo.react("test"); owoSay(OwoLines.test(), true) }
                "lost" -> { testLost = true; owo.alert = true; owoSay(OwoLines.lost(), true) }
                "clear" -> { testLost = false; owo.alert = false; owo.react("clear"); owoSay(OwoLines.clear(), true) }
                "need" -> { owo.react("need"); owoSay(OwoLines.need(), true) }
                "morning" -> owoSay(OwoLines.morning(), true)
                "fact" -> owoSay(OwoLines.fact(), true)
                "demo" -> { Store.p(this).edit().putBoolean("demo", true).putString("topic", "demo").putString("pin", "0000")
                    .putLong("lastCheck", System.currentTimeMillis() - 4 * 60_000).putString("lastEvent", "Checked · all SIMs known").commit(); refresh() }
                "tour" -> tour()
                "welcome" -> Tour.welcome(this, "OWO Sentinel") { tour() }
                "tip" -> { tipSlot.removeAllViews(); tipSlot.addView(Tour.tipCard(this, scroll, (tips().firstOrNull { it.id.startsWith("promo") } ?: tips().first())),
                    FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(14) }) }
                else -> owo.doAct(a)
            }
        }, 300)
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i) }

    // ---------------------------------------------------------------- showing people around
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (!Tour.back()) super.onBackPressed() }

    private var welcomedNow = false
    private fun welcomeOrTip() {
        if (welcomedNow || isFinishing) return
        welcomedNow = true
        if (!Tour.welcomed(this)) { Tour.welcome(this, "OWO Sentinel") { tour() }; return }
        val t = Tour.pickTip(this, tips()) ?: return
        tipSlot.addView(Tour.tipCard(this, scroll, t), FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(14) })
    }

    private fun stSeal() = Stop("the seal", "Green and stamped ARMED means I'm watching your SIM cards. It turns red if a strange SIM shows up.", { listOf(seal, stateLine) })
    private fun stCards() = Stop("your SIM cards", "Tap Arm once with your own SIMs inside, so I know them. A new SIM later means an alert.", { listOf(sims, armBtn) })
    private fun stForm() = Stop("holder's settings", "The trusted number gets the alert texts. With the PIN, text OWO LOCATE and the PIN to this phone to find it.", { listOf(form) })
    private fun stAbout() = Stop("the  i  button", "Updates, Support OWO, and this tour again.", { listOf(aboutView) })
    private fun tourStops() = listOf(stSeal(), stCards(),
        Stop("particulars", "When I last checked, whether lost mode is on, and the last thing that happened.", { listOf(rows) }),
        stForm(), stAbout())
    private fun tour() { scroll.smoothScrollTo(0, 0); Tour.run(this, scroll, tourStops()) }

    private fun has(pkg: String) = try { packageManager.getPackageInfo(pkg, 0); true } catch (e: Exception) { false }
    private val site = "https://starscientist7.github.io/owo/"
    /** OWO recommends his siblings, but only the apps this phone doesn't already have */
    private fun promos() = listOf(
        Triple("com.owo.tik", "promo_tik", "My friend OWO TIK saves videos and songs from TikTok and YouTube, and shows the data cost first."),
        Triple("com.owo.buzz", "promo_buzz", "OWO Buzz is an alarm that only vibrates: it wakes you without waking the whole room."),
        Triple("com.owo.planner", "promo_planner", "OWO Planner turns big goals into small steps, with streaks and keepsakes to earn."),
        Triple("com.owo.volt", "promo_volt", "OWO Volt's charger guard sounds a siren if someone pulls your charger while the phone is locked."),
    ).filter { !has(it.first) }.map { (_, id, text) -> Tip(id, text, link = "Get it free →" to site) }

    /** two Sentinel tips, then one OWO sibling, and so on */
    private fun tips(): List<Tip> {
        val t = listOf(
            Tip("relearn", "Changed your SIM card yourself? Tap Re-learn SIM cards so I don't raise the alarm.", stCards()),
            Tip("locate", "Lost the phone with your SIM still inside? Text OWO LOCATE and your PIN to it from any phone.", stForm()),
            Tip("location", "Keep Location switched on, or my alerts can't say where the phone is."),
            Tip("testalert", "Tap Send a test alert once, to be sure the texts reach your trusted number."),
            Tip("trusted", "Pick a trusted number that isn't in this phone: a family member or a friend.", stForm()),
            Tip("about", "Tap  i  to check for updates or replay this tour.", stAbout()))
        val pr = promos().shuffled().toMutableList(); val out = ArrayList<Tip>()
        t.forEachIndexed { i, tip -> out += tip; if (i % 2 == 1 && pr.isNotEmpty()) out += pr.removeAt(0) }
        return out + pr
    }
}
