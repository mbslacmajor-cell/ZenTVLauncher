package com.zentv.launcher.net

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

/**
 * Applique un DNS privé (DNS-over-TLS) à tout le système — Android 9+.
 * Nécessite WRITE_SECURE_SETTINGS, accordée une seule fois via ADB :
 *   adb shell pm grant <package> android.permission.WRITE_SECURE_SETTINGS
 * Sans cette permission, l'écran DNS affiche la procédure manuelle.
 */
object PrivateDnsManager {

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    fun canApply(context: Context): Boolean = isSupported() &&
        context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    fun adbCommand(context: Context) =
        "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"

    fun currentHost(context: Context): String? = runCatching {
        val mode = Settings.Global.getString(context.contentResolver, "private_dns_mode")
        if (mode == "hostname") Settings.Global.getString(context.contentResolver, "private_dns_specifier") else null
    }.getOrNull()

    /** host = null → retour au mode automatique (opportuniste). */
    fun apply(context: Context, host: String?): Boolean = runCatching {
        val cr = context.contentResolver
        if (host == null) {
            Settings.Global.putString(cr, "private_dns_mode", "opportunistic")
        } else {
            Settings.Global.putString(cr, "private_dns_specifier", host)
            Settings.Global.putString(cr, "private_dns_mode", "hostname")
        }
        true
    }.getOrDefault(false)
}
