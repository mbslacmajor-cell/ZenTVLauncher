package com.zentv.launcher.data.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.Collator

data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    /** L'application déclare une activité LEANBACK_LAUNCHER (pensée pour la TV). */
    val isTvApp: Boolean,
    /** Détection IPTV automatique (avant surcharges manuelles de l'utilisateur). */
    val autoIptv: Boolean,
)

/**
 * Source de vérité des applications installées. Se met à jour automatiquement
 * lors d'une installation / désinstallation / mise à jour.
 */
class AppRepository(private val context: Context, private val scope: CoroutineScope) {

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()
    private val mutex = Mutex()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = refresh()
    }

    init {
        refresh()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    fun refresh() {
        scope.launch(Dispatchers.IO) { mutex.withLock { _apps.value = load() } }
    }

    private fun load(): List<AppInfo> {
        val pm = context.packageManager
        val own = context.packageName
        val result = LinkedHashMap<String, AppInfo>()

        fun query(category: String, isTv: Boolean) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            val list = runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
            for (ri in list) {
                val ai = ri.activityInfo ?: continue
                if (ai.packageName == own || result.containsKey(ai.packageName)) continue
                val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(ai.packageName)
                result[ai.packageName] = AppInfo(
                    packageName = ai.packageName,
                    activityName = ai.name,
                    label = label,
                    isTvApp = isTv,
                    autoIptv = IptvDetector.isIptv(ai.packageName, label),
                )
            }
        }
        // Priorité aux activités TV (Leanback), puis aux applications mobiles classiques.
        query(Intent.CATEGORY_LEANBACK_LAUNCHER, isTv = true)
        query(Intent.CATEGORY_LAUNCHER, isTv = false)

        val collator = Collator.getInstance()
        return result.values.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    fun launchIntent(pkg: String): Intent? {
        val pm: PackageManager = context.packageManager
        return (pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg))
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    }
}
