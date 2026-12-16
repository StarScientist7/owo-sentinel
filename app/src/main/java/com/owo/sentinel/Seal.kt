package com.owo.sentinel

// OWO Sentinel "security document" kit: security-paper cream + teal guilloche (forest green at night),
// red only for an alert. Fonts: IBM Plex Serif + Plex Mono (SIL OFL).

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Sentinel's perk for the Gold Crown (20 friends): OWO's Chief Officer uniform and a gold border stamp */
object Perk { var on = false }

object Pal {
    var dark = false
    var bg = 0; var card = 0; var ink = 0; var muted = 0; var line = 0
    var teal = 0; var green = 0; var gold = 0; var red = 0; var onTeal = 0
    private fun c(v: Long) = v.toInt()
    fun load(ctx: Context) {
        dark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        if (dark) {
            bg = c(0xFF0C1512); card = c(0xFF13201B); ink = c(0xFFE4EDE7); muted = c(0xFF7F918A); line = c(0xFF22332C)
            teal = c(0xFF4FB3A0); green = c(0xFF4FC28A); gold = c(0xFFD2AE5A); red = c(0xFFE5584A); onTeal = c(0xFF0C1512)
        } else {
            bg = c(0xFFEEF0E6); card = c(0xFFF8F9F3); ink = c(0xFF1D2A26); muted = c(0xFF6F7A73); line = c(0xFFD6DBCC)
            teal = c(0xFF2E7D6F); green = c(0xFF1F7A4D); gold = c(0xFFB08D3C); red = c(0xFFC0392B); onTeal = c(0xFFF8F9F3)
        }
        Perk.on = Love.friends(ctx) >= 20
    }
}

object Fonts {
    lateinit var serif: Typeface; lateinit var serifMed: Typeface; lateinit var serifIt: Typeface
    lateinit var mono: Typeface; lateinit var monoMed: Typeface
    fun load(ctx: Context) {
        if (::serif.isInitialized) return
        fun f(n: String) = Typeface.createFromAsset(ctx.assets, "fonts/$n.ttf")
        serif = f("serif"); serifMed = f("serif-medium"); serifIt = f("serif-italic"); mono = f("mono"); monoMed = f("mono-medium")
    }
}

fun Context.dp(v: Float) = v * resources.displayMetrics.density
fun Context.dpi(v: Number) = dp(v.toFloat()).roundToInt()
fun alpha(c: Int, a: Float) = (c and 0x00FFFFFF) or ((a * 255).roundToInt() shl 24)
fun shape(color: Int, radius: Float, stroke: Int = 0, strokeColor: Int = 0) = GradientDrawable().apply {
    setColor(color); cornerRadius = radius; if (stroke > 0) setStroke(stroke, strokeColor)
}
fun ripple(content: Drawable?, radius: Float) =
    RippleDrawable(ColorStateList.valueOf(alpha(Pal.teal, 0.15f)), content, shape(Color.WHITE, radius))
fun Context.label(text: CharSequence, sp: Float, color: Int = Pal.ink, tf: Typeface = Fonts.serif) = TextView(this).apply {
    this.text = text; textSize = sp; setTextColor(color); typeface = tf
}
/** small printed caps, like the field labels on a passport page */
fun Context.caps(text: String, color: Int = Pal.muted) = label(text.uppercase(), 10.5f, color, Fonts.monoMed).apply { letterSpacing = 0.14f }
fun lin(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)
const val MATCH = -1
const val WRAP = -2

