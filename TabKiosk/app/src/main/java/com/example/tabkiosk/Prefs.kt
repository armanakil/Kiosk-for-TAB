package com.example.tabkiosk

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Stores the admin's choices. The PIN is never stored in clear text (salted PBKDF2). */
object Prefs {
    private const val FILE = "kiosk_prefs"
    private const val MAX_FAILS = 5
    private const val LOCKOUT_MS = 60_000L

    private fun sp(c: Context) =
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ---- allowed apps ----
    fun allowedApps(c: Context): Set<String> =
        sp(c).getStringSet("allowed", emptySet()) ?: emptySet()

    fun setAllowedApps(c: Context, apps: Set<String>) {
        sp(c).edit().putStringSet("allowed", HashSet(apps)).apply()
    }

    // ---- hotspot / tethering ----
    fun blockHotspot(c: Context): Boolean = sp(c).getBoolean("block_hotspot", true)

    fun setBlockHotspot(c: Context, value: Boolean) {
        sp(c).edit().putBoolean("block_hotspot", value).apply()
    }

    // ---- PIN ----
    fun hasPin(c: Context): Boolean = sp(c).contains("pin_hash")

    fun setPin(c: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        sp(c).edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", Base64.encodeToString(hash(pin, salt), Base64.NO_WRAP))
            .putInt("fails", 0)
            .putLong("locked_until", 0L)
            .apply()
    }

    fun checkPin(c: Context, pin: String): Boolean {
        val p = sp(c)
        val salt = Base64.decode(p.getString("pin_salt", null) ?: return false, Base64.NO_WRAP)
        val stored = Base64.decode(p.getString("pin_hash", null) ?: return false, Base64.NO_WRAP)
        val ok = MessageDigest.isEqual(stored, hash(pin, salt))
        if (ok) {
            p.edit().putInt("fails", 0).apply()
        } else {
            val fails = p.getInt("fails", 0) + 1
            val e = p.edit()
            if (fails >= MAX_FAILS) {
                e.putInt("fails", 0).putLong("locked_until", System.currentTimeMillis() + LOCKOUT_MS)
            } else {
                e.putInt("fails", fails)
            }
            e.apply()
        }
        return ok
    }

    /** Milliseconds left until PIN entry is allowed again (0 = not locked). */
    fun lockRemainingMs(c: Context): Long =
        (sp(c).getLong("locked_until", 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    private fun hash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 50_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
