package com.zentv.launcher.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.zentv.launcher.MainActivity

/**
 * Sur Google TV / certains Android TV, le système refuse de changer de launcher par défaut.
 * Ce service (activé par l'utilisateur dans Accessibilité) détecte l'ouverture du launcher
 * d'origine (bouton HOME) et affiche immédiatement ZenTV à la place — même principe que Projectivy.
 * Aucune donnée n'est lue : seul le nom du paquet au premier plan est examiné.
 */
class HomeOverrideService : AccessibilityService() {

    private var lastLaunch = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in STOCK_LAUNCHERS) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastLaunch < 600) return
        lastLaunch = now
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
        )
    }

    override fun onInterrupt() = Unit

    companion object {
        val STOCK_LAUNCHERS = setOf(
            "com.google.android.apps.tv.launcherx",   // Google TV
            "com.google.android.tvlauncher",          // Android TV (Leanback récent)
            "com.google.android.leanbacklauncher",    // Android TV (ancien)
            "com.amazon.tv.launcher",                 // Fire TV
            "com.mitv.tvhome",                        // Xiaomi PatchWall
            "com.android.tv.launcher",
        )
    }
}