/** a page of the document: paper card with a hairline frame inset, like printed security borders */
class PageBg(private val ctx: Context, var frame: Int = Pal.line) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    override fun draw(c: Canvas) {
        val b = bounds; val rad = ctx.dp(14f)
        r.set(b); p.style = Paint.Style.FILL; p.color = Pal.card; c.drawRoundRect(r, rad, rad, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = ctx.dp(1f); p.color = Pal.line; c.drawRoundRect(r, rad, rad, p)
        val i = ctx.dp(5f); r.inset(i, i); p.color = alpha(frame, 0.55f); p.strokeWidth = ctx.dp(0.7f)
        c.drawRoundRect(r, rad - i, rad - i, p)
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

fun Context.page(v: View, pad: Int = 18, frame: Int = Pal.line) = v.apply {
    background = PageBg(this@page, frame); setPadding(dpi(pad), dpi(pad), dpi(pad), dpi(pad))
}

enum class Btn { TEAL, OUTLINE, RED }

fun Context.btn(t: String, kind: Btn = Btn.TEAL, click: () -> Unit) =
    label(t, 15f, when (kind) { Btn.TEAL -> Pal.onTeal; Btn.OUTLINE -> Pal.ink; Btn.RED -> Pal.red }, Fonts.serifMed).apply {
        gravity = Gravity.CENTER; setPadding(dpi(18), dpi(14), dpi(18), dpi(14))
        background = ripple(when (kind) {
            Btn.TEAL -> shape(Pal.teal, dp(12f)); Btn.OUTLINE -> shape(0, dp(12f), dpi(1), Pal.line)
            Btn.RED -> shape(0, dp(12f), dpi(1), alpha(Pal.red, 0.7f))
        }, dp(12f))
        setOnClickListener { click() }
    }

/** The guilloche rosette, drawn from overlapping hypotrochoids like banknote/passport security print.
 *  Grey and still when disarmed; teal, slowly counter-rotating (hologram-like) and stamped ARMED when armed. */
class Guilloche(ctx: Context) : View(ctx) {
    var armed = false
        set(v) { field = v; invalidate() }
    var alert = false
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val t0 = SystemClock.uptimeMillis()
    // (scale, wobble, lobes, copies, speed)
    private val bands = listOf(Band(0.96f, 0.07f, 36, 3, 1f), Band(0.80f, 0.12f, 24, 3, -1.4f),
        Band(0.62f, 0.16f, 16, 3, 1.8f), Band(0.44f, 0.22f, 10, 2, -2.4f))
    private class Band(val scale: Float, val wob: Float, val m: Int, val copies: Int, val speed: Float) { val path = Path() }

    override fun onMeasure(w: Int, h: Int) { val s = MeasureSpec.getSize(w); setMeasuredDimension(s, (s * 0.82f).toInt()) }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val r = min(w, h) * 0.46f
        for (b in bands) {
            b.path.reset()
            val a = r * b.scale * (1 - b.wob); val d = r * b.scale * b.wob
            var i = 0
            while (i <= 1440) {
                val t = i / 1440.0 * 2 * Math.PI
                val x = (a * cos(t) + d * cos(b.m * t)).toFloat(); val y = (a * sin(t) - d * sin(b.m * t)).toFloat()
                if (i == 0) b.path.moveTo(x, y) else b.path.lineTo(x, y); i++
            }
            b.path.close()
        }
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = min(width, height) * 0.46f
        val secs = (SystemClock.uptimeMillis() - t0) / 1000f
        val col = when { alert -> Pal.red; armed -> Pal.teal; else -> Pal.muted }
        c.save(); c.translate(cx, cy)
        for ((k, b) in bands.withIndex()) {
            p.strokeWidth = context.dp(0.75f)
            p.color = alpha(col, if (armed || alert) 0.55f + 0.1f * k else 0.32f)
            for (j in 0 until b.copies) {
                c.save()
                c.rotate(j * 360f / (b.m * b.copies) + if (armed || alert) secs * b.speed * 2f else 0f)
                c.drawPath(b.path, p); c.restore()
            }
        }
        // centre emblem
        p.strokeWidth = context.dp(1.2f); p.color = alpha(col, 0.9f)
        c.drawCircle(0f, 0f, r * 0.27f, p); p.strokeWidth = context.dp(0.6f); c.drawCircle(0f, 0f, r * 0.24f, p)
        p.style = Paint.Style.FILL; p.color = Pal.card; c.drawCircle(0f, 0f, r * 0.235f, p); p.style = Paint.Style.STROKE
        txt.color = Pal.ink; txt.typeface = Fonts.serifMed; txt.textSize = r * 0.13f
        c.drawText("OWO", 0f, r * 0.01f, txt)
        txt.typeface = Fonts.monoMed; txt.textSize = r * 0.05f; txt.letterSpacing = 0.25f; txt.color = Pal.muted
        c.drawText("SENTINEL", 0f, r * 0.1f, txt); txt.letterSpacing = 0f
        c.restore()
        // the stamp
        if (armed || alert) {
            c.save(); c.translate(cx + r * 0.42f, cy + r * 0.52f); c.rotate(-11f)
            val chief = Perk.on && !alert                     // Gold Crown: the chief's gold border stamp
            val sc = if (alert) Pal.red else if (chief) (if (Pal.dark) 0xFFE6C15A.toInt() else 0xFFB8892A.toInt()) else Pal.green
            txt.typeface = Fonts.monoMed; txt.textSize = r * 0.12f; txt.letterSpacing = 0.2f; txt.color = alpha(sc, 0.88f)
            val word = if (alert) "ALERT" else if (chief) "★ ARMED ★" else "ARMED"
            val w = txt.measureText(word) / 2 + r * 0.07f; val hh = r * 0.11f
            p.color = alpha(sc, 0.88f); p.strokeWidth = context.dp(2f)
            c.drawRoundRect(-w, -hh, w, hh * 0.75f, context.dp(4f), context.dp(4f), p)
            p.strokeWidth = context.dp(0.8f)
            c.drawRoundRect(-w + context.dp(3f), -hh + context.dp(3f), w - context.dp(3f), hh * 0.75f - context.dp(3f), context.dp(3f), context.dp(3f), p)
            c.drawText(word, 0f, hh * 0.32f, txt); txt.letterSpacing = 0f
            c.restore()
        }
        if (armed || alert) postInvalidateOnAnimation()
    }
}

/** a SIM card drawn like an ID card: gold chip, carrier, slot and a KNOWN tick */
class SimCard(ctx: Context, private val slot: String, private val carrier: String, private val known: Boolean) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), context.dpi(86))
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = context.dp(1f)
        r.set(d, d, w - d, h - d)
        p.style = Paint.Style.FILL; p.color = Pal.card; c.drawRoundRect(r, d * 12, d * 12, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d; p.color = if (known) alpha(Pal.teal, 0.6f) else alpha(Pal.red, 0.7f)
        c.drawRoundRect(r, d * 12, d * 12, p)
        // faint guilloche wave across the card
        p.strokeWidth = d * 0.6f; p.color = alpha(Pal.teal, 0.18f)
        for (k in 0 until 5) {
            val path = Path(); var x = 0f
            while (x <= w) { val y = h * 0.5f + sin(x / (d * 14) + k * 0.8f) * h * 0.28f; if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y); x += 3f }
            c.drawPath(path, p)
        }
        // chip
        val cx = d * 18; val cy = h / 2 - d * 14
        r.set(cx, cy, cx + d * 34, cy + d * 28)
        p.style = Paint.Style.FILL; p.color = Pal.gold; c.drawRoundRect(r, d * 5, d * 5, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d; p.color = alpha(0xFF000000.toInt(), 0.25f)
        c.drawLine(r.left, r.centerY(), r.right, r.centerY(), p); c.drawLine(r.centerX(), r.top, r.centerX(), r.bottom, p)
        c.drawRoundRect(r.left + d * 9, r.top + d * 7, r.right - d * 9, r.bottom - d * 7, d * 3, d * 3, p)
        // text
        p.style = Paint.Style.FILL
        p.color = Pal.muted; p.typeface = Fonts.monoMed; p.textSize = d * 10; p.letterSpacing = 0.14f
        c.drawText("SIM $slot", d * 66, h / 2 - d * 8, p)
        p.color = Pal.ink; p.typeface = Fonts.serifMed; p.textSize = d * 19; p.letterSpacing = 0f
        c.drawText(carrier, d * 66, h / 2 + d * 16, p)
        p.typeface = Fonts.monoMed; p.textSize = d * 10.5f; p.letterSpacing = 0.14f; p.textAlign = Paint.Align.RIGHT
        p.color = if (known) Pal.green else Pal.red
        c.drawText(if (known) "KNOWN ✓" else "NEW / UNKNOWN", w - d * 16, d * 22, p)
        p.textAlign = Paint.Align.LEFT; p.letterSpacing = 0f
    }
}

