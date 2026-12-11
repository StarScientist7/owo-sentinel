package com.owo.sentinel

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Sentinel's widgets: passport pages (sharp corners, serif + mono), teal stamps, gold and red marks. */
private fun Canvas.page(w: Float, h: Float) = card(w, h, Pal.card, 6f, Pal.line)
/** a scanner's glow (teal, badge gold, teal) rising into the space below [end] */
private fun Canvas.scan(w: Float, h: Float, end: Float) = glow(w, h, h - 2f, end + 8f, (if (Perk.on) intArrayOf(0xFFB8860B.toInt(), 0xFFFFE08A.toInt(), 0xFFB8860B.toInt()) else intArrayOf(Pal.teal, Pal.gold, Pal.teal)), 6f, 0x58)

private enum class Mode { ARMED, STANDBY, ALERT }
private fun mode(c: Context): Mode {
    val p = Store.p(c)
    return when { p.getLong("lostUntil", 0) > System.currentTimeMillis() -> Mode.ALERT; Guard.baseline(c) != null -> Mode.ARMED; else -> Mode.STANDBY }
}
private fun Canvas.shield(cx: Float, cy: Float, s: Float, color: Int, tick: Boolean) {
    val p = Path().apply {
        moveTo(cx, cy - s); lineTo(cx + s * 0.8f, cy - s * 0.65f); lineTo(cx + s * 0.8f, cy + s * 0.05f)
        cubicTo(cx + s * 0.8f, cy + s * 0.6f, cx + s * 0.3f, cy + s * 0.85f, cx, cy + s)
        cubicTo(cx - s * 0.3f, cy + s * 0.85f, cx - s * 0.8f, cy + s * 0.6f, cx - s * 0.8f, cy + s * 0.05f)
        lineTo(cx - s * 0.8f, cy - s * 0.65f); close()
    }
    drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; this.color = color; strokeJoin = Paint.Join.ROUND })
    if (tick) { line(cx - s * 0.35f, cy, cx - s * 0.08f, cy + s * 0.3f, color, 2f); line(cx - s * 0.08f, cy + s * 0.3f, cx + s * 0.4f, cy - s * 0.3f, color, 2f) }
    else { line(cx, cy - s * 0.4f, cx, cy + s * 0.15f, color, 2f); dot(cx, cy + s * 0.42f, 1.6f, color) }
}

/** guard status: a shield stamp and when it last checked */
class GuardWidget : OwoWidget() {
    override fun paint(c: Context, cv: Canvas, w: Float, h: Float) {
        cv.page(w, h)
        val m = mode(c); val col = when (m) { Mode.ARMED -> Pal.teal; Mode.ALERT -> Pal.red; Mode.STANDBY -> Pal.muted }
        val s = minOf(h * 0.3f, 22f); val cx = 16f + s; val cy = h / 2
        cv.shield(cx, cy, s, col, m == Mode.ARMED)
        val word = when (m) { Mode.ARMED -> "GUARDED"; Mode.ALERT -> "LOST MODE"; Mode.STANDBY -> "NOT ARMED" }
        val x = cx + s + 12f
        cv.text(word, x, cy - 2f, 14f, col, Fonts.monoMed, max = w - x - 12f, spacing = 0.1f)
        val last = Store.p(c).getLong("lastCheck", 0)
        val sub = when (m) { Mode.STANDBY -> "tap to arm"; else -> if (last == 0L) "not checked yet" else ago(last) }
        cv.text(sub, x, cy + 16f, 12.5f, Pal.muted, Fonts.serifIt, max = w - x - 12f)
    }
}

/** the SIM cards on file */
class SimWidget : OwoWidget() {
    override fun paint(c: Context, cv: Canvas, w: Float, h: Float) {
        cv.page(w, h)
        val base = Guard.baseline(c)
        cv.text("SIM WATCH", 16f, 28f, 11f, Pal.teal, Fonts.monoMed, spacing = 0.14f)
        cv.line(16f, 36f, w - 16f, 36f, Pal.line)
        if (base == null || base.isEmpty()) cv.scan(w, h, 64f)
        if (base == null) { cv.text("Not armed yet. Tap to learn your SIMs.", 16f, 58f, 13f, Pal.muted, Fonts.serifIt, max = w - 32f); return }
        if (base.isEmpty()) { cv.text("No SIM on file", 16f, 58f, 13f, Pal.muted, Fonts.serifIt, max = w - 32f); return }
        val rows = ((h - 52f) / 26f).toInt().coerceAtLeast(1)
        cv.scan(w, h, 60f + 26f * (minOf(rows, base.size) - 1) + 6f)
        var y = 60f
        for (s in base.take(rows)) {
            val f = s.split("|")
            cv.text("SIM ${f.getOrNull(0) ?: "?"}", 16f, y, 11f, Pal.muted, Fonts.mono)
            cv.text(f.getOrNull(1)?.ifBlank { "unknown" } ?: "unknown", 64f, y, 15f, Pal.ink, Fonts.serifMed, max = w - 100f)
            cv.line(w - 26f, y - 5f, w - 22f, y - 1f, Pal.teal, 1.8f); cv.line(w - 22f, y - 1f, w - 15f, y - 10f, Pal.teal, 1.8f)
            y += 26f
        }
    }
}

/** "if found": the trusted number, for an honest finder looking at the home screen */
class FoundWidget : OwoWidget() {
    override fun paint(c: Context, cv: Canvas, w: Float, h: Float) {
        cv.page(w, h)
        val who = Store.p(c).getString("trusted", "")?.trim().orEmpty()
        cv.text("IF FOUND", 16f, 26f, 10.5f, Pal.gold, Fonts.monoMed, spacing = 0.16f)
        if (who.isEmpty()) { cv.text("Add a trusted number in Sentinel", 16f, h / 2 + 14f, 13f, Pal.muted, Fonts.serifIt, max = w - 32f); return }
        cv.text("Please call", 16f, h / 2 + 8f, 13f, Pal.muted, Fonts.serifIt, max = w - 32f)
        cv.text(who, 16f, h / 2 + 30f, minOf(20f, h * 0.22f), Pal.ink, Fonts.serifMed, max = w - 32f)
    }
}
