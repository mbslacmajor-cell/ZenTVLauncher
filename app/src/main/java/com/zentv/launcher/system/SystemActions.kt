package com.zentv.launcher.system

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.zentv.launcher.service.HomeOverrideService

/** Raccourcis système : paramètres TV, launcher par défaut, accessibilité, infos d'app. */
object SystemActions {

    private fun Context.tryStart(vararg intents: Intent): Boolean {
        for (i in intents) {
            try {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (e: Exception) { }
        }
        return false
    }

    fun openTvSettings(context: Context) = context.tryStart(
        Intent(Settings.ACTION_SETTINGS),
        Intent().setComponent(ComponentName("com.android.tv.settings", "com.android.tv.settings.MainSettings")),
    )

    fun openNetworkSettings(context: Context) = context.tryStart(
        Intent(Settings.ACTION_WIFI_SETTINGS),
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun openAppDetails(context: Context, pkg: String) = context.tryStart(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")),
    )

    fun uninstall(context: Context, pkg: String) = context.tryStart(
        Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")),
    )

    fun isDefaultLauncher(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return res?.activityInfo?.packageName == context.packageName
    }

    /** Intent RoleManager (Android 10+) si disponible sur ce téléviseur. */
    fun homeRoleIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val rm = context.getSystemService(RoleManager::class.java) ?: return null
        return if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
        } else null
    }

    /** Écrans système permettant de choisir l'application d'accueil (selon le fabricant). */
    fun openHomeSettings(context: Context): Boolean = context.tryStart(
        Intent(Settings.ACTION_HOME_SETTINGS),
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), // sélecteur si aucun défaut
    )

    fun isHomeOverrideEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val me = ComponentName(context, HomeOverrideService::class.java)
        return enabled.split(':').any {
            ComponentName.unflattenFromString(it)?.let { cn -> cn == me } == true
        }
    }

    fun openAccessibilitySettings(context: Context) = context.tryStart(
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    /** Google TV / Android TV dont le launcher Google ignore le choix « par défaut ». */
    fun hasLockedStockLauncher(context: Context): Boolean = listOf(
        "com.google.android.apps.tv.launcherx",
        "com.google.android.tvlauncher",
    ).any { pkg ->
        runCatching { context.packageManager.getApplicationInfo(pkg, 0).enabled }.getOrDefault(false)
    }

    /** Le bouton HOME mène-t-il bien à Larine TV ? */
    fun homeButtonOk(context: Context): Boolean =
        isHomeOverrideEnabled(context) || (isDefaultLauncher(context) && !hasLockedStockLauncher(context))

    /** Débloque l'option d'accessibilité grisée (« paramètre restreint ») sur Android 13+. */
    fun adbAllowRestricted(context: Context) =
        "adb shell appops set ${context.packageName} ACCESS_RESTRICTED_SETTINGS allow"

    /** Active directement le service d'accessibilité depuis un PC. */
    fun adbEnableService(context: Context) =
        "adb shell settings put secure enabled_accessibility_services " +
            "${context.packageName}/com.zentv.launcher.service.HomeOverrideService"

    /** Désactive le launcher Google (réversible avec « pm enable »). */
    const val ADB_DISABLE_STOCK = "adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx"
}
