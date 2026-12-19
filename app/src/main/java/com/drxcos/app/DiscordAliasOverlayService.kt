package com.drxcos.app

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView

/**
 * Displays a user-entered local alias while Discord is foregrounded.
 * This service intentionally does not retrieve window content or inspect messages.
 */
class DiscordAliasOverlayService : AccessibilityService() {
    private var windowManager: WindowManager? = null
    private var chip: TextView? = null
    private var attached = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createChip()
    }

    private fun createChip() {
        if (chip != null) return
        chip = TextView(this).apply {
            text = "DRXCO"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(18, 10, 18, 10)
            setBackgroundColor(0xDD241632.toInt())
            elevation = 8f
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val packageName = event?.packageName?.toString() ?: return
        if (packageName == "com.discord") {
            showAlias()
        } else {
            hideAlias()
        }
    }

    private fun showAlias() {
        if (!Settings.canDrawOverlays(this)) return
        val label = getSharedPreferences("drxco_local_profile", MODE_PRIVATE)
            .getString("display_name", "").orEmpty()
            .ifBlank {
                getSharedPreferences("drxco_local_profile", MODE_PRIVATE)
                    .getString("base_username", "").orEmpty()
            }
            .ifBlank { "Your local alias" }

        val view = chip ?: return
        view.text = "DRXCO  •  $label"
        if (attached) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 14
            y = 110
        }

        try {
            windowManager?.addView(view, params)
            attached = true
        } catch (_: Exception) {
            attached = false
        }
    }

    private fun hideAlias() {
        if (!attached) return
        try {
            chip?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        } finally {
            attached = false
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        hideAlias()
        chip = null
        windowManager = null
        super.onDestroy()
    }
}
