package com.example.tabkiosk

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * Admin screen. It is not exported and is only started by MainActivity after the PIN was accepted.
 * It closes itself as soon as it leaves the screen, so it can never stay open behind the kiosk.
 */
class AdminActivity : Activity() {

    private val checks = LinkedHashMap<String, CheckBox>()
    private lateinit var hotspotSwitch: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        column.addView(TextView(this).apply {
            text = "Admin settings"
            textSize = 24f
        })

        val owner = KioskPolicy.isDeviceOwner(this)
        column.addView(TextView(this).apply {
            text = if (owner) "Device Owner: yes (full lock-down active)"
            else "Device Owner: NO. Hotspot block, lock-down and default launcher are not enforced. See README."
            setTextColor(if (owner) 0xFF2E7D32.toInt() else 0xFFC62828.toInt())
            setPadding(0, dp(8), 0, dp(16))
        })

        column.addView(Button(this).apply {
            text = "Change admin PIN"
            setOnClickListener { PinGate.showSetup(this@AdminActivity, "Change admin PIN") {} }
        })

        hotspotSwitch = Switch(this).apply {
            text = "Block hotspot / tethering"
            isChecked = Prefs.blockHotspot(this@AdminActivity)
            setPadding(0, dp(16), 0, dp(16))
        }
        column.addView(hotspotSwitch)

        column.addView(TextView(this).apply {
            text = "Allowed apps"
            textSize = 18f
            setPadding(0, dp(8), 0, dp(8))
        })

        val allowed = Prefs.allowedApps(this)
        Apps.launchable(this).forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(4))
            }
            row.addView(ImageView(this).apply { setImageDrawable(app.icon) }, LinearLayout.LayoutParams(dp(40), dp(40)))
            val box = CheckBox(this).apply {
                text = app.label
                isChecked = app.pkg in allowed
                setPadding(dp(12), 0, 0, 0)
            }
            checks[app.pkg] = box
            row.addView(box)
            column.addView(row)
        }

        column.addView(Button(this).apply {
            text = "Save"
            setOnClickListener { save() }
        }, topMargin(24))

        column.addView(Button(this).apply {
            text = "Cancel"
            setOnClickListener { finish() }
        })

        column.addView(Button(this).apply {
            text = "Open Android settings (e.g. Wi-Fi). Press Home to return to kiosk."
            setOnClickListener { openSystemSettings() }
        }, topMargin(24))

        column.addView(Button(this).apply {
            text = "Remove kiosk mode (release device owner)"
            setTextColor(Color.RED)
            setOnClickListener { confirmRemove() }
        })

        setContentView(ScrollView(this).apply { addView(column) })
    }

    private fun topMargin(dpValue: Int) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(dpValue) }

    private fun save() {
        val selected = checks.filter { it.value.isChecked }.keys
        Prefs.setAllowedApps(this, selected)
        Prefs.setBlockHotspot(this, hotspotSwitch.isChecked)
        KioskPolicy.apply(this)
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun openSystemSettings() {
        runCatching { stopLockTask() }
        startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun confirmRemove() {
        AlertDialog.Builder(this)
            .setTitle("Remove kiosk mode?")
            .setMessage(
                "This removes all restrictions and the device-owner status. " +
                    "The tablet goes back to a normal launcher choice."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Remove") { _, _ ->
                runCatching { stopLockTask() }
                KioskPolicy.release(this)
                Toast.makeText(this, "Kiosk mode removed", Toast.LENGTH_LONG).show()
                finish()
            }
            .show()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) finish()
    }
}
