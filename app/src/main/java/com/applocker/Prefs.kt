package com.applocker

import android.content.Context
import java.security.MessageDigest

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("locker", Context.MODE_PRIVATE)

    private fun hash(s: String) = MessageDigest.getInstance("SHA-256")
        .digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    fun setPin(c: Context, pin: String) = sp(c).edit().putString("pin", hash(pin)).apply()
    fun checkPin(c: Context, pin: String) = sp(c).getString("pin", null) == hash(pin)

    fun locked(c: Context): Set<String> = sp(c).getStringSet("locked", emptySet())!!.toSet()
    fun setLocked(c: Context, pkg: String, on: Boolean) {
        val s = locked(c).toMutableSet()
        if (on) s.add(pkg) else s.remove(pkg)
        sp(c).edit().putStringSet("locked", s).apply()
    }
}