@Suppress("DEPRECATION")
fun Activity.sealWindow() {
    window.statusBarColor = Color.TRANSPARENT
    window.navigationBarColor = Pal.bg
    window.setBackgroundDrawable(ColorDrawable(Pal.bg))
    var f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    if (!Pal.dark) f = f or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    window.decorView.systemUiVisibility = f
}

/** security-paper background: faint fine wavy lines across the page */
class PaperBg(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    override fun onDraw(c: Canvas) {
        c.drawColor(Pal.bg)
        val w = width.toFloat(); val h = height.toFloat(); val d = context.dp(1f)
        p.strokeWidth = d * 0.5f; p.color = alpha(Pal.teal, if (Pal.dark) 0.07f else 0.09f)
        var y = 0f; var k = 0
        while (y < h) {
            val path = Path(); var x = 0f
            while (x <= w) { val yy = y + sin(x / (d * 22) + k * 0.55f) * d * 6; if (x == 0f) path.moveTo(x, yy) else path.lineTo(x, yy); x += 4f }
            c.drawPath(path, p); y += d * 9; k++
        }
    }
}

fun Context.scrim() = View(this).apply {
    background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Pal.bg, alpha(Pal.bg, 0.92f), alpha(Pal.bg, 0f)))
}

fun Activity.openSheet(): Pair<Dialog, LinearLayout> {
    val dlg = Dialog(this)
    val r = dp(20f)
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dpi(22), dpi(10), dpi(22), dpi(26))
        background = GradientDrawable().apply { setColor(Pal.card); setStroke(dpi(1), Pal.line); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
    }
    box.addView(View(this).apply { background = shape(Pal.line, dp(2f)) }, lin(dpi(38), dpi(4)).apply { bottomMargin = dpi(18) })
    dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dlg.setContentView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(box) })
    dlg.window!!.apply {
        setBackgroundDrawable(ColorDrawable(0)); setLayout(MATCH, WRAP); setGravity(Gravity.BOTTOM)
        setWindowAnimations(android.R.style.Animation_InputMethod); setDimAmount(0.45f)
    }
    return dlg to box
}

