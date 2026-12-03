package com.zentv.launcher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.zentv.launcher.ui.LauncherRoot
import com.zentv.launcher.ui.LauncherViewModel
import com.zentv.launcher.ui.theme.ZenTheme
import com.zentv.launcher.util.LocaleHelper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()
    private val homeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Météo, prières et rotation des fonds uniquement quand le launcher est visible
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { vm.runForegroundJobs() }
        }

        val rtl = resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                ZenTheme { LauncherRoot(vm, homeEvents) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homeEvents.tryEmit(Unit)
    }
}
