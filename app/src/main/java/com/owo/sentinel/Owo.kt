package com.owo.sentinel

// OWO, the border-officer edition: Sentinel's little mascot. Same OWO as in TIK, Buzz, Planner and Volt (two
// round "O" eyes, a "w" mouth), here in a teal peaked officer's cap with a gold badge, on Sentinel's security-
// document page (light or dark, like the phone). Drawn in code, no images, never makes a sound.
// Lives on a see-through layer over the header; floors = the space after "Sentinel" and after the tagline.
// Acts every 8-15 s: inspecting a SIM card with a magnifier, stamping CHECKED, lookout with binoculars,
// radio check, night shift nap (cap over his eyes). States: lost mode = red light on his cap, binoculars up.

import android.animation.ValueAnimator
import android.graphics.RadialGradient
import android.graphics.Shader
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class Owo(c: Context, private val portrait: Boolean = false) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rr = RectF()
    private val moving = ValueAnimator.areAnimatorsEnabled()
    private val PIf = PI.toFloat()

    // ---- the scene (stage mode) ----
    private var floorsOf: (() -> List<RectF>)? = null
    private var hideOf: (() -> RectF?)? = null
    private var avoidOf: (() -> List<RectF>)? = null
    /** lost mode: a red light flashes on his cap and he keeps the binoculars up, scanning */
    var alert = false
        set(v) { if (field != v) { field = v; if (v) endAct(); kick() } }
    fun scene(floors: () -> List<RectF>, hide: () -> RectF?, avoid: () -> List<RectF> = { emptyList() }) {
        floorsOf = floors; hideOf = hide; avoidOf = avoid
    }

    // ---- speech ----
    private var speech = ""; private var speechT = -1f; private var speechDur = 0f
    private var speechLayout: android.text.StaticLayout? = null
    private val tp = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG)
    private var held = ""
    private fun sayHeld() { if (held.isNotEmpty()) { val h = held; held = ""; postDelayed({ say(h) }, 900) } }
    fun say(text: String) {
        if (!portrait && !onStage && text.isNotBlank()) { held = text; return }   // not out yet: say it when he walks on
        if (portrait || !onStage || text.isBlank()) return
        speech = text; speechT = 0f; speechLayout = null
        speechDur = (2.4f + text.length * 0.055f).coerceIn(2.8f, 6.5f)
        if (!moving) postDelayed({ speech = ""; speechT = -1f; invalidate() }, (speechDur * 1000).toLong())
        kick(); invalidate()
    }
    var talk: ((String) -> Unit)? = null
    private fun floors() = floorsOf?.invoke()?.filter { it.width() >= body * 3.2f }.orEmpty()

    // ---- where he is ----
    private var x = -1f; private var gy = -1f
    private var target = -1f
    private var floor = 0
    private var face = -1f
    private var onStage = !moving || portrait
    private var last = 0L
    private var clock = 0f
    private var hopT = -1f; private var hx0 = 0f; private var hy0 = 0f; private var hx1 = 0f; private var hy1 = 0f; private var hopTo = 0
    private var hopDur = 0.6f

    private var nextBlink = 2f; private var blinkT = -1f
    private var nextGlance = 3f; private var look = 0f; private var lookTo = 0f; private var lookDown = 0f
    private var nextStroll = 6f
    private var jumpT = -1f; private var waveT = -1f; private var nodT = -1f
    // ---- picked up by a finger ----
    private var pressed = false; private var dragging = false
    private var downX = 0f; private var downY = 0f
    private var dragX = 0f; private var dragG = 0f; private var swing = 0f; private var lastDragX = 0f
    private var fallT = -1f; private var fx0 = 0f; private var fg0 = 0f; private var fx1 = 0f; private var fg1 = 0f
    private var fallFloor = 0; private var fallDur = 0.4f; private var landT = -1f
    private val slop = android.view.ViewConfiguration.get(c).scaledTouchSlop

    // ---- acts ----
    private var act = ""; private var actT = 0f; private var actReady = false; private var nextAct = 9f
    private class Bit(val x: Float, val glyph: String, val color: Int, val life: Float, val rise: Float, var t: Float = 0f, val dy: Float = 0f)
    private val bits = ArrayList<Bit>(); private var bitEvery = 0f
    private var count = 0
    private var propX = 0f                                  // where a prop (pot, steps, ember) stands

    private fun d(v: Float) = context.dp(v)
    private val body get() = d(13f)
    private val k get() = if (portrait) height / context.dp(56f) else 1f
    private val wide get() = width / k
    private fun cur() = floors().getOrNull(floor) ?: floors().firstOrNull()
    private fun lo() = (cur()?.left ?: 0f) + body * 1.5f
    private fun hi() = (cur()?.right ?: wide) - body * 1.5f

    init {
        contentDescription = "OWO, Sentinel's little mascot"
        if (portrait) nextAct = 1e9f
    }

    override fun onMeasure(w: Int, h: Int) =
        if (portrait) setMeasuredDimension(resolveSize(context.dpi(56), w), resolveSize(context.dpi(56), h))
        else setMeasuredDimension(MeasureSpec.getSize(w),
            if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) MeasureSpec.getSize(h) else 0)

    fun wave() { if (moving) { waveT = 0f; kick() } }

    /** on opening: he hops down from behind the (i) onto the first floor that fits him */
    fun enter() {
        if (!moving || portrait) { onStage = true; place(); invalidate(); sayHeld(); return }
        if (onStage) return
        val f = floors().firstOrNull() ?: run { postDelayed({ enter() }, 800); return }   // layout not ready yet
        val h = hideOf?.invoke()
        onStage = true; floor = 0; face = -1f; sayHeld()
        if (h == null) { place(); kick(); return }
        x = h.centerX(); gy = h.bottom - d(2f)
        hx0 = x; hy0 = gy; hopTo = 0
        hx1 = (f.left + f.width() * (0.5f + Random.nextFloat() * 0.3f)).coerceIn(f.left + body * 1.5f, f.right - body * 1.5f)
        hy1 = f.bottom; hopDur = 0.75f; hopT = 0f
        kick()
    }
    private fun place() {
        if (portrait) return
        val f = floors().firstOrNull() ?: return
        floor = 0; gy = f.bottom; x = (lo() + hi()) / 2; target = x
    }

    // ---------------------------------------------------------------- reactions (called by Planner)
    fun react(what: String) {
        if (!onStage || portrait || !moving) return
        when (what) {
            "arm" -> { endAct(); startAct("salute") }
            "save" -> { endAct(); nodT = 0f; bits += Bit(x + body * 0.8f, "✓", Pal.green, 1.0f, d(14f)) }
            "test" -> { endAct(); startAct("radio") }
            "clear" -> { endAct(); jumpT = 0f; startAct("cheer") }
            "need" -> { endAct(); waveT = 0f }
        }
        kick()
    }

    // ---------------------------------------------------------------- touch
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (portrait || !onStage || !moving) return false
        val r = body
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val near = hopT < 0 && fallT < 0 && abs(e.x - x) < r * 2.2f && abs(e.y - (gy - r * 1.3f)) < r * 2.2f
                if (!near) return false
                pressed = true; downX = e.x; downY = e.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!pressed) return false
                if (!dragging && kotlin.math.hypot(e.x - downX, e.y - downY) > slop) {
                    dragging = true; parent?.requestDisallowInterceptTouchEvent(true)
                    endAct(); jumpT = -1f; waveT = -1f
                    lastDragX = x
                }
                if (dragging) { holdAt(e.x, e.y); kick() }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) drop()
                else if (pressed) {
                    val wasNapping = act == "nap"
                    endAct(); jumpT = 0f; waveT = if (wasNapping) -1f else 0f
                    if (wasNapping) bits += Bit(x, "!", Pal.red, 0.9f, d(12f))
                    face = if (Random.nextBoolean()) -1f else 1f; kick(); performClick()
                    talk?.invoke(if (wasNapping) OwoLines.wake() else if (Random.nextInt(3) == 0) OwoLines.tap() else "")
                }
                pressed = false
            }
            MotionEvent.ACTION_CANCEL -> { if (dragging) drop(); pressed = false }
        }
        return true
    }

    private fun holdAt(fx: Float, fy: Float) {
        val r = body
        dragX = fx.coerceIn(r * 1.3f, width - r * 1.3f)
        dragG = (fy + r * 2.2f).coerceIn(r * 2.4f, height.toFloat() + r * 0.5f)
    }

    private fun drop() {
        dragging = false; pressed = false
        val fl = floors()
        if (fl.isEmpty()) { x = dragX; gy = dragG; target = x; return }
        val r = body
        fun cost(f: RectF): Float {
            val out = when { dragX < f.left -> f.left - dragX; dragX > f.right -> dragX - f.right; else -> 0f }
            val below = f.bottom - dragG
            return out + (if (below >= -r) below * 0.6f else -below * 2f)
        }
        val i = fl.indices.minBy { cost(fl[it]) }
        val f = fl[i]
        fx0 = dragX; fg0 = dragG
        fx1 = dragX.coerceIn(f.left + r * 1.5f, f.right - r * 1.5f); fg1 = f.bottom
        fallFloor = i
        fallDur = (0.18f + kotlin.math.sqrt(abs(fg1 - fg0) / d(300f))).coerceIn(0.18f, 0.6f)
        fallT = 0f; kick()
        if (Random.nextInt(3) == 0) talk?.invoke(OwoLines.drop())
    }
    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (portrait) { x = wide / 2; target = x; return }
        if (onStage && gy < 0) post { place(); invalidate() }
    }

    // ---- runs only while visible ----
    private val seen = Rect()
    private fun visible() = isAttachedToWindow && windowVisibility == VISIBLE && isShown && getGlobalVisibleRect(seen)
    private var ticking = false
    private fun kick() { if (moving && !ticking) { ticking = true; last = 0L; postInvalidateOnAnimation() } }
    private val retry = Runnable { if (visible()) kick() else recheck() }
    private fun recheck() { removeCallbacks(retry); postDelayed(retry, 600) }
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) kick() }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        kick(); if (portrait) postDelayed({ wave() }, 250)
    }
    override fun onDetachedFromWindow() { removeCallbacks(retry); ticking = false; super.onDetachedFromWindow() }

    // ---------------------------------------------------------------- life
    private fun step(dt: Float) {
        clock += dt
        val napping = act == "nap" && actReady
        nextBlink -= dt
        if (nextBlink <= 0 && !napping) { blinkT = 0f; nextBlink = 2.5f + Random.nextFloat() * 2.5f; if (Random.nextInt(5) == 0) nextBlink = 0.35f }
        if (blinkT >= 0) { blinkT += dt; if (blinkT > 0.16f) blinkT = -1f }
        nextGlance -= dt
        if (alert && act.isEmpty()) { lookTo = sin(clock * 1.3f) * 1f; lookDown = 0f }
        else if (nextGlance <= 0 && act.isEmpty()) {
            lookTo = listOf(-1f, -0.5f, 0f, 0f, 0.5f, 1f).random(); lookDown = 0f
            nextGlance = 1.5f + Random.nextFloat() * 3f
        }
        look += (lookTo - look) * (dt * 6f).coerceAtMost(1f)
        bits.forEach { it.t += dt }; bits.removeAll { it.t > it.life }
        if (jumpT >= 0) { jumpT += dt; if (jumpT > 0.45f) jumpT = -1f }
        if (waveT >= 0) { waveT += dt; if (waveT > 1.1f) waveT = -1f }
        if (nodT >= 0) { nodT += dt; if (nodT > 0.5f) nodT = -1f }
        if (speechT >= 0) { speechT += dt; if (speechT > speechDur) { speechT = -1f; speech = "" } }
        if (portrait || !onStage) return

        if (landT >= 0) { landT += dt; if (landT > 0.3f) landT = -1f }
        if (dragging) {
            swing += ((lastDragX - dragX) * 0.9f - swing) * (dt * 8f).coerceAtMost(1f)
            lastDragX = dragX; lookTo = 0f
            return
        }
        if (fallT >= 0) {
            fallT += dt / fallDur
            if (fallT >= 1f) { fallT = -1f; x = fx1; gy = fg1; floor = fallFloor; target = x; landT = 0f; swing = 0f; nextStroll = 3f }
            return
        }
        if (hopT >= 0) {
            hopT += dt / hopDur
            if (hopT >= 1f) { hopT = -1f; x = hx1; gy = hy1; floor = hopTo; target = x; hopDur = 0.6f; landT = 0f }
            return
        }
        val fl = floors()
        if (fl.isEmpty()) return
        if (floor >= fl.size) { hopTo(nearest(fl)); return }
        // his floor moved under him (e.g. the name changed): if he's no longer on it, hop to the nearest one that fits
        val here = fl[floor]
        if (x < here.left + body * 0.5f || x > here.right - body * 0.5f || abs(gy - here.bottom) > body * 0.6f) {
            endAct(); hopTo(nearest(fl)); return
        }
        gy = here.bottom
        if (target > hi() + 1 && x <= hi() + 1) target = hi()      // the floor got shorter (e.g. a longer name)
        if (target < lo() - 1 && x >= lo() - 1) target = lo()
        if (x > hi() + body && act.isEmpty() && abs(target - x) < 1f) target = hi()

        if (act.isEmpty() && abs(target - x) < 1f && jumpT < 0) {
            nextAct -= dt
            if (nextAct <= 0) {
                val h = java.time.LocalTime.now().hour
                val pool = mutableListOf("inspect", "stamp", "lookout", "radio")
                if (h >= 22 || h < 5) { pool += "nap"; pool += "nap" }
                if (!alert) startAct(pool.random()) else nextAct = 6f
            }
        }
        if (act.isNotEmpty()) runAct(dt)

        if (act.isEmpty() && abs(target - x) < 1f && !alert) {
            nextStroll -= dt
            if (nextStroll <= 0) {
                nextStroll = 6f + Random.nextFloat() * 8f
                if (fl.size > 1 && Random.nextFloat() < 0.35f) hopTo((floor + 1) % fl.size)
                else target = lo() + Random.nextFloat() * (hi() - lo()).coerceAtLeast(0f)
            }
        }
        val dx = target - x
        if (abs(dx) >= 1f) {
            face = if (dx < 0) -1f else 1f; if (act.isEmpty()) lookTo = face
            x += dx.coerceIn(-d(32f) * dt, d(32f) * dt)
        }
    }

    private fun nearest(fl: List<RectF>): Int = fl.indices.minBy { i ->
        val f = fl[i]; val dx = when { x < f.left -> f.left - x; x > f.right -> x - f.right; else -> 0f }
        dx + abs(f.bottom - gy) }

    private fun hopTo(n: Int) {
        val f = floors().getOrNull(n) ?: return
        hx0 = x; hy0 = gy; hopTo = n
        hx1 = (f.left + body * 1.5f + Random.nextFloat() * (f.width() - body * 3f).coerceAtLeast(0f))
        hy1 = f.bottom; hopT = 0f
        face = if (hx1 < x) -1f else 1f; lookTo = face
    }


    // ---------------------------------------------------------------- acts
    fun doAct(a: String) {
        if (!onStage || portrait || !moving) return
        endAct(); if (a == "hop") { if (hopT < 0) hopTo((floor + 1) % floors().size.coerceAtLeast(1)) } else startAct(a); kick()
    }

    private fun startAct(a: String) {
        act = a; actT = 0f; bitEvery = 0.2f; actReady = true; count = 0
        if (a == "stamp") { val room = d(30f); face = if (x - lo() < room && hi() - x >= room) 1f else if (hi() - x < room) -1f else face; propX = x + face * body * 1.9f }
    }
    private fun endAct() { act = ""; actReady = false; nextAct = 8f + Random.nextFloat() * 7f; lookDown = 0f }
    private fun runAct(dt: Float) {
        if (!actReady) { if (abs(target - x) < 1f) actReady = true else return }
        actT += dt
        bitEvery -= dt
        when (act) {
            "inspect" -> { lookTo = face * 0.6f; lookDown = 0.4f
                if (actT > 3.2f && count == 0) { count = 1; nodT = 0f; bits += Bit(x + face * body * 1.3f, "✓", Pal.green, 1.0f, d(14f)) }
                if (actT > 4.4f) endAct() }
            "stamp" -> { lookTo = face; lookDown = 1f; if (actT > 1.3f && count == 0) { count = 1; landT = 0f }; if (actT > 3.8f) endAct() }
            "lookout" -> { lookTo = sin(actT * 1.4f) * 1f; if (actT > 5f) endAct() }
            "radio" -> { lookTo = face * 0.4f; if (actT > 2.6f && count == 0) { count = 1; bits += Bit(x + face * body * 1.4f, "✓", Pal.green, 1.0f, d(14f)) }; if (actT > 3.8f) endAct() }
            "salute" -> { lookTo = 0f; if (actT > 0.9f && count == 0) { count = 1; bits += Bit(x, "ARMED", Pal.gold, 1.4f, d(16f)) }; if (actT > 2.4f) endAct() }
            "nap" -> { if (bitEvery <= 0) { bitEvery = 0.9f; bits += Bit(x + body * 0.7f, listOf("z", "Z", "z").random(), Pal.muted, 2.2f, d(30f)) }
                if (actT > 9f) endAct() }
            "cheer" -> {
                if (bitEvery <= 0 && actT < 0.8f) { bitEvery = 0.12f
                    bits += Bit(x + (Random.nextFloat() - 0.5f) * body * 3f, "✦", listOf(Pal.gold, Pal.teal, Pal.green).random(), 0.9f, d(22f)) }
                if (actT > 1.4f) endAct()
            }
        }
    }

    // ---------------------------------------------------------------- drawing
    override fun onDraw(c: Canvas) {
        if (moving && ticking) {
            if (!visible()) { ticking = false; recheck(); return }
            val now = SystemClock.uptimeMillis()
            val dt = if (last == 0L) 0f else ((now - last) / 1000f).coerceAtMost(0.05f)
            last = now; step(dt)
            postInvalidateOnAnimation()
        }
        if (!onStage) return
        if (!portrait && gy < 0) return
        c.save(); c.scale(k, k)
        if (!dragging && fallT < 0) hideOf?.invoke()?.let { h ->
            path.reset(); path.addCircle(h.centerX(), h.centerY(), h.width() / 2 + d(1.5f), Path.Direction.CW)
            c.clipOutPath(path)
        }
        val r = body
        val hopping = hopT >= 0
        val walking = !hopping && abs(target - x) >= 1f
        var cxBase = x; var ground = if (portrait) height / k - d(5f) else gy
        var lift = 0f
        val held = dragging
        if (held) { cxBase = dragX; ground = dragG }
        if (fallT >= 0) { val t = fallT * fallT; cxBase = fx0 + (fx1 - fx0) * fallT; ground = fg0 + (fg1 - fg0) * t }
        if (hopping) { val t = hopT; cxBase = hx0 + (hx1 - hx0) * t; ground = hy0 + (hy1 - hy0) * t; lift = sin(PI * t).toFloat() * d(16f) }
        val hop = if (jumpT >= 0) sin(PI * jumpT / 0.45f).toFloat() * d(12f) else 0f
        val bob = if (walking) abs(sin(clock * 9f)) * d(1.8f) else 0f
        val napping = act == "nap" && actReady
        val breathe = when { !moving || walking -> 0f; napping -> sin(clock * 1.3f) * 0.06f; else -> sin(clock * 2.4f) * 0.035f }
        val nod = if (nodT >= 0) sin(PIf * nodT / 0.5f) * d(2f) else 0f
        val cx = cxBase
        val cy = ground - d(4f) - r - hop - bob - lift
        val airborne = held || fallT >= 0

        if (bits.isNotEmpty()) {
            p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER
            for (b in bits) {
                val f = b.t / b.life
                val zz = b.glyph == "z" || b.glyph == "Z"
                val word = b.glyph.length > 2
                p.typeface = if (word) Fonts.monoMed else Fonts.serifMed
                p.textSize = d(when { zz -> 11f + 5f * f; word -> 10f; else -> 12f + 4f * f })
                p.color = alpha(b.color, (if (f < 0.15f) f / 0.15f else 1f - (f - 0.15f) / 0.85f).coerceIn(0f, 1f))
                if (word) p.letterSpacing = 0.15f
                val drift = if (zz) f * d(14f) else if (word) 0f else sin(b.t * 5f) * d(4f)
                c.drawText(b.glyph, b.x + drift, cy - r * (if (word) 1.6f else 0.7f) - f * b.rise + b.dy, p)
                p.letterSpacing = 0f
            }
        }
        if (act == "stamp" && actReady && !airborne) drawStampMark(c, ground)

        if (!airborne) {
            p.style = Paint.Style.FILL; p.color = alpha(0xFF000000.toInt(), if (Pal.dark) 0.45f else 0.12f)
            val sw = r * (0.95f - (hop + lift) / d(40f)).coerceAtLeast(0.4f)
            rr.set(cx - sw, ground - d(2.2f), cx + sw, ground + d(1.8f)); c.drawOval(rr, p)
        }
        val step = if (walking) sin(clock * 9f) * d(2.5f) else 0f
        p.color = if (Pal.dark) 0xFF2C4A42.toInt() else 0xFF1D3B34.toInt()          // boots
        for ((i, side) in listOf(-1f, 1f).withIndex()) {
            val fx = cx + side * r * 0.45f + (if (i == 0) step else -step)
            val up = when {
                airborne -> -d(1.5f) + (if (held) sin(clock * 8f + i * 2f) * d(1.6f) else 0f)
                hop > 0 || lift > 0 -> (hop + lift) * 0.7f
                walking && (i == 0) == (step > 0) -> abs(step) * 0.6f
                else -> 0f
            }
            val fy = ground - d(3.2f) - up
            rr.set(fx - d(4.2f), fy - d(2.7f), fx + d(4.2f), fy + d(2.7f)); c.drawOval(rr, p)
        }

        c.save()
        if (held) c.rotate((swing * 0.6f).coerceIn(-28f, 28f) + sin(clock * 5f) * 3f, cx, cy - r)
        if (napping) c.rotate(-7f * face, cx, ground)
        if (landT >= 0) { val q = sin(PI * landT / 0.3f).toFloat() * 0.16f; c.scale(1f + q, 1f - q, cx, ground) }
        c.scale(1f - breathe * 0.6f, 1f + breathe, cx, cy + r)
        c.translate(0f, nod)

        p.style = Paint.Style.FILL; p.color = cream()
        rr.set(cx - r * 1.08f, cy - r, cx + r * 1.08f, cy + r); c.drawOval(rr, p)
        if (!Pal.dark) { p.style = Paint.Style.STROKE; p.strokeWidth = d(1.2f); p.color = alpha(0xFF000000.toInt(), 0.2f); c.drawOval(rr, p) }

        val fx = cx + look * r * 0.22f + face * r * 0.06f
        val ey = cy - r * 0.02f + lookDown * r * 0.08f
        val eo = r * 0.36f; val er = r * 0.23f
        val ink = 0xFF1D2A26.toInt()
        val binos = !airborne && ((act == "lookout" && actReady) || (alert && act.isEmpty()))
        val happy = act == "cheer" || (act == "inspect" && count == 1) || (act == "radio" && count == 1)
        val shut = napping && !airborne
        p.strokeCap = Paint.Cap.ROUND
        if (!binos) for (side in listOf(-1f, 1f)) {
            val ex = fx + side * eo
            p.style = Paint.Style.STROKE; p.strokeWidth = d(1.8f); p.color = ink
            when {
                airborne -> { c.drawCircle(ex, ey, er * 1.15f, p); p.style = Paint.Style.FILL; c.drawCircle(ex, ey, er * 0.3f, p) }
                happy -> { rr.set(ex - er, ey - er * 0.6f, ex + er, ey + er * 1.2f); c.drawArc(rr, 200f, 140f, false, p) }
                shut -> c.drawLine(ex - er, ey + er * 0.2f, ex + er, ey + er * 0.2f, p)
                blinkT >= 0 -> c.drawLine(ex - er, ey, ex + er, ey, p)
                else -> { c.drawCircle(ex, ey, er, p); p.style = Paint.Style.FILL
                    c.drawCircle(ex + look * er * 0.4f, ey + er * (0.1f + 0.3f * lookDown), er * 0.45f, p) }
            }
        }
        p.style = Paint.Style.FILL; p.color = alpha(0xFFE58A6A.toInt(), 0.35f)
        for (side in listOf(-1f, 1f)) { rr.set(fx + side * r * 0.72f - d(3f), ey + r * 0.22f, fx + side * r * 0.72f + d(3f), ey + r * 0.42f); c.drawOval(rr, p) }
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.6f); p.strokeJoin = Paint.Join.ROUND; p.color = ink
        val my = cy + r * 0.42f
        val talking = speechT in 0f..(0.35f + speech.length * 0.045f).coerceAtMost(3f) && ((speechT * 8f).toInt() % 2 == 0)
        when {
            airborne -> c.drawCircle(fx, my + r * 0.08f, r * 0.12f, p)
            (talking || (act == "radio" && actReady && actT < 2.4f && (actT * 6).toInt() % 2 == 0)) && !shut -> {
                p.style = Paint.Style.FILL; rr.set(fx - r * 0.15f, my - r * 0.02f, fx + r * 0.15f, my + r * 0.24f); c.drawOval(rr, p) }
            shut -> c.drawCircle(fx, my + r * 0.06f, r * 0.07f, p)
            alert || act == "salute" -> c.drawLine(fx - r * 0.18f, my + r * 0.08f, fx + r * 0.18f, my + r * 0.08f, p)   // serious
            else -> { val mw = r * 0.24f; val mh = r * (if (hop > d(4f) || act == "cheer") 0.24f else 0.15f)
                path.reset(); path.moveTo(fx - mw, my); path.lineTo(fx - mw / 2, my + mh); path.lineTo(fx, my)
                path.lineTo(fx + mw / 2, my + mh); path.lineTo(fx + mw, my); c.drawPath(path, p) }
        }

        drawCap(c, cx, cy, fx, r, napping && !airborne)

        when {
            airborne -> { arm(c, cx, cy, r, -1f, 0.9f + sin(clock * 9f) * 0.3f); arm(c, cx, cy, r, 1f, 0.9f + sin(clock * 9f + 2f) * 0.3f) }
            waveT >= 0 -> arm(c, cx, cy, r, face, Math.toRadians(45.0 + 28.0 * sin(waveT * 14f)).toFloat())
            act == "cheer" -> { arm(c, cx, cy, r, -1f, 1.2f + 0.2f * sin(actT * 16f)); arm(c, cx, cy, r, 1f, 1.2f + 0.2f * sin(actT * 16f + 1f)) }
            act == "salute" -> hand(c, cx + face * r * 0.9f, cy + r * 0.2f, fx + face * r * 0.55f, cy - r * 0.62f)   // fingers to the brim
            binos -> drawBinoculars(c, fx, ey, cx, cy, r)
            act == "inspect" && actReady -> drawInspect(c, cx, cy, r)
            act == "stamp" && actReady -> drawStamp(c, cx, cy, ground, r)
            act == "radio" && actReady -> drawRadio(c, cx, cy, fx, my, r)
        }
        c.restore()
        c.restore()
        if (speechT >= 0 && speech.isNotEmpty() && !portrait) drawSpeech(c, cx, cy, r)
    }

    /** teal peaked officer's cap with a gold badge; a red light on top in lost mode; pulled over his eyes when napping */
    private fun drawCap(c: Canvas, cx: Float, cy: Float, fx: Float, r: Float, napping: Boolean) {
        val down = if (napping) r * 0.32f else 0f
        val chief = Perk.on        // Gold Crown: Chief Officer, navy cap, gold band and braid, shoulder boards
        val teal = if (chief) 0xFF1B2A44.toInt() else if (Pal.dark) 0xFF2F8C7C.toInt() else 0xFF2E7D6F.toInt(); val band = if (chief) 0xFFD4A537.toInt() else 0xFF1D2A26.toInt()
        if (chief && !napping) { p.style = Paint.Style.FILL
            for (side in listOf(-1f, 1f)) { p.color = 0xFF1B2A44.toInt(); rr.set(cx + side * r * 0.8f - r * 0.22f, cy + r * 0.48f, cx + side * r * 0.8f + r * 0.22f, cy + r * 0.66f); c.drawRoundRect(rr, d(1.5f), d(1.5f), p)
                p.color = 0xFFE6C15A.toInt(); rr.set(cx + side * r * 0.8f - r * 0.22f, cy + r * 0.58f, cx + side * r * 0.8f + r * 0.22f, cy + r * 0.64f); c.drawRect(rr, p) } }
        p.style = Paint.Style.FILL; p.color = teal
        rr.set(cx - r * 1.05f, cy - r * 1.28f + down, cx + r * 1.05f, cy - r * 0.62f + down); c.drawOval(rr, p)          // crown
        p.color = band; rr.set(cx - r * 0.9f, cy - r * 0.86f + down, cx + r * 0.9f, cy - r * 0.6f + down); c.drawRect(rr, p)   // band
        // the visor sticks out on the side he faces
        if (chief) p.color = 0xFF0F1626.toInt()                                                               // chief's visor: black patent
        path.reset(); val vx = cx + face * r * 0.2f
        path.moveTo(vx - r * 0.75f, cy - r * 0.6f + down); path.quadTo(vx + face * r * 0.5f, cy - r * 0.36f + down, vx + face * r * 1.15f, cy - r * 0.52f + down)
        path.lineTo(vx + face * r * 1.05f, cy - r * 0.62f + down); path.lineTo(vx - r * 0.75f, cy - r * 0.66f + down); path.close(); c.drawPath(path, p)
        if (chief) { p.style = Paint.Style.STROKE; p.strokeWidth = d(1.3f); p.color = 0xFFE6C15A.toInt()     // gold braid on the visor
            path.reset(); path.moveTo(vx - r * 0.6f, cy - r * 0.58f + down); path.quadTo(vx + face * r * 0.45f, cy - r * 0.4f + down, vx + face * r * 1.0f, cy - r * 0.53f + down); c.drawPath(path, p)
            p.strokeWidth = d(0.8f); p.color = 0xFFFFF0B0.toInt(); for (i in 0..4) { val bx = cx - r * 0.75f + i * r * 0.37f; c.drawLine(bx, cy - r * 0.84f + down, bx + r * 0.12f, cy - r * 0.62f + down, p) }
            p.style = Paint.Style.FILL }
        p.color = Pal.gold; val bx = fx; val by = cy - r * 0.98f + down                                        // badge
        path.reset(); for (i in 0 until 10) { val a = -PI / 2 + i * PI / 5; val rad = (if (i % 2 == 0) r * 0.2f else r * 0.09f) * (if (chief) 1.3f else 1f)
            val px = bx + (rad * cos(a)).toFloat(); val py = by + (rad * sin(a)).toFloat(); if (i == 0) path.moveTo(px, py) else path.lineTo(px, py) }
        path.close(); c.drawPath(path, p)
        if (alert) {                                                                                           // the red light
            val on = ((clock * 2.5f).toInt() % 2 == 0)
            val lx = cx; val ly = cy - r * 1.32f + down
            p.color = 0xFF5A1C17.toInt(); rr.set(lx - r * 0.2f, ly - r * 0.06f, lx + r * 0.2f, ly + r * 0.08f); c.drawRect(rr, p)
            p.color = if (on) Pal.red else alpha(Pal.red, 0.45f); rr.set(lx - r * 0.15f, ly - r * 0.34f, lx + r * 0.15f, ly); c.drawArc(rr, 180f, 180f, true, p)
            if (on) { p.shader = RadialGradient(lx, ly - r * 0.15f, r * 1.4f, alpha(Pal.red, 0.35f), 0x00000000, Shader.TileMode.CLAMP)
                c.drawCircle(lx, ly - r * 0.15f, r * 1.4f, p); p.shader = null }
        }
    }

    /** a tiny SIM card held up and studied through a magnifying glass */
    private fun drawInspect(c: Canvas, cx: Float, cy: Float, r: Float) {
        val sx = cx + face * r * 1.45f; val sy = cy - r * 0.05f + sin(actT * 2f) * d(0.6f)
        val w = r * 0.42f; val h = r * 0.56f
        hand(c, cx + face * r * 0.9f, cy + r * 0.35f, sx, sy + h * 0.6f)
        p.style = Paint.Style.FILL; p.color = if (Pal.dark) 0xFFE4EDE7.toInt() else 0xFFFFFFFF.toInt()
        path.reset(); path.moveTo(sx - w, sy - h); path.lineTo(sx + w - r * 0.14f, sy - h); path.lineTo(sx + w, sy - h + r * 0.14f)
        path.lineTo(sx + w, sy + h); path.lineTo(sx - w, sy + h); path.close(); c.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d(0.8f); p.color = alpha(0xFF000000.toInt(), 0.25f); c.drawPath(path, p)
        p.style = Paint.Style.FILL; p.color = Pal.gold; rr.set(sx - w * 0.5f, sy - h * 0.3f, sx + w * 0.5f, sy + h * 0.35f); c.drawRoundRect(rr, d(1f), d(1f), p)
        // the magnifier drifts over the card from the other hand
        val gx = sx - face * r * 0.15f + sin(actT * 1.7f) * r * 0.15f; val gy = sy - r * 0.05f + cos(actT * 1.3f) * r * 0.1f
        hand(c, cx - face * r * 0.6f, cy + r * 0.5f, gx - face * r * 0.35f, gy + r * 0.45f)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(2.2f); p.color = 0xFF6B4A2E.toInt()
        c.drawLine(gx - face * r * 0.3f, gy + r * 0.3f, gx - face * r * 0.6f, gy + r * 0.62f, p)
        p.style = Paint.Style.FILL; p.color = alpha(0xFFBFE3DA.toInt(), 0.35f); c.drawCircle(gx, gy, r * 0.42f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.6f); p.color = Pal.gold; c.drawCircle(gx, gy, r * 0.42f, p)
    }

    /** a rubber stamp: inked, raised, then THUNK on the page */
    private fun drawStamp(c: Canvas, cx: Float, cy: Float, ground: Float, r: Float) {
        val t = actT
        val up = when { t < 1.0f -> r * 1.4f * (t / 1.0f); t < 1.3f -> r * 1.4f * (1f - (t - 1.0f) / 0.3f); t < 1.9f -> 0f; else -> r * 0.9f * ((t - 1.9f) / 0.5f).coerceAtMost(1f) }
        val sx = propX; val base = ground - up
        hand(c, cx + face * r * 0.9f, cy + r * 0.3f, sx, base - r * 1.1f)
        p.style = Paint.Style.FILL; p.color = 0xFF6B4A2E.toInt()
        c.drawCircle(sx, base - r * 1.15f, r * 0.2f, p); rr.set(sx - r * 0.08f, base - r * 1.05f, sx + r * 0.08f, base - r * 0.55f); c.drawRect(rr, p)
        p.color = Pal.teal; rr.set(sx - r * 0.42f, base - r * 0.58f, sx + r * 0.42f, base - r * 0.22f); c.drawRoundRect(rr, d(1.5f), d(1.5f), p)
        p.color = 0xFF1D2A26.toInt(); rr.set(sx - r * 0.45f, base - r * 0.22f, sx + r * 0.45f, base); c.drawRect(rr, p)
    }
    /** the CHECKED mark the stamp leaves beside him */
    private fun drawStampMark(c: Canvas, ground: Float) {
        if (actT < 1.3f) return
        val a = (1f - ((actT - 2.6f) / 1.2f)).coerceIn(0f, 1f) * 0.9f
        val sx = propX; val sy = ground - d(9f)
        c.save(); c.rotate(-8f, sx, sy)
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.2f); p.color = alpha(Pal.gold, a)
        rr.set(sx - d(25f), sy - d(7f), sx + d(25f), sy + d(7f)); c.drawRoundRect(rr, d(2f), d(2f), p)
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.typeface = Fonts.monoMed; p.textSize = d(8.5f); p.letterSpacing = 0.15f
        c.drawText("CHECKED", sx, sy + d(3f), p); p.letterSpacing = 0f
        c.restore()
    }

    /** binoculars held up to his eyes */
    private fun drawBinoculars(c: Canvas, fx: Float, ey: Float, cx: Float, cy: Float, r: Float) {
        hand(c, cx - r * 0.85f, cy + r * 0.4f, fx - r * 0.45f, ey + r * 0.25f)
        hand(c, cx + r * 0.85f, cy + r * 0.4f, fx + r * 0.45f, ey + r * 0.25f)
        p.style = Paint.Style.FILL; p.color = 0xFF1D2A26.toInt()
        for (s in listOf(-1f, 1f)) { rr.set(fx + s * r * 0.36f - r * 0.27f, ey - r * 0.28f, fx + s * r * 0.36f + r * 0.27f, ey + r * 0.3f); c.drawRoundRect(rr, d(2.5f), d(2.5f), p) }
        rr.set(fx - r * 0.12f, ey - r * 0.08f, fx + r * 0.12f, ey + r * 0.06f); c.drawRect(rr, p)
        p.color = alpha(if (alert) Pal.red else 0xFF9AD0C4.toInt(), 0.8f)
        for (s in listOf(-1f, 1f)) c.drawCircle(fx + s * r * 0.36f + look * r * 0.06f, ey, r * 0.13f, p)
    }

    /** a walkie-talkie held to his mouth; little radio waves while he talks */
    private fun drawRadio(c: Canvas, cx: Float, cy: Float, fx: Float, my: Float, r: Float) {
        val rx = fx + face * r * 0.62f; val ry = my - r * 0.05f
        hand(c, cx + face * r * 0.9f, cy + r * 0.45f, rx, ry + r * 0.35f)
        p.style = Paint.Style.FILL; p.color = 0xFF1D2A26.toInt()
        rr.set(rx - r * 0.2f, ry - r * 0.4f, rx + r * 0.2f, ry + r * 0.42f); c.drawRoundRect(rr, d(2f), d(2f), p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.4f); c.drawLine(rx + r * 0.1f, ry - r * 0.4f, rx + r * 0.12f, ry - r * 0.85f, p)
        p.style = Paint.Style.FILL; p.color = Pal.green; c.drawCircle(rx, ry - r * 0.22f, r * 0.06f, p)
        if (actT < 2.4f) { p.style = Paint.Style.STROKE; p.strokeWidth = d(1.1f)
            for (i in 0..1) { val w = ((actT * 1.6f + i * 0.5f) % 1f); p.color = alpha(Pal.teal, 1f - w)
                rr.set(rx + face * r * 0.1f - r * (0.3f + w * 0.6f), ry - r * 0.95f - r * (0.3f + w * 0.6f), rx + face * r * 0.1f + r * (0.3f + w * 0.6f), ry - r * 0.95f + r * (0.3f + w * 0.6f))
                c.drawArc(rr, if (face > 0) -60f else 200f, 40f, false, p) } }
    }

    private fun drawSpeech(c: Canvas, cx: Float, cy: Float, r: Float) {
        tp.typeface = Fonts.serifIt; tp.textSize = d(15.5f); tp.color = Pal.ink
        val maxW = (width * 0.55f).toInt().coerceAtLeast(d(120f).toInt())
        val lay = speechLayout ?: android.text.StaticLayout.Builder.obtain(speech, 0, speech.length, tp, maxW)
            .setLineSpacing(0f, 1.0f).setIncludePad(false).build().also { speechLayout = it }
        var tw = 0f; for (i in 0 until lay.lineCount) tw = maxOf(tw, lay.getLineWidth(i))
        val padX = d(12f); val padY = d(7f); val tail = d(7f)
        val bw = tw + padX * 2; val bh = lay.height + padY * 2
        val headY = cy - r * 0.4f
        val cands0 = listOf(
            RectF(cx - r * 1.5f - tail - bw, headY - bh / 2, cx - r * 1.5f - tail, headY + bh / 2),
            RectF(cx - bw / 2, cy - r * 1.35f - tail - bh, cx + bw / 2, cy - r * 1.35f - tail),
            RectF(cx + r * 1.5f + tail, headY - bh / 2, cx + r * 1.5f + tail + bw, headY + bh / 2),
            RectF(cx - bw + r, cy + r + tail + d(4f), cx + r, cy + r + tail + d(4f) + bh),
            RectF(cx + r * 0.6f - bw, cy - r * 1.35f - tail - bh, cx + r * 0.6f, cy - r * 1.35f - tail))
        val avoid = avoidOf?.invoke().orEmpty() + listOfNotNull(hideOf?.invoke())
        // Sentinel's header is short: a long line may hang below the text under him (over the empty top of the seal)
        val under = avoid.filter { it.top > cy && it.left < cx + r && it.right > cx + r - bw }.maxOfOrNull { it.bottom } ?: (cy + r)
        val cands = cands0 + RectF(cx + r * 1.2f - bw, under + d(8f), cx + r * 1.2f, under + d(8f) + bh)
        fun cost(b: RectF): Float {
            var k = 0f
            if (b.left < 0) k += -b.left * 40; if (b.right > width) k += (b.right - width) * 40
            if (b.top < -d(2f)) k += (-d(2f) - b.top) * 60; if (b.bottom > height + d(150f)) k += (b.bottom - height - d(150f)) * 40
            for (a in avoid) { val o = RectF(); if (o.setIntersect(a, b)) k += o.width() * o.height() / d(1f) }
            return k
        }
        val (bi, best) = cands.withIndex().minBy { cost(it.value) }
        val b = RectF(best); if (b.left < d(2f)) b.offset(d(2f) - b.left, 0f); if (b.right > width - d(2f)) b.offset(width - d(2f) - b.right, 0f)
        val a = (minOf(speechT / 0.18f, (speechDur - speechT) / 0.3f)).coerceIn(0f, 1f)
        val pop = 0.85f + 0.15f * (speechT / 0.18f).coerceAtMost(1f)
        c.save(); c.scale(pop, pop, b.centerX(), b.centerY())
        path.reset()
        val tx: Float; val ty: Float
        when (bi) {
            0 -> { tx = b.right; ty = headY.coerceIn(b.top + d(8f), b.bottom - d(8f)); path.moveTo(tx - d(1f), ty - d(5f)); path.lineTo(tx + tail, ty + d(1f)); path.lineTo(tx - d(1f), ty + d(5f)) }
            1 -> { tx = cx.coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.bottom; path.moveTo(tx - d(5f), ty - d(1f)); path.lineTo(tx, ty + tail); path.lineTo(tx + d(5f), ty - d(1f)) }
            2 -> { tx = b.left; ty = headY.coerceIn(b.top + d(8f), b.bottom - d(8f)); path.moveTo(tx + d(1f), ty - d(5f)); path.lineTo(tx - tail, ty + d(1f)); path.lineTo(tx + d(1f), ty + d(5f)) }
            5 -> { tx = cx.coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.top                   // a long thin pointer up to his feet
                path.moveTo(tx - d(5f), ty + d(1f)); path.lineTo(cx, cy + r + d(5f)); path.lineTo(tx + d(5f), ty + d(1f)) }
            4 -> { tx = (cx - r * 0.2f).coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.bottom; path.moveTo(tx - d(5f), ty - d(1f)); path.lineTo(tx + d(2f), ty + tail); path.lineTo(tx + d(5f), ty - d(1f)) }
            else -> { tx = (cx - r * 0.3f).coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.top; path.moveTo(tx - d(5f), ty + d(1f)); path.lineTo(tx + d(2f), ty - tail); path.lineTo(tx + d(5f), ty + d(1f)) }
        }
        path.close()
        val bubble = Path().apply { addRoundRect(b, d(14f), d(14f), Path.Direction.CW) }
        bubble.op(path, Path.Op.UNION); path.set(bubble)
        p.style = Paint.Style.FILL; p.color = alpha(Pal.card, a)
        p.setShadowLayer(d(8f), 0f, d(2f), alpha(0xFF000000.toInt(), (if (Pal.dark) 0.35f else 0.14f) * a)); c.drawPath(path, p); p.clearShadowLayer()
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.1f); p.color = alpha(Pal.teal, 0.7f * a); c.drawPath(path, p)
        tp.alpha = (255 * a).toInt()      // each line by hand: Layout.draw() skips lines that fall outside OWO's own box
        for (i in 0 until lay.lineCount)
            c.drawText(speech, lay.getLineStart(i), lay.getLineEnd(i), b.left + padX + lay.getLineLeft(i), b.top + padY + lay.getLineBaseline(i), tp)
        c.restore()
    }

    private fun arm(c: Canvas, cx: Float, cy: Float, r: Float, side: Float, a: Float) {
        val len = r * 0.85f
        val sx = cx + side * r * 0.92f; val sy = cy + r * 0.38f
        val ex = sx + side * cos(a) * len; val ey = sy - sin(a) * len
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(3.4f); p.color = cream()
        c.drawLine(sx, sy, ex, ey, p)
        p.style = Paint.Style.FILL; c.drawCircle(ex, ey, d(2.8f), p)
        if (!Pal.dark) { p.style = Paint.Style.STROKE; p.strokeWidth = d(1f); p.color = alpha(0xFF000000.toInt(), 0.2f); c.drawCircle(ex, ey, d(2.8f), p) }
    }
    private fun hand(c: Canvas, sx: Float, sy: Float, ex: Float, ey: Float) {
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(3.2f); p.color = cream()
        c.drawLine(sx, sy, ex, ey, p); p.style = Paint.Style.FILL; c.drawCircle(ex, ey, d(2.6f), p)
    }

    /** a tiny notebook held in front, one hand scribbling with a pencil */

    private fun cream() = if (Pal.dark) 0xFFF4EEE4.toInt() else 0xFFFFFCF5.toInt()
}
