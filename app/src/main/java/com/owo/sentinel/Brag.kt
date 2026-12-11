package com.owo.sentinel

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File

/**
 * Brag cards: a square picture (1080x1080, survives every Status crop) when a milestone is reached.
 * Sentinel edition: an official document with a round stamp. Every card carries the download page and this phone's invite code.
 */
object Brag {
    private const val S = 1080
    private val MILESTONES = intArrayOf(7, 30, 100, 365)

    /** the newest milestone reached and not answered yet, or null */
    fun due(c: Context): Int? {
        val n = count(c); val m = MILESTONES.lastOrNull { n >= it } ?: return null
        return m.takeIf { it > c.getSharedPreferences("brag", Context.MODE_PRIVATE).getInt("milestone", 0) }
    }
    /** the person answered (shared, Not now, or back): never offer this one again. A sheet that closed by itself
     *  (first open after an install or update) is offered again next time. */
    fun answered(c: Context, m: Int) { c.getSharedPreferences("brag", Context.MODE_PRIVATE).edit().putInt("milestone", m).apply() }

    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, font: android.graphics.Typeface, width: Int,
                     align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER, maxLines: Int = 3, spacing: Float = 1.12f, letter: Float = 0f): Float {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = font; letterSpacing = letter }
        val l = StaticLayout.Builder.obtain(s, 0, s.length, p, width).setAlignment(align).setLineSpacing(0f, spacing)
            .setMaxLines(maxLines).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        c.save(); c.translate(x, y); l.draw(c); c.restore()
        return l.height.toFloat()
    }
    private fun pick(list: List<String>, n: Int) = list[((n % list.size) + list.size) % list.size]
    private fun footer(ctx: Context) = "starscientist7.github.io/owo" + (Love.myCode(ctx)?.let { "  ·  code $it" } ?: "")

    /** days since Sentinel was first seen armed (it keeps watching the SIM cards from then on) */
    fun count(c: Context): Int {
        val p = c.getSharedPreferences("brag", Context.MODE_PRIVATE)
        if (Guard.baseline(c) == null) return 0
        val since = p.getLong("armedSince", 0L).takeIf { it > 0 } ?: System.currentTimeMillis().also { p.edit().putLong("armedSince", it).apply() }
        return ((System.currentTimeMillis() - since) / 86_400_000L).toInt()
    }

    private val PAPER = Color.rgb(0xEE, 0xF0, 0xE6); private val INK = Color.rgb(0x1D, 0x2A, 0x26); private val MUTED = Color.rgb(0x6F, 0x7A, 0x73)
    private val TEAL = Color.rgb(0x2E, 0x7D, 0x6F); private val GOLD = Color.rgb(0xB0, 0x8D, 0x3C); private val LINE = Color.rgb(0xD6, 0xDB, 0xCC)
    private val QUIPS = listOf("Thieves: 0. Sentinel: undefeated.", "My SIM cards have a bodyguard.", "Peace of mind, officially stamped.")

    fun card(ctx: Context, n: Int): Bitmap {
        Fonts.load(ctx)
        val b = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(PAPER)
        // document border: fine lines
        val fine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = TEAL; strokeWidth = 3f }
        c.drawRect(44f, 44f, S - 44f, S - 44f, fine); c.drawRect(58f, 58f, S - 58f, S - 58f, Paint(fine).apply { strokeWidth = 1.2f })
        val m = 110f; val w = (S - 2 * m).toInt()
        text(c, "CERTIFICATE OF PROTECTION", m, 110f, 30f, TEAL, Fonts.monoMed, w, letter = 0.18f)
        c.drawLine(m + 140, 170f, S - m - 140, 170f, Paint().apply { color = LINE; strokeWidth = 2f })
        text(c, "$n days", m, 210f, 150f, INK, Fonts.serifMed, w, maxLines = 1, spacing = 1f)
        text(c, "on guard", m, 400f, 64f, INK, Fonts.serifIt, w)
        text(c, "SIM cards watched, alerts ready, phone protected", m, 500f, 34f, MUTED, Fonts.serif, w)
        // the stamp, slightly turned
        c.save(); c.rotate(-12f, S / 2f, 700f)
        val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = TEAL; strokeWidth = 7f; alpha = 210 }
        c.drawCircle(S / 2f, 700f, 112f, st); c.drawCircle(S / 2f, 700f, 92f, Paint(st).apply { strokeWidth = 3f })
        text(c, "ON\nGUARD", S / 2f - 110f, 640f, 46f, TEAL, Fonts.monoMed, 220, spacing = 1.0f, letter = 0.1f)
        c.restore()
        text(c, pick(QUIPS, n), m, 850f, 40f, GOLD, Fonts.serifIt, w, maxLines = 1)
        text(c, "Made with OWO Sentinel", m, S - 170f, 34f, INK, Fonts.serifMed, w)
        text(c, footer(ctx), m, S - 120f, 24f, MUTED, Fonts.mono, w, maxLines = 1)
        return b
    }

    /** share the card as a picture (any app: WhatsApp, Instagram, Facebook, X...) */
    fun share(a: Activity, b: Bitmap): Boolean = try {
        val dir = File(a.cacheDir, "card").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "OWO-Sentinel-guard.png"); f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = android.net.Uri.parse("content://${a.packageName}.apkshare/${f.name}")
        val code = Love.myCode(a)?.let { " (my invite code: $it)" } ?: ""
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "Protected by OWO Sentinel. Free, no ads: https://starscientist7.github.io/owo/#sentinel$code")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = android.content.ClipData.newRawUri(f.name, uri)
        TipJar.happy(a, strong = true)
        a.startActivity(Intent.createChooser(i, "Share it").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); true
    } catch (_: Exception) { false }

    /** keepsake brag card: Silver Pin (5 friends) or Gold Crown (20), the invite code is the way in for whoever sees it */
    fun keepsakeCard(ctx: Context, tier: Int): Bitmap {
        Fonts.load(ctx); val b = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(PAPER)
        val crown = tier >= 20; val m = 90f; val w = (S - 2 * m).toInt()
        text(c, "OWO SENTINEL · KEEPSAKE", m, 70f, 32f, MUTED, Fonts.serif, w, letter = 0.25f)
        ctx.getDrawable(if (crown) R.drawable.keepsake_crown else R.drawable.keepsake_pin)?.apply { setBounds(300, 130, 780, 610); draw(c) }
        text(c, if (crown) "Gold Crown" else "Silver Pin", m, 615f, 100f, TEAL, Fonts.serif, w, maxLines = 1, spacing = 1f)
        text(c, "${maxOf(Love.friends(ctx), tier)} friends joined OWO with my code", m, 745f, 42f, INK, Fonts.serif, w)
        text(c, if (crown) "OWO royalty. Bow politely." else "Only the well-connected wear this.", m, 810f, 48f, GOLD, Fonts.serif, w, maxLines = 2)
        text(c, Love.myCode(ctx)?.let { "Get OWO free · use my code $it" } ?: "Get OWO free", m, S - 175f, 40f, INK, Fonts.serif, w)
        text(c, "starscientist7.github.io/owo", m, S - 112f, 30f, MUTED, Fonts.serif, w)
        return b
    }
    fun shareKeepsake(a: Activity, tier: Int): Boolean = try {
        val dir = File(a.cacheDir, "card").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "OWO-Sentinel-keepsake.png"); f.outputStream().use { keepsakeCard(a, tier).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = android.net.Uri.parse("content://${a.packageName}.apkshare/${f.name}")
        val what = if (tier >= 20) "the Gold Crown 👑" else "the Silver Pin 🥈"
        val code = Love.myCode(a)?.let { " Use my code $it when OWO asks." } ?: ""
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "I earned $what in OWO Sentinel: ${maxOf(Love.friends(a), tier)} friends joined with my code. Free, no ads: https://starscientist7.github.io/owo/#sentinel$code")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = android.content.ClipData.newRawUri(f.name, uri)
        TipJar.happy(a, strong = true)
        a.startActivity(Intent.createChooser(i, "Show it off").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); true
    } catch (_: Exception) { false }
}
