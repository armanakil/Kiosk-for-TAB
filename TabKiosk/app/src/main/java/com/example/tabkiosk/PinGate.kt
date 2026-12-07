package com.example.tabkiosk

import android.app.Activity
import android.app.AlertDialog
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast

/** PIN dialogs: first-time setup, entry, and change. */
object PinGate {

    private const val MIN_LEN = 4
    private const val MAX_LEN = 12

    /** Runs [onSuccess] only after the correct PIN (or, on first run, after a PIN is created). */
    fun require(activity: Activity, onSuccess: () -> Unit) {
        if (!Prefs.hasPin(activity)) {
            showSetup(activity, "Create admin PIN", onSuccess)
            return
        }
        val wait = Prefs.lockRemainingMs(activity)
        if (wait > 0) {
            Toast.makeText(
                activity,
                "Too many wrong attempts. Try again in ${(wait / 1000) + 1} s",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val field = pinField(activity, "Admin PIN")
        val dialog = AlertDialog.Builder(activity)
            .setTitle("Enter admin PIN")
            .setView(wrap(activity, field))
            .setNegativeButton("Cancel", null)
            .setPositiveButton("OK", null)
            .create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val pin = field.text.toString()
            if (Prefs.checkPin(activity, pin)) {
                dialog.dismiss()
                onSuccess()
            } else {
                field.text.clear()
                val wait2 = Prefs.lockRemainingMs(activity)
                if (wait2 > 0) {
                    dialog.dismiss()
                    Toast.makeText(activity, "Locked for 60 seconds", Toast.LENGTH_LONG).show()
                } else {
                    field.error = "Wrong PIN"
                }
            }
        }
    }

    /** Create or change the PIN (asks twice). */
    fun showSetup(activity: Activity, title: String, onDone: () -> Unit) {
        val first = pinField(activity, "New PIN ($MIN_LEN-$MAX_LEN digits)")
        val second = pinField(activity, "Repeat PIN")
        val dialog = AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(wrap(activity, first, second))
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val a = first.text.toString()
            val b = second.text.toString()
            when {
                a.length < MIN_LEN -> first.error = "At least $MIN_LEN digits"
                a != b -> second.error = "PINs do not match"
                else -> {
                    Prefs.setPin(activity, a)
                    dialog.dismiss()
                    Toast.makeText(activity, "PIN saved", Toast.LENGTH_SHORT).show()
                    onDone()
                }
            }
        }
    }

    private fun pinField(activity: Activity, hintText: String) = EditText(activity).apply {
        hint = hintText
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        filters = arrayOf(InputFilter.LengthFilter(MAX_LEN))
        gravity = Gravity.CENTER
    }

    private fun wrap(activity: Activity, vararg views: EditText) = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        val pad = activity.dp(24)
        setPadding(pad, activity.dp(8), pad, 0)
        views.forEach { addView(it) }
    }
}
