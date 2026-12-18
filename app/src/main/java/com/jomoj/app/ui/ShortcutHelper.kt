package com.jomoj.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import com.jomoj.app.data.Clone

object ShortcutHelper {
    const val ACTION = "com.jomoj.app.action.OPEN_CLONE"
    const val EXTRA_ID = "clone_id"

    fun requestPin(context: Context, clone: Clone, appLabel: String): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val intent = Intent(context, ShortcutActivity::class.java)
            .setAction(ACTION)
            .putExtra(EXTRA_ID, clone.id)
        val info = ShortcutInfoCompat.Builder(context, "clone_${clone.id}")
            .setShortLabel("${clone.displayName} · $appLabel".take(24))
            .setLongLabel("$appLabel · ${clone.displayName}")
            .setIcon(IconCompat.createWithAdaptiveBitmap(badgedIcon(context, clone)))
            .setIntent(intent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    /** 108dp adaptive bitmap: app icon in the safe zone plus the clone's colour badge. */
    private fun badgedIcon(context: Context, clone: Clone): Bitmap {
        val size = 432
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(0xFF161A2E.toInt())
        val icon = runCatching { context.packageManager.getApplicationIcon(clone.packageName) }.getOrNull()
        val inner = (size * 0.56f).toInt()
        val off = ((size - inner) / 2f)
        icon?.toBitmap(inner, inner)?.let { canvas.drawBitmap(it, off, off, null) }
        val r = size * 0.11f
        val cx = off + inner - r * 0.35f
        val cy = off + inner - r * 0.35f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFF161A2E.toInt(); canvas.drawCircle(cx, cy, r + 10f, p)
        p.color = clone.badgeColor.toInt(); canvas.drawCircle(cx, cy, r, p)
        p.color = 0xFF0B0D17.toInt(); p.textSize = r * 1.15f; p.typeface = Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER
        canvas.drawText("${clone.number}", cx, cy - (p.descent() + p.ascent()) / 2, p)
        return out
    }
}
