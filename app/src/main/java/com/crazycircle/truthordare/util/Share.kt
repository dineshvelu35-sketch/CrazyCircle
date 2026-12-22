package com.crazycircle.truthordare.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.crazycircle.truthordare.R
import java.io.File
import java.io.FileOutputStream

object Links {
    const val PACKAGE = "com.crazycircle.truthordare"
    const val STORE_URL = "https://play.google.com/store/apps/details?id=$PACKAGE"
    const val REFER_URL = "$STORE_URL&referrer=utm_source%3Dfriend_invite"
    const val SHARE_URL = "$STORE_URL&referrer=utm_source%3Dcard_share"
    /** Developer name on Google Play. Change here if the listing uses a different name. */
    const val PUBLISHER = "Super Apps for India"
    /** Google Play developer id for "Super Apps for India". Opens the developer page with all our apps. */
    const val DEV_ID = "7910634266446515773"
    const val EXPLORE_MARKET = "market://dev?id=$DEV_ID"
    const val EXPLORE_WEB = "https://play.google.com/store/apps/dev?id=$DEV_ID"
}

object Share {
    private val WHATSAPP = listOf("com.whatsapp", "com.whatsapp.w4b")

    fun text(act: Activity, text: String, whatsapp: Boolean) {
        val base = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        launch(act, base, whatsapp)
    }

    /** Draws the challenge as a picture card and shares it with a caption. */
    fun image(act: Activity, label: String, body: String, caption: String, dark: Boolean, whatsapp: Boolean) {
        try {
            val file = renderCard(act, label, body, dark)
            val uri = FileProvider.getUriForFile(act, "${act.packageName}.files", file)
            val base = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            launch(act, base, whatsapp)
        } catch (e: Exception) {
            text(act, caption, whatsapp)
        }
    }

    private fun launch(act: Activity, base: Intent, whatsapp: Boolean) {
        if (whatsapp) {
            for (pkg in WHATSAPP) {
                try {
                    act.startActivity(Intent(base).setPackage(pkg))
                    return
                } catch (_: ActivityNotFoundException) {
                } catch (_: SecurityException) {
                }
            }
        }
        try {
            act.startActivity(Intent.createChooser(base, null))
        } catch (_: Exception) {
            Toast.makeText(act, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }

    fun openStore(act: Activity, marketUri: String, webUrl: String) {
        try {
            act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(marketUri)))
        } catch (_: Exception) {
            try {
                act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)))
            } catch (_: Exception) {
                Toast.makeText(act, R.string.no_store, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun renderCard(ctx: Context, label: String, body: String, dark: Boolean): File {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = if (dark) Color.parseColor("#1D1A21") else Color.parseColor("#F6F7FC")
        val card = if (dark) Color.parseColor("#F4C9B0") else Color.parseColor("#FFFFFF")
        val ink = Color.parseColor("#221E2A")
        val muted = if (dark) Color.parseColor("#D8CFD8") else Color.parseColor("#5B6080")
        c.drawColor(bg)

        val display: Typeface = ResourcesCompat.getFont(ctx, R.font.archivo_black) ?: Typeface.DEFAULT_BOLD
        val bodyFace: Typeface = ResourcesCompat.getFont(ctx, R.font.fira_sans_semibold) ?: Typeface.DEFAULT_BOLD

        // logo + wordmark
        ContextCompat.getDrawable(ctx, R.drawable.ic_logo)?.let { d ->
            d.setBounds(80, 70, 80 + 150, 70 + 150)
            d.draw(c)
        }
        val word = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.WHITE else Color.parseColor("#3D46A8")
            textSize = 64f
            typeface = display
        }
        c.drawText("CrazyCircle", 250f, 170f, word)

        // the card
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = card }
        val rect = RectF(80f, 280f, (w - 80).toFloat(), (h - 230).toFloat())
        c.drawRoundRect(rect, 56f, 56f, p)
        val lab = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4A55C8"); textSize = 40f; typeface = bodyFace; letterSpacing = 0.08f
        }
        c.drawText(label, rect.left + 70f, rect.top + 110f, lab)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 64f; typeface = bodyFace }
        val width = (rect.width() - 140f).toInt()
        val layout = staticLayout(body, tp, width)
        var size = 64f
        var lay = layout
        while (lay.height > rect.height() - 260f && size > 36f) {
            size -= 4f
            tp.textSize = size
            lay = staticLayout(body, tp, width)
        }
        c.save()
        c.translate(rect.left + 70f, rect.top + 170f + (rect.height() - 260f - lay.height) / 2f)
        lay.draw(c)
        c.restore()

        val foot = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 38f; typeface = bodyFace }
        val fl = staticLayout(ctx.getString(R.string.share_footer), foot, w - 160)
        c.save()
        c.translate(80f, (h - 190).toFloat())
        fl.draw(c)
        c.restore()

        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "crazycircle-card.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return file
    }

    private fun staticLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
        if (Build.VERSION.SDK_INT >= 23) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(8f, 1f)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1f, 8f, false)
        }
}
