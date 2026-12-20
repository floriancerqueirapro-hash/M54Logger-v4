package com.m54logger

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.AlphaAnimation
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Ecran de demarrage : logo M54 + signature, puis fondu vers le tableau de bord. */
class SplashActivity : Activity() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this).apply { setBackgroundColor(0xFF0A0C0F.toInt()) }

        // fond : logo en grand, assombri par l'alpha de la vue
        val bg = ImageView(this).apply {
            setImageResource(R.drawable.splash_bg)
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 1f
        }
        root.addView(bg, FrameLayout.LayoutParams(-1, -1))

        // contenu centre
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        val logo = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
            layoutParams = LinearLayout.LayoutParams(dp(160), dp(160))
        }
        logo.alpha = 0f
        col.addView(logo)

        val nom = TextView(this).apply {
            text = "M54 LOGGER"
            setTextColor(0xFFFF6D00.toInt())
            textSize = 34f
            letterSpacing = 0.18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, 0)
        }
        nom.alpha = 0f
        col.addView(nom)

        val sous = TextView(this).apply {
            text = "Diagnostic · Logs · Adaptations E85"
            setTextColor(0xFF8A939E.toInt())
            textSize = 14f
            letterSpacing = 0.06f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }
        sous.alpha = 0f
        col.addView(sous)

        root.addView(col, FrameLayout.LayoutParams(-1, -1))

        // signature en bas
        val sig = TextView(this).apply {
            text = "by.FastRepCar"
            setTextColor(0xFF5C6672.toInt())
            textSize = 13f
            letterSpacing = 0.1f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }
        root.addView(sig, FrameLayout.LayoutParams(-1, -2).apply {
            gravity = Gravity.BOTTOM; bottomMargin = dp(26)
        })

        setContentView(root)

        // apparitions en cascade
        fade(logo, 0)
        fade(nom, 260)
        fade(sous, 500)
        fade(sig, 760)

        Handler(Looper.getMainLooper()).postDelayed({
            val out = AlphaAnimation(1f, 0f).apply { duration = 400; fillAfter = true }
            root.startAnimation(out)
            Handler(Looper.getMainLooper()).postDelayed({
                startActivity(Intent(this, MainActivity::class.java))
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                finish()
            }, 380)
        }, 2600)
    }

    private fun fade(v: View, delay: Long) {
        val a = AlphaAnimation(0f, 1f).apply { duration = 500; startOffset = delay; fillAfter = true }
        v.startAnimation(a)
        v.alpha = 1f
    }
}
