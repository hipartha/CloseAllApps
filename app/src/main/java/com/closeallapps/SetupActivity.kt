package com.closeallapps

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** One-time setup: explains the accessibility switch and opens the right settings pages. */
class SetupActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = dp(24)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        column.addView(TextView(this).apply {
            text = "Close All"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
        })

        status = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setPadding(0, dp(16), 0, dp(16))
        }
        column.addView(status)

        column.addView(TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            text = "Android doesn't let ordinary apps close other apps. So Close All does what you " +
                "would do yourself: it opens Recents and taps Clear all. For that it needs the " +
                "accessibility switch, which lets it read what's on screen and tap for you. It only " +
                "does this when you tap its icon or tile. It has no internet access and saves nothing.\n\n" +
                "1. Tap the first button below.\n" +
                "2. Find Close All (it may be under Installed apps or Downloaded apps) and switch it on.\n\n" +
                "If the switch is greyed out, tap the second button, then the three-dot menu at the top " +
                "right, then Allow restricted settings. Then try step 1 again."
        })

        column.addView(Button(this).apply {
            text = "1. Open Accessibility settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }, buttonParams())

        column.addView(Button(this).apply {
            text = "2. Open this app's info page"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", packageName, null))
                )
            }
        }, buttonParams())

        column.addView(TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(0, dp(20), 0, 0)
            text = "Tip: you can also add a Close all apps tile to Quick Settings. Pull down the " +
                "shade twice, tap the pencil (edit) icon, and drag the tile in."
        })

        setContentView(ScrollView(this).apply { addView(column) })
    }

    override fun onResume() {
        super.onResume()
        status.text = if (ClearAllService.instance != null) {
            "All set. Tap the Close All icon any time to clear your recent apps."
        } else {
            "Not switched on yet."
        }
        status.gravity = Gravity.START
    }

    private fun buttonParams() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(12) }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}
