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
    private lateinit var shareView: View
    private lateinit var form: LinearLayout
    private lateinit var updSlot: FrameLayout
    private lateinit var tipSlot: FrameLayout

    private val perms = arrayOf(
        Manifest.permission.READ_PHONE_STATE, Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS,
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.POST_NOTIFICATIONS)                        // the ring + lost-phone notes
    private lateinit var findBox: LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        wasWelcomed = getSharedPreferences("tour", MODE_PRIVATE).getBoolean("welcomed", false)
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
        shareView = ShareGlyph(this, Pal.muted, 1.4f).apply {
            contentDescription = "Share ${ShareApp.NAME} with a friend"
            background = ripple(shape(0, dp(17f), dpi(1), Pal.line), dp(17f)); setOnClickListener { v -> (v as ShareGlyph).fly(); v.postDelayed({ shareSheet() }, 380) }
        }
        top.addView(shareView, lin(dpi(34), dpi(34)).apply { rightMargin = dpi(8) })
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

        // find my phone: ring, lock + message, thief photo
        col.addView(caps("Find my phone"), lin(MATCH, WRAP).apply { topMargin = dpi(24); bottomMargin = dpi(8) })
        findBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page(findBox, 18)
        col.addView(findBox, lin(MATCH, WRAP))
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
        Updater.resume(this); Love.onReply = { replySheet(it) }; Love.resume(this)
        if (Crash.unseen(this)) owo.post { if (!isFinishing) crashSheet() }
        else { val nf = Love.newFriends(this)
            val ks = if (wasWelcomed) Love.newKeepsake(this) else 0     // never on top of the welcome tour
            if (ks > 0) owo.post { if (!isFinishing) keepsakeSheet(ks) }
            else if (nf > 0) owo.post { if (!isFinishing) cheerSheet() }
            else if (wasWelcomed && Love.shouldAskInvite(this)) owo.post { if (!isFinishing) inviteAskSheet() }
            else if (wasWelcomed && Brag.due(this) != null) Brag.due(this)?.let { m -> owo.post { if (!isFinishing) bragSheet(m) } }
            else if (wasWelcomed && !WhatsNew.shownNow && TipJar.due(this)) owo.post { if (!isFinishing) tipSheet() }
            else if (wasWelcomed && !WhatsNew.shownNow) Love.shareNudge(this)?.let { line -> owo.postDelayed({ if (!isFinishing) owo.say(line) }, 1800) }
        }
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
        Store.p(this).edit().putString("trusted", t).commit()
        if (p.isNotEmpty()) Pin.set(this, p)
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

    private fun row(k: String, v: String, color: Int = Pal.ink, click: (() -> Unit)? = null) {
        if (rows.childCount > 0) rows.addView(View(this).apply { setBackgroundColor(Pal.line) }, lin(MATCH, dpi(1)))
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(10), 0, dpi(10)) }
        r.addView(caps(k), lin(dpi(96), WRAP))
        r.addView(label(v, 14.5f, color, Fonts.monoMed), lin(0, WRAP, 1f))
        click?.let { c -> r.setOnClickListener { haptic(); c() } }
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
        row("Computer", if (paired) "Linked ✓ · tap to share" else "Optional · tap to watch from a PC", if (paired) Pal.green else Pal.muted) { pairSheet() }
        val pinSet = Pin.isSet(this)
        row("Locate PIN", if (pinSet) "Set ✓" else "Not set", if (pinSet) Pal.green else Pal.red)
        val last = p.getLong("lastCheck", 0)
        row("Checked", if (last == 0L) "Not yet" else Guard.stamp(last))
        row("Lost mode", if (lost) "On until ${Guard.stamp(lostUntil)}" else "Off", if (lost) Pal.red else Pal.ink)
        row("Last event", p.getString("lastEvent", "—") ?: "—")

        findPage()

        val n = now?.size ?: 0
        fun pad(s: String) = (s + "<".repeat(30)).take(30)
        mrz.text = pad("OWO<SENTINEL<<${if (lost) "ALERT" else if (base != null) "ARMED" else "STANDBY"}") + "\n" +
            pad("${n}SIM<<${if (paired) "PAIRED" else "UNPAIRED"}<<V${packageManager.getPackageInfo(packageName, 0).versionName}")
    }

    // ---------------------------------------------------------------- watch from a computer (web page, no install)
    private fun watchLink(): String? {
        val p = Store.p(this)
        val t = p.getString("topic", null) ?: return null
        val k = p.getString("key", null) ?: return null
        val k64 = android.util.Base64.encodeToString(android.util.Base64.decode(k, android.util.Base64.DEFAULT),
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
        return "https://starscientist7.github.io/owo/watch/#t=$t&k=$k64"
    }

    /** a fresh secret channel: random ntfy topic + AES-256 key (same format as the laptop script) */
    private fun newChannel() {
        val r = java.security.SecureRandom()
        val t = "owo-" + ByteArray(16).also { r.nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val k = android.util.Base64.encodeToString(ByteArray(32).also { r.nextBytes(it) }, android.util.Base64.NO_WRAP)
        Store.p(this).edit().putString("topic", t).putString("key", k).putString("server", "https://ntfy.sh").remove("pending").commit()
        Jobs.schedulePeriodic(this)
    }

    private fun pairSheet() {
        val (dlg, box) = openSheet()
        box.addView(label("Watch from a computer", 24f, Pal.ink, Fonts.serifMed).apply { gravity = Gravity.CENTER })
        box.addView(label("Optional. Open the Watch page on any computer (or another phone) and it shows Sentinel's alerts, " +
            "the map and thief photos as they happen, with an alarm. Nothing to install. Everything is scrambled on this phone " +
            "and only unscrambled in your browser.", 14.5f, alpha(Pal.ink, 0.8f)).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.3f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        val link = watchLink()
        if (link == null) {
            box.addView(btn("Make my link") { newChannel(); dlg.dismiss(); refresh(); pairSheet() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        } else {
            box.addView(label("1. Share the link to yourself (WhatsApp, email…).\n2. Open it on the computer and keep that tab open.\n3. Tap Send a test alert to check.",
                14f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.35f) }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
            box.addView(btn("Share the link") {
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "OWO Sentinel Watch (keep private): $link"), "Send the Watch link to yourself"))
            }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
            box.addView(btn("Copy the link", Btn.OUTLINE) {
                getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("Watch link", link))
                toast("Copied")
            }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
            box.addView(label("Anyone with this link can see your phone's alerts and location. Send it only to yourself.",
                13f, Pal.red, Fonts.serifIt).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
            box.addView(btn("Make a new link", Btn.OUTLINE) {
                dlg.dismiss()
                ask("Make a new link?", "Computers using the old link (and a laptop paired with the sentinel script) stop getting reports until you give them the new one.",
                    "Make new link", "Cancel") { newChannel(); refresh(); pairSheet() }
            }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        }
        box.addView(btn("Close", Btn.OUTLINE) { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    // ---------------------------------------------------------------- find my phone
    private fun findPage() {
        val b = findBox; b.removeAllViews()
        val p = Store.p(this)
        val lockMsg = p.getString("lockMsg", null)
        if (lockMsg != null) {                                          // the owner is looking at it: offer to undo lost mode
            b.addView(caps("Locked as lost", Pal.red))
            b.addView(label("\u201c$lockMsg\u201d", 15f, Pal.ink, Fonts.serifIt), lin(MATCH, WRAP).apply { topMargin = dpi(4) })
            b.addView(btn("I found my phone") { Find.found(this); owo.react("clear"); toast("Welcome back. Lost note removed."); refresh() },
                lin(MATCH, WRAP).apply { topMargin = dpi(12); bottomMargin = dpi(16) })
        }
        b.addView(caps("Text these to this phone from any phone"))
        for ((cmd, what) in listOf("OWO LOCATE <PIN>" to "Replies with where the phone is.",
                "OWO RING <PIN>" to "Rings loud for 2 minutes, even on silent.",
                "OWO LOCK <PIN> <message>" to "Locks the screen and shows your message on it.",
                "OWO FOUND <PIN>" to "Stops the ringing and removes the message.",
                "OWO ERASE <PIN>" to "Erases the phone (only if Remote erase is on). It asks you to confirm first.")) {
            b.addView(label(cmd, 13.5f, Pal.ink, Fonts.monoMed), lin(MATCH, WRAP).apply { topMargin = dpi(10) })
            b.addView(label(what, 13.5f, Pal.muted, Fonts.serifIt), lin(MATCH, WRAP))
        }
        b.addView(label("No internet needed: plain SMS. It replies with the location.", 13f, Pal.muted, Fonts.serifIt),
            lin(MATCH, WRAP).apply { topMargin = dpi(8) })

        fun item(k: String, v: String, color: Int, click: (() -> Unit)?) {
            b.addView(View(this).apply { setBackgroundColor(Pal.line) }, lin(MATCH, dpi(1)).apply { topMargin = dpi(12) })
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(10), 0, 0) }
            r.addView(caps(k), lin(dpi(96), WRAP))
            r.addView(label(v, 14f, color, Fonts.monoMed), lin(0, WRAP, 1f))
            click?.let { r.setOnClickListener { haptic(); it() } }
            b.addView(r, lin(MATCH, WRAP))
        }
        val secure = getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure
        val admin = Find.adminOn(this)
        item("Locking", when { !admin -> "Off · tap to allow"; !secure -> "Allowed, but set a screen lock"; else -> "Allowed ✓" },
            if (admin && secure) Pal.green else Pal.red) {
            if (!admin) allowAdmin() else if (!secure) startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            else ask("Stop allowing locking?", "OWO LOCK and thief photos stop working until you allow it again.", "Stop", "Keep") {
                p.edit().putBoolean("thiefPhoto", false).commit()
                getSystemService(android.app.admin.DevicePolicyManager::class.java).removeActiveAdmin(Find.admin(this))
                scroll.postDelayed({ refresh() }, 600) }
        }
        val want = p.getBoolean("thiefPhoto", false)
        val need = thiefNeeds()
        item("Thief photo", when { !want -> "Off · tap to turn on"; need.isNotEmpty() -> "Needs ${need.first().first} · tap"; else -> "On ✓ · 2nd wrong code" },
            if (!want) Pal.muted else if (need.isEmpty()) Pal.green else Pal.red) {
            if (!want) ask("Turn on thief photo?", "When someone types a wrong unlock code twice, the front camera quietly takes their photo. " +
                    "It's kept on this phone and sent, encrypted, to your paired laptop. Needs: allow locking, the camera, and display over other apps.",
                    "Turn on", "Not now") { p.edit().putBoolean("thiefPhoto", true).commit(); thiefNeeds().firstOrNull()?.second?.invoke(); refresh() }
            else if (need.isNotEmpty()) need.first().second()
            else ask("Turn off thief photo?", "Photos already taken stay until you delete them.", "Turn off", "Keep on") {
                p.edit().putBoolean("thiefPhoto", false).commit(); refresh() }
        }
        val eraseOn = p.getBoolean("eraseOn", false)
        val eraseOk = Find.eraseReady(this)
        item("Remote erase", when { !eraseOn -> "Off · tap to turn on"; !eraseOk -> "Needs allowing · tap"; else -> "On ✓ · OWO ERASE" },
            if (!eraseOn) Pal.muted else if (eraseOk) Pal.green else Pal.red) {
            if (!eraseOn) ask("Turn on remote erase?", "Lets you wipe this phone by text if it's stolen: OWO ERASE <PIN>, then OWO ERASE <PIN> CONFIRM within 10 minutes. " +
                    "Everything is deleted and can't be brought back: photos, chats, apps, and Sentinel too. Use it only when you're sure the phone is gone.",
                    "Turn on", "Not now") { p.edit().putBoolean("eraseOn", true).commit(); if (!Find.eraseReady(this)) allowAdmin(); refresh() }
            else if (!eraseOk) allowAdmin()
            else ask("Turn off remote erase?", "OWO ERASE texts will be ignored.", "Turn off", "Keep on") {
                p.edit().putBoolean("eraseOn", false).commit(); refresh() }
        }
        val shots = Find.photos(this)
        if (shots.isNotEmpty()) item("Photos", "${shots.size} · tap to see", Pal.red) { photoSheet() }
        b.addView(btn("Ring test (5 seconds)", Btn.OUTLINE) {
            toast("Ringing for 5 seconds…"); Thread { Find.ring(applicationContext, 5_000) }.start()
        }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
    }

    /** what thief photo still needs, each with the tap that fixes it */
    private fun thiefNeeds(): List<Pair<String, () -> Unit>> {
        val n = ArrayList<Pair<String, () -> Unit>>()
        if (!Find.adminOn(this)) n += "locking" to { allowAdmin() }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            n += "camera" to { requestPermissions(arrayOf(Manifest.permission.CAMERA), 2) }
        if (!Settings.canDrawOverlays(this))
            n += "display over apps" to { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
        return n
    }

    private fun allowAdmin() = startActivity(Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, Find.admin(this))
        .putExtra(android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,
            "Lets Sentinel lock the screen when you text OWO LOCK, notice wrong unlock codes for the thief photo, and erase the phone if you turn on remote erase and text OWO ERASE. Nothing else."))

    private fun photoSheet() {
        val (dlg, box) = openSheet()
        box.addView(label("Who tried to unlock", 24f, Pal.ink, Fonts.serifMed))
        for (f in Find.photos(this)) {
            val bm = android.graphics.BitmapFactory.decodeFile(f.absolutePath) ?: continue
            box.addView(android.widget.ImageView(this).apply { setImageBitmap(bm); adjustViewBounds = true },
                lin(MATCH, WRAP).apply { topMargin = dpi(14) })
            box.addView(caps(f.name.substringBeforeLast("-").replace("_", "  ")), lin(MATCH, WRAP).apply { topMargin = dpi(4) })
        }
        box.addView(btn("Delete all photos", Btn.OUTLINE) {
            dlg.dismiss(); ask("Delete all thief photos?", "They can't be brought back.", "Delete", "Keep") {
                Find.photos(this).forEach { it.delete() }; refresh() } }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        box.addView(btn("Close") { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        refresh()
        if (missing() == listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) fixPermissions()
    }

    override fun onPause() { owo.removeCallbacks(idle); Love.onReply = null; Love.pause(this); Widgets.refresh(this); super.onPause() }

    // ---------------------------------------------------------------- about, support, updates
    private fun about() = aboutSheet("OWO Sentinel", "Guards your SIM cards. Finds your phone.",
        "If someone swaps your SIM card, Sentinel texts your trusted number with the phone's location, and keeps reporting for a day. " +
            "Text OWO LOCATE and your PIN to the phone to find it.",
        listOf(), "StarScientist7/owo-sentinel", onUpdate = { checkUpdates() }, onSupport = { supportSheet() }, onBackup = { backupSheet() }, onTour = { tour() })

    /** "Tell OWO what you think": anonymous, straight to STAR's inbox (kept and sent later when offline) */
    private fun feedbackCard(box: LinearLayout, dlg: android.app.Dialog) {
        box.addView(label("Tell OWO what you think", 22f, Pal.ink, Fonts.serifMed))
        fun field(h: String, lines: Int) = android.widget.EditText(this).apply {
            hint = h; setHintTextColor(alpha(Pal.muted, 0.85f)); setTextColor(Pal.ink); textSize = 15f; typeface = Fonts.serif
            background = shape(alpha(Pal.ink, 0.06f), dp(12f), dpi(1), alpha(Pal.ink, 0.14f))
            setPadding(dpi(14), dpi(12), dpi(14), dpi(12)); gravity = Gravity.TOP or Gravity.START
            if (lines == 1) isSingleLine = true else minLines = lines
            filters = arrayOf(android.text.InputFilter.LengthFilter(if (lines == 1) 120 else 1000))
        }
        val msg = field("An idea, a bug, a kind word…", 3)
        val reach = field("How can STAR reach you? (optional)", 1)
        box.addView(msg, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(reach, lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        val note = label("Anonymous, unless you add a way to reach you.", 12.5f, Pal.muted).apply { gravity = Gravity.CENTER }
        var busy = false
        box.addView(btn("Send to OWO") {
            val m = msg.text.toString().trim()
            if (m.length < 2) { msg.requestFocus(); note.text = "Write a few words first." }
            else if (!busy) {
                busy = true; note.text = "Sending…"
                Love.feedback(this, m, reach.text.toString()) { ok ->
                    busy = false; dlg.dismiss(); owo.react("save")
                    owoSay(if (ok) "thank you! STAR will read this ♥" else "got it! it's saved and will reach STAR soon ♥", true)
                }
            }
        }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(note, lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        box.addView(label("Prefer email? starscientist.contact@gmail.com", 12.5f, Pal.muted).apply {
            gravity = Gravity.CENTER; setPadding(0, dpi(6), 0, dpi(6)); paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
            setOnClickListener {
                val mail = "starscientist.contact@gmail.com"
                try { startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO,
                    android.net.Uri.parse("mailto:$mail?subject=" + android.net.Uri.encode("OWO Sentinel feedback")))) }
                catch (_: Exception) {
                    getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("email", mail))
                    note.text = "No email app here, so the address is copied ✓"
                }
            }
        }, lin(MATCH, WRAP).apply { topMargin = dpi(2) })
        box.addView(android.view.View(this).apply { setBackgroundColor(alpha(Pal.ink, 0.12f)) }, lin(MATCH, dpi(1)).apply { topMargin = dpi(20); bottomMargin = dpi(18) })
    }

    private val REQ_BACKUP = 4401
    private val REQ_RESTORE = 4402
    // ---- back up & restore (a .owo file the user keeps wherever they like) ----
    private fun backupSheet() {
        val (dlg, box) = openSheet()
        box.addView(label("Back up & restore", 26f, Pal.ink, Fonts.serifMed))
        box.addView(label("One small file with " + Backup.WHAT + ". Keep it somewhere safe (Downloads, Google Drive…) and restore it on a new phone. Your PIN, permissions and computer pairing stay on this phone: set those up again after restoring.",
            14f, Pal.muted, Fonts.serif).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(btn("Back up now") { dlg.dismiss()
            try { startActivityForResult(android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE)
                .setType("application/octet-stream").putExtra(android.content.Intent.EXTRA_TITLE, Backup.fileName()), REQ_BACKUP) }
            catch (_: Exception) { toastIt("This phone has no file picker") } }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(btn("Restore from a file", Btn.OUTLINE) { dlg.dismiss()
            try { startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE)
                .setType("*/*"), REQ_RESTORE) }
            catch (_: Exception) { toastIt("This phone has no file picker") } }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    private fun toastIt(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_LONG).show()

    @Deprecated("simple and enough here")
    override fun onActivityResult(req: Int, res: Int, data: android.content.Intent?) {
        super.onActivityResult(req, res, data)
        val uri = data?.data
        if (res != RESULT_OK || uri == null || (req != REQ_BACKUP && req != REQ_RESTORE)) return
        if (req == REQ_BACKUP) {
            val ok = try { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Backup.export(this).toByteArray()) }; true } catch (_: Exception) { false }
            toastIt(if (ok) "Backed up ✓ Keep that file safe." else "Couldn't save there. Try another place?")
            if (ok) owo.react("save")
            return
        }
        val text = try { contentResolver.openInputStream(uri)!!.use { s -> s.readBytes().takeIf { it.size < 2_000_000 }?.toString(Charsets.UTF_8) } } catch (_: Exception) { null }
        if (text == null) { toastIt("Couldn't read that file."); return }
        val (dlg, box) = openSheet()
        box.addView(label("Back up & restore", 26f, Pal.ink, Fonts.serifMed))
        box.addView(label("This replaces " + Backup.WHAT + " on this phone with what's in the backup.", 14f, Pal.muted, Fonts.serif).apply { setLineSpacing(0f, 1.25f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(btn("Restore it") { dlg.dismiss()
            val err = try { Backup.restore(this, text) } catch (_: Exception) { "Something in that backup didn't fit." }
            if (err != null) toastIt(err) else { toastIt("Restored ✓ Welcome back!"); recreate() } }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(btn("Cancel", Btn.OUTLINE) { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    /** once after an update: what changed, in a short list */
    private fun whatsNewSheet() {
        val (dlg, box) = openSheet()
        box.addView(label("What's new ✨", 26f, Pal.ink, Fonts.serifMed))
        box.addView(label("You're on ${Updater.current(this)}. Here's what OWO has been up to:", 13.5f, Pal.muted, Fonts.serif), lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        for ((t, l) in WhatsNew.ITEMS) {
            box.addView(label(t, 15.5f, Pal.ink, Fonts.serif).apply { paint.isFakeBoldText = true }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
            box.addView(label(l, 14f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(2) })
        }
        box.addView(btn("Got it, OWO") { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(22) })
        dlg.show(); owo.react("save")
    }

    /** a reply from STAR to this phone's feedback (shown once) */
    /** the app crashed last time: say sorry once, and offer to tell STAR what happened */
    /** Share: send the app itself (offline, no data for the friend) or just a link */
    private var wasWelcomed = false     // true from the second launch on: never ask for a code on top of the welcome

    private fun shareSheet() {
        Tour.used(this, "keepsakes")
        val (dlg, box) = openSheet()
        box.addView(label("Share OWO Sentinel", 26f, Pal.ink, Fonts.serifMed))
        Love.myCode(this)?.let { code ->
            val n = Love.brought(this)
            box.addView(label(if (n > 0) "Your invite code: $code · you've brought $n friend${if (n == 1) "" else "s"} 🏆" else "Your invite code: $code. Friends type it once and you get the credit 🏆",
                14f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        }
        box.addView(android.widget.LinearLayout(this).apply { gravity = Gravity.CENTER
            for ((t, art, need) in listOf(Triple("Silver Pin", R.drawable.keepsake_pin, 5), Triple("Gold Crown", R.drawable.keepsake_crown, 20))) { val got = Love.friends(this@MainActivity) >= need
                addView(android.widget.ImageView(this@MainActivity).apply { setImageResource(art); alpha = if (got) 1f else 0.35f; if (!got) colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) }) }, android.widget.LinearLayout.LayoutParams(dpi(30), dpi(30)).apply { marginStart = dpi(8) })
                addView(label(t, 14f, Pal.ink, Fonts.serif).apply { alpha = if (got) 1f else 0.35f; setPadding(dpi(6), 0, dpi(8), 0) }) }
        }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(label(Love.ladderLine(this), 13.5f, Pal.teal, Fonts.serif).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        if (Love.canThankFriend(this)) box.addView(label("Got a friend's code? Type it here ›", 14.5f, Pal.teal, Fonts.serif).apply { setPadding(0, dpi(12), 0, dpi(2)); setOnClickListener { dlg.dismiss(); inviteAskSheet() } }, lin(MATCH, WRAP))
        box.addView(btn("Send the app itself") { dlg.dismiss(); if (!ShareApp.sendApk(this)) ShareApp.send(this) }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(label(ShareApp.offlineLine(this), 14f, Pal.muted, Fonts.serif).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(label("Send a link instead", 15f, Pal.ink, Fonts.serif).apply { gravity = Gravity.CENTER; setPadding(0, dpi(16), 0, dpi(6)); setOnClickListener { dlg.dismiss(); ShareApp.send(this@MainActivity) } }, lin(MATCH, WRAP))
        box.addView(label("Not now", 15f, Pal.muted, Fonts.serif).apply { gravity = Gravity.CENTER; setPadding(0, dpi(10), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    /** asked once, on a new install's second launch: who sent you OWO? (credits the friend's code) */
    private fun inviteAskSheet() {
        Love.askedInvite(this)
        val (dlg, box) = openSheet()
        box.addView(label("Did a friend send you OWO?", 26f, Pal.ink, Fonts.serifMed))
        box.addView(label("Type their invite code. They get a trophy, you get OWO's eternal gratitude.", 15f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.3f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        val code = android.widget.EditText(this).apply {
            hint = "Their code, like K7F2X"; setHintTextColor(alpha(Pal.muted, 0.85f)); setTextColor(Pal.ink); textSize = 17f; typeface = Fonts.serif
            background = shape(alpha(Pal.ink, 0.06f), dp(12f), dpi(1), alpha(Pal.ink, 0.14f)); setPadding(dpi(14), dpi(12), dpi(14), dpi(12))
            isSingleLine = true; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(android.text.InputFilter.LengthFilter(8), android.text.InputFilter.AllCaps()); letterSpacing = 0.12f
        }
        box.addView(code, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        val why = label("", 13.5f, Pal.muted, Fonts.serif).apply { visibility = View.GONE }
        box.addView(why, lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        var busy = false
        box.addView(btn("Thank my friend") {
            if (busy) return@btn
            busy = true; why.visibility = View.GONE
            Love.redeem(this, code.text.toString()) { r ->
                busy = false
                if (r == null) { dlg.dismiss(); android.widget.Toast.makeText(this, "Done! Your friend just got a trophy 🏆", android.widget.Toast.LENGTH_LONG).show() }
                else { why.text = r; why.visibility = View.VISIBLE }
            }
        }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        box.addView(label("No, I found it myself", 15f, Pal.muted, Fonts.serif).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    /** a milestone reached: a square card for socials (each milestone offered once) */
    private fun bragSheet(n: Int) {
        val bmp = Brag.card(this, n)
        val (dlg, box) = openSheet()
        box.addView(label("Show it off? 🛡", 26f, Pal.ink, Fonts.serifMed))
        box.addView(label("A card for your socials. Your friends see you're protected, OWO gets a tiny ad. Everyone wins.", 14.5f, Pal.muted, Fonts.serif).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        val pic = android.widget.ImageView(this).apply {
            setImageBitmap(bmp); scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            clipToOutline = true; outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14f)) }
            }
        }
        box.addView(pic, lin(dpi(270), dpi(270)).apply { topMargin = dpi(16); gravity = Gravity.CENTER_HORIZONTAL })
        box.addView(btn("Share it") { Brag.answered(this, n); dlg.dismiss(); Brag.share(this, bmp) }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        box.addView(label("Not now", 15f, Pal.muted, Fonts.serif).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { Brag.answered(this@MainActivity, n); dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.setOnCancelListener { Brag.answered(this, n) }
        dlg.show()
    }

    /** a friend used this phone's code: celebrate once, nudge another share */
    private fun cheerSheet() {
        val n = Love.brought(this)
        val (dlg, box) = openSheet()
        box.addView(label("You brought a friend! 🏆", 26f, Pal.ink, Fonts.serifMed))
        box.addView(label(if (n == 1) "Someone joined OWO with your invite code. OWO is proud of you." else "$n friends have joined OWO with your code. OWO is considering naming a sandwich after you.",
            16f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.3f) }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(btn("Send it to one more") { dlg.dismiss(); shareSheet() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(label("Nice", 15f, Pal.muted, Fonts.serif).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    /** a keepsake reached (5 friends = Silver Pin, 20 = Gold Crown): shown once, a proper moment */
    private fun keepsakeSheet(tier: Int) {
        val n = Love.friends(this)
        val (dlg, box) = openSheet()
        if (tier >= 20 && !Perk.on) dlg.setOnDismissListener { if (!isFinishing) recreate() }   // the promotion takes effect
        box.addView(android.widget.ImageView(this).apply { setImageResource(if (tier >= 20) R.drawable.keepsake_crown else R.drawable.keepsake_pin); scaleX = .5f; scaleY = .5f; alpha = 0f; animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(150).setDuration(650).setInterpolator(android.view.animation.OvershootInterpolator(2.2f)).start() }, lin(dpi(150), dpi(150)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        box.addView(label(Love.keepsakeTitle(tier), 26f, Pal.ink, Fonts.serifMed))
        box.addView(label(Love.keepsakeLine(tier, n) + (if (tier >= 20) "\n\nPromotion: OWO is now Chief Officer. Navy cap, gold braid, and your seal gets the gold border stamp. Salute accepted." else ""),
            16f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.3f) }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(btn("Show it off") { dlg.dismiss(); if (!Brag.shareKeepsake(this, tier)) shareSheet() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(label("Wear it proudly", 15f, Pal.muted, Fonts.serif).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    private fun crashSheet() {
        val (dlg, box) = openSheet()
        box.addView(label("Oops, OWO tripped 🙈", 26f, Pal.ink, Fonts.serifMed))
        box.addView(label("OWO tripped over a cable and the app closed. Sorry! A short note about what broke (nothing personal) is on its way to STAR, so the fix comes in the next update.", 16f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.3f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        box.addView(label("Remember what you tapped just before? Telling STAR gets it fixed twice as fast. (Fixing speed not scientifically measured.)", 14f, Pal.muted, Fonts.serif).apply { setLineSpacing(0f, 1.25f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(btn("Tell STAR what happened") { dlg.dismiss(); supportSheet() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(label("Not now", 15f, Pal.muted, Fonts.serif).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    private fun replySheet(r: Love.Reply) {
        val (dlg, box) = openSheet()
        dlg.setOnDismissListener { Love.replyRead(this, r.id) }      // counted as read only once it was on screen
        box.addView(label("STAR replied ♥", 26f, Pal.ink, Fonts.serifMed))
        if (r.quote.isNotBlank()) box.addView(label("You wrote: “${r.quote}”", 13.5f, Pal.muted, Fonts.serif).apply { setLineSpacing(0f, 1.25f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(label(r.message, 16.5f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.3f); setTextIsSelectable(true) },
            lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        box.addView(btn("Thanks, OWO") { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        dlg.show(); owo.react("save")
    }

    /** right after a happy moment: a tip (or, where tipping can't work, a friend share). Once a month at most. */
    private fun tipSheet() {
        val (dlg, box) = openSheet()
        val tip = TipJar.canTip(this)
        box.addView(label("OWO did good today? 🛡", 26f, Pal.ink, Fonts.serifMed))
        box.addView(label(TipJar.line(this), 14.5f, Pal.muted, Fonts.serif).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        val go: () -> Unit = if (tip) ({ supportSheet() }) else ({ shareSheet() })
        box.addView(btn(if (tip) "Tip STAR ☕" else "Tell a friend") { TipJar.answered(this, true); dlg.dismiss(); go() }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        box.addView(label("Maybe later", 15f, Pal.muted, Fonts.serif).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { TipJar.answered(this@MainActivity, false); dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.setOnCancelListener { TipJar.answered(this, false) }
        dlg.show()
    }

    private fun supportSheet() {
        val (dlg, box) = openSheet()
        feedbackCard(box, dlg)
        box.addView(label("Support OWO", 28f, Pal.ink, Fonts.serifMed))
        box.addView(label(Support.NOTE, 14.5f, alpha(Pal.ink, 0.8f)).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.3f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(label(Support.SOON, 14.5f, alpha(Pal.ink, 0.8f)).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        box.addView(btn("Tell a friend") { dlg.dismiss(); shareSheet() }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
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
        if (!Tour.welcomed(this)) { WhatsNew.mark(this); Tour.welcome(this, "OWO Sentinel") { tour() }; return }
        if (WhatsNew.due(this)) { whatsNewSheet(); return }
        val t = Tour.pickTip(this, tips()) ?: return
        tipSlot.addView(Tour.tipCard(this, scroll, t), FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(14) })
    }

    private fun stSeal() = Stop("the seal", "Green and stamped ARMED means I'm watching your SIM cards. It turns red if a strange SIM shows up.", { listOf(seal, stateLine) })
    private fun stCards() = Stop("your SIM cards", "Tap Arm once with your own SIMs inside, so I know them. A new SIM later means an alert.", { listOf(sims, armBtn) })
    private fun stForm() = Stop("holder's settings", "The trusted number gets the alert texts. With the PIN, text OWO LOCATE and the PIN to this phone to find it.", { listOf(form) })
    private fun stAbout() = Stop("share and  i ", "The paper plane shares OWO Sentinel with a friend. The  i  holds updates, Support OWO, and this tour again.", { listOf(shareView, aboutView) },
        extra = "Show me the About page" to { Tour.aboutNext = true; about() })
    private fun stKeep() = Stop("keepsakes", "Friends who type your invite code earn you keepsakes: 5 friends get you the Silver Pin, 20 get you the Gold Crown plus a promotion to Chief Officer. Your code and how close you are live under the paper plane.", { listOf(shareView) })
    private fun tourStops() = listOf(stSeal(), stCards(),
        Stop("particulars", "When I last checked, whether lost mode is on, and the last thing that happened.", { listOf(rows) }),
        stForm(), stKeep(), stAbout())
    private fun tour() { scroll.smoothScrollTo(0, 0); Tour.run(this, scroll, tourStops()) }

    private fun has(pkg: String) = try { packageManager.getPackageInfo(pkg, 0); true } catch (e: Exception) { false }
    private val site = "https://starscientist7.github.io/owo/"
    /** OWO recommends his siblings, but only the apps this phone doesn't already have */
    private fun promos() = listOf(
        Triple("com.owo.tik", "promo_tik", "My friend OWO TIK saves videos, songs and pictures from a link in almost any app, in the best quality, and shows the data cost first."),
        Triple("com.owo.buzz", "promo_buzz", "OWO Buzz is an alarm that only vibrates: it wakes you without waking the whole room."),
        Triple("com.owo.planner", "promo_planner", "OWO Planner turns big goals into small steps, with streaks and keepsakes to earn."),
        Triple("com.owo.volt", "promo_volt", "OWO Volt's charger guard sounds a siren if someone pulls your charger while the phone is locked."),
    ).filter { !has(it.first) }.map { (_, id, text) -> Tip(id, text, link = "Get it free →" to site) }

    /** two Sentinel tips, then one OWO sibling, and so on */
    private fun tips(): List<Tip> {
        val t = listOfNotNull(
            if (Love.friends(this) >= 20) null else Tip("keepsakes", "Bring 5 friends with your invite code and you get the Silver Pin. Bring 20 for the Gold Crown and a promotion to Chief Officer. Bragging rights included.", stKeep()),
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