fun Activity.ask(title: String, msg: String, yes: String, no: String, onYes: () -> Unit) {
    val (dlg, box) = openSheet()
    box.addView(label(title, 24f, Pal.ink, Fonts.serifMed).apply { gravity = Gravity.CENTER })
    box.addView(label(msg, 15f, alpha(Pal.ink, 0.8f)).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.3f) },
        lin(MATCH, WRAP).apply { topMargin = dpi(10) })
    box.addView(btn(yes) { dlg.dismiss(); onYes() }, lin(MATCH, WRAP).apply { topMargin = dpi(22) })
    box.addView(btn(no, Btn.OUTLINE) { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
    dlg.show()
}

fun Activity.aboutSheet(name: String, tagline: String, blurb: String, rows: List<Pair<String, String>>, repo: String,
                        onUpdate: (() -> Unit)? = null, onSupport: (() -> Unit)? = null, love: Boolean = false, onTour: (() -> Unit)? = null, onBackup: (() -> Unit)? = null) {
    val (dlg, box) = openSheet()
    val stops = ArrayList<Stop>(); val details = ArrayList<View>()      // the About tour, built alongside the sheet
    box.addView(ImageView(this).apply { setImageResource(applicationInfo.icon) }, lin(dpi(64), dpi(64)))
    box.addView(label(name, 28f, Pal.ink, Fonts.serifMed), lin(WRAP, WRAP).apply { topMargin = dpi(8) })
    val ver = packageManager.getPackageInfo(packageName, 0).versionName
    box.addView(caps("Document no. $ver", Pal.teal).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP))
    box.addView(label(tagline, 16f, Pal.muted, Fonts.serifIt).apply { gravity = Gravity.CENTER }, lin(WRAP, WRAP).apply { topMargin = dpi(6) })
    box.addView(label(blurb, 14.5f, alpha(Pal.ink, 0.8f)).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.3f) },
        lin(MATCH, WRAP).apply { topMargin = dpi(12) })
    // love tracker card is TIK-only now; Love.kt still sends the anonymous stats for OWO STATS
    box.addView(View(this), lin(1, dpi(14)))
    val all = listOf("PART OF" to "The OWO apps") + rows +
        listOf("FONTS" to "IBM Plex Serif & Plex Mono (SIL Open Font Licence)", "SOURCE" to "github.com/$repo")
    for ((k, v) in all) {
        box.addView(View(this).apply { setBackgroundColor(Pal.line) }, lin(MATCH, dpi(1)))
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(11), 0, dpi(11)) }
        r.addView(caps(k), lin(dpi(92), WRAP))
        r.addView(label(v, 14f, if (k == "SOURCE") Pal.teal else Pal.ink), lin(0, WRAP, 1f))
        if (k == "SOURCE") r.setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo"))) }
        box.addView(r, lin(MATCH, WRAP)); details += r
    }
    stops += Stop("the details", "What this app is part of, its fonts, and its source code: tap SOURCE to see every line on GitHub.", { details })
    fun TextView.small() = apply { textSize = 14f; setPadding(paddingLeft, dpi(11), paddingRight, dpi(11)) }   // slimmer buttons
    onSupport?.let { f -> (btn("Support & feedback ♥") { dlg.dismiss(); f() }.small()).let { b -> box.addView(b, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        stops += Stop("support & feedback", "Tell OWO what you think (an idea, a bug, a kind word), straight to the person who makes it. And if OWO helps you, a small tip is welcome. Totally optional.", { listOf(b) }) } }
    box.addView(Love.shareRow(this, { t, s, c -> label(t, s, c) }, Pal.ink, Pal.muted, Pal.teal, Pal.line, ask = { off -> countsOffSheet(off) }))
    // the little tools: one row of drawn tiles instead of a stack of buttons (room for more later, same height)
    val tools = LinearLayout(this)
    val doodles = mutableListOf<Doodle>()
    fun tile(word: String, d: Doodle, go: () -> Unit) {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(0, dpi(12), 0, dpi(10)); background = shape(Pal.card, dp(4f), dpi(1), Pal.line)
            contentDescription = word; isClickable = true
            setOnClickListener { d.sketch(0, 300); performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); postDelayed({ dlg.dismiss(); go() }, 330) }
        }
        t.addView(d, lin(dpi(40), dpi(40)))
        t.addView(TextView(this).apply { text = word; textSize = 13.5f; setTextColor(Pal.muted); typeface = Fonts.serifIt; gravity = Gravity.CENTER },
            lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        tools.addView(t, lin(0, WRAP, 1f).apply { if (tools.childCount > 0) leftMargin = dpi(8) })
        doodles += d
    }
    onUpdate?.let { f -> tile("Updates", Doodle(this, "M28,28 L72,28 L72,72 L28,72 Z", accent = "M16,16 L84,16 L84,84 L16,84 Z", mark = "M50,35 L54,46 L65,46 L56,53 L59,64 L50,57 L41,64 L44,53 L35,46 L46,46 Z", inkC = Pal.ink, accentC = Pal.teal, markC = Pal.gold, dashed = true), f) }
    onBackup?.let { f -> tile("Back up", Doodle(this, "M24,10 L76,10 L76,90 L24,90 Z M31,10 L31,90", accent = "O54,42,13 M54,32 L54,52 M44,42 L64,42", mark = "M42,68 L66,68 M46,76 L62,76", inkC = Pal.ink, accentC = Pal.teal, markC = Pal.gold), f) }
    onTour?.let { f -> tile("Tour", Doodle(this, "O50,50,36 M50,8 L50,14 M50,86 L50,92 M8,50 L14,50 M86,50 L92,50", accent = "M50,50 L57,50 L50,80 L43,50 Z", mark = "M50,20 L57,50 L43,50 Z", inkC = Pal.ink, accentC = Pal.teal, markC = Pal.red), f) }
    if (tools.childCount > 0) {
        box.addView(tools, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        stops += Stop("the little tools", "Updates checks for a new version right now. Back up saves your trusted number and choices to a file. Tour replays the walk-through.", { listOf(tools) })
    }
    dlg.setOnShowListener { doodles.forEachIndexed { n, d -> d.sketch(250L + n * 110L) } }
    var touring = false
    dlg.setOnDismissListener { if (touring) Tour.back() }      // closing the sheet mid-About-tour ends that tour (only that one)
    dlg.show()
    if (Tour.aboutNext) { Tour.aboutNext = false
        box.postDelayed({ touring = true
            Tour.run(this, box.parent as ScrollView, stops, onEnd = { touring = false }, root = dlg.findViewById(android.R.id.content)) }, 450) }
}

/** the tiny "why" before counts go off, in this app's own sheet style */
fun Activity.countsOffSheet(off: () -> Unit) {
    val (dlg, box) = openSheet()
    box.addView(label("Before you switch off…", 26f, Pal.ink, Fonts.serifMed))
    box.addView(label(Love.WHY, 15f, Pal.ink, Fonts.serif).apply { setLineSpacing(0f, 1.3f) }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
    box.addView(btn("Keep sharing ♥") { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
    box.addView(label("Switch off", 15f, Pal.muted, Fonts.serif).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss(); off() } }, lin(MATCH, WRAP))
    dlg.show()
}
