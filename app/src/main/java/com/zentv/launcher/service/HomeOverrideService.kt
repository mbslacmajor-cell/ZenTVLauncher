package com.zentv.launcher.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.zentv.launcher.MainActivity

/**
 * Google TV (et certains Android TV récents) ignorent le « launcher par défaut » :
 * le bouton HOME ouvre toujours le launcher Google. Ce service d'accessibilité
 * (même principe que Projectivy / Button Mapper) :
 *  1) intercepte la touche HOME de la télécommande et ouvre Larine TV directement ;
 *  2) en secours, si le launcher d'origine apparaît quand même, le remplace aussitôt.
 * Aucune donnée n'est lue : seuls le code de la touche HOME et le nom du paquet au premier plan sont examinés.
 */
class HomeOverrideService : AccessibilityService() {

    private var lastLaunch = 0L

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) showLauncher()
        return true // HOME consommé : le launcher Google ne s'ouvre pas
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in STOCK_LAUNCHERS) showLauncher()
    }

    private fun showLauncher() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLaunch < 600) return
        lastLaunch = now
        runCatching {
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
