package com.zentv.launcher.ui.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.zentv.launcher.BuildConfig
import com.zentv.launcher.R
import com.zentv.launcher.data.location.TunisianCities
import com.zentv.launcher.data.prefs.WallpaperCategory
import com.zentv.launcher.system.SystemActions
import com.zentv.launcher.ui.LauncherViewModel
import com.zentv.launcher.ui.components.ChoiceDialog
import com.zentv.launcher.ui.components.GlassButton
import com.zentv.launcher.ui.components.ScreenTitle
import com.zentv.launcher.ui.components.SectionTitle
import com.zentv.launcher.ui.components.ZenDialog
import com.zentv.launcher.ui.components.currentLocale
import com.zentv.launcher.ui.theme.ZenColors
import com.zentv.launcher.util.LocaleHelper
import kotlinx.coroutines.delay

private enum class SettingsDialog { LANGUAGE, CITY, CATEGORY, INTERVAL, PEXELS, TMDB, DEFAULT_HELP }

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@Composable
fun SettingsScreen(vm: LauncherViewModel) {
    val context = LocalContext.current
    val locale = currentLocale()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val city by vm.city.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }

    // Statuts système rafraîchis à chaque retour sur l'écran
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val isDefault = remember(tick) { SystemActions.isDefaultLauncher(context) }
    val overrideOn = remember(tick) { SystemActions.isHomeOverrideEnabled(context) }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }

    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(60); runCatching { first.requestFocus() } }

    val on = stringResource(R.string.on)
    val off = stringResource(R.string.off)
    val langLabels = mapOf(
        "system" to stringResource(R.string.lang_system),
        "fr" to "Français",
        "ar" to "العربية",
        "en" to "English",
    )
    val categoryLabels = mapOf(
        WallpaperCategory.MIXED to stringResource(R.string.wp_mixed),
        WallpaperCategory.NATURE to stringResource(R.string.wp_nature),
        WallpaperCategory.CITY to stringResource(R.string.wp_city),
    )

    Column(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 32.dp)) {
        ScreenTitle(stringResource(R.string.launcher_settings))
        LazyColumn(
            Modifier.widthIn(max = 900.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
        ) {
            item { SectionTitle(stringResource(R.string.section_system)) }
            item {
                SettingRow(
                    title = stringResource(R.string.set_default_launcher),
                    value = if (isDefault) "✓ " + stringResource(R.string.is_default) else "✗ " + stringResource(R.string.not_default),
                    modifier = Modifier.focusRequester(first),
                ) {
                    val roleIntent = SystemActions.homeRoleIntent(context)
                    val launched = if (roleIntent != null) {
                        runCatching { roleLauncher.launch(roleIntent) }.isSuccess
                    } else false
                    if (!launched && !SystemActions.openHomeSettings(context)) {
                        dialog = SettingsDialog.DEFAULT_HELP
                    }
                }
            }
            item {
                SettingRow(
                    title = stringResource(R.string.home_override),
                    subtitle = stringResource(R.string.home_override_desc),
                    value = if (overrideOn) on else off,
                ) { SystemActions.openAccessibilitySettings(context) }
            }
            item {
                SettingRow(stringResource(R.string.default_launcher_help), value = "ⓘ") { dialog = SettingsDialog.DEFAULT_HELP }
            }
            item { SettingRow(stringResource(R.string.tv_settings), value = "›") { SystemActions.openTvSettings(context) } }

            item { SectionTitle(stringResource(R.string.section_display), Modifier.padding(top = 12.dp)) }
            item {
                SettingRow(stringResource(R.string.language), value = langLabels[LocaleHelper.getLanguage(context)]) {
                    dialog = SettingsDialog.LANGUAGE
                }
            }
            item { SettingRow(stringResource(R.string.clock_24h), value = if (settings.use24h) on else off) { vm.setUse24h(!settings.use24h) } }

            item { SectionTitle(stringResource(R.string.section_location), Modifier.padding(top = 12.dp)) }
            item { SettingRow(stringResource(R.string.city), value = city.displayName(locale)) { dialog = SettingsDialog.CITY } }
            item {
                SettingRow(
                    stringResource(R.string.auto_locate), subtitle = stringResource(R.string.auto_locate_desc),
                    value = if (settings.autoLocate) on else off,
                ) { vm.setAutoLocate(!settings.autoLocate) }
            }

            item { SectionTitle(stringResource(R.string.section_wallpaper), Modifier.padding(top = 12.dp)) }
            item { SettingRow(stringResource(R.string.wp_category), value = categoryLabels[settings.wallpaperCategory]) { dialog = SettingsDialog.CATEGORY } }
            item {
                SettingRow(stringResource(R.string.wp_interval), value = stringResource(R.string.minutes, settings.wallpaperIntervalMin)) {
                    dialog = SettingsDialog.INTERVAL
                }
            }
            item { SettingRow(stringResource(R.string.wp_next_now), value = "↻") { vm.nextWallpaperNow() } }
            item { SettingRow(stringResource(R.string.ken_burns), value = if (settings.kenBurns) on else off) { vm.setKenBurns(!settings.kenBurns) } }
            item {
                val hasKey = settings.pexelsKey.isNotBlank() || BuildConfig.PEXELS_API_KEY.isNotBlank()
                SettingRow(
                    stringResource(R.string.pexels_key), subtitle = stringResource(R.string.pexels_key_desc),
                    value = if (hasKey) "✓" else stringResource(R.string.pexels_none),
                ) { dialog = SettingsDialog.PEXELS }
            }

            item { SectionTitle(stringResource(R.string.section_widgets), Modifier.padding(top = 12.dp)) }
            item {
                val hasKey = settings.tmdbKey.isNotBlank() || BuildConfig.TMDB_API_KEY.isNotBlank()
                SettingRow(
                    stringResource(R.string.tmdb_key), subtitle = stringResource(R.string.tmdb_key_desc),
                    value = if (hasKey) "✓" else "✗",
                ) { dialog = SettingsDialog.TMDB }
            }

            item { SectionTitle(stringResource(R.string.section_about), Modifier.padding(top = 12.dp)) }
            item { SettingRow("Larine TV Launcher", subtitle = stringResource(R.string.about_desc), value = "v" + BuildConfig.VERSION_NAME) { } }
        }
    }

    when (dialog) {
        SettingsDialog.LANGUAGE -> ChoiceDialog(
            title = stringResource(R.string.language),
            options = LocaleHelper.SUPPORTED.map { it to (langLabels[it] ?: it) },
            selected = LocaleHelper.getLanguage(context),
            onSelect = { lang ->
                LocaleHelper.setLanguage(context, lang)
                context.findActivity()?.recreate()
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.CITY -> ChoiceDialog(
            title = stringResource(R.string.city),
            options = TunisianCities.all.map { it.id to it.displayName(locale) },
            selected = settings.cityId,
            onSelect = { vm.setCity(it) },
            onDismiss = { dialog = null },
        )
        SettingsDialog.CATEGORY -> ChoiceDialog(
            title = stringResource(R.string.wp_category),
            options = WallpaperCategory.entries.map { it to (categoryLabels[it] ?: it.name) },
            selected = settings.wallpaperCategory,
            onSelect = { vm.setWallpaperCategory(it) },
            onDismiss = { dialog = null },
        )
        SettingsDialog.INTERVAL -> {
            ChoiceDialog(
                title = stringResource(R.string.wp_interval),
                options = listOf(5, 10, 15, 30, 60, 180).map { it to context.getString(R.string.minutes, it) },
                selected = settings.wallpaperIntervalMin,
                onSelect = { vm.setWallpaperInterval(it) },
                onDismiss = { dialog = null },
            )
        }
        SettingsDialog.TMDB -> PexelsKeyDialog(
            initial = settings.tmdbKey,
            title = stringResource(R.string.tmdb_key),
            help = stringResource(R.string.tmdb_key_help),
            onSave = { vm.setTmdbKey(it) },
            onDismiss = { dialog = null },
        )
        SettingsDialog.PEXELS -> PexelsKeyDialog(
            initial = settings.pexelsKey,
            onSave = { vm.setPexelsKey(it); vm.nextWallpaperNow() },
            onDismiss = { dialog = null },
        )
        SettingsDialog.DEFAULT_HELP -> ZenDialog(
            title = stringResource(R.string.default_launcher_help),
            message = stringResource(R.string.default_launcher_steps, SystemActions.ADB_DISABLE_STOCK),
            onDismiss = { dialog = null },
        ) { f ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassButton(onClick = { SystemActions.openAccessibilitySettings(context); dialog = null }, modifier = Modifier.focusRequester(f)) {
                    Text(stringResource(R.string.open_accessibility))
                }
                GlassButton(onClick = { dialog = null }) { Text(stringResource(R.string.close)) }
            }
        }
        null -> Unit
    }
}

@Composable
private fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    onClick: () -> Unit,
) {
    GlassButton(onClick = onClick, modifier = modifier.fillMaxWidth(), focusedScale = 1.02f) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 19.sp)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = Color(0xFF8E8E93))
        }
        if (value != null) Text(value, fontSize = 17.sp)
    }
}

@Composable
private fun PexelsKeyDialog(
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.pexels_key),
    help: String = stringResource(R.string.pexels_key_help),
) {
    var text by remember { mutableStateOf(initial) }
    ZenDialog(
        title = title,
        message = help,
        onDismiss = onDismiss,
    ) { first ->
        BasicTextField(
            value = text,
            onValueChange = { text = it.trim() },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 18.sp, fontFamily = FontFamily.Monospace),
            cursorBrush = SolidColor(ZenColors.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave(text); onDismiss() }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(first)
                .background(Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                .padding(14.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassButton(onClick = { onSave(text); onDismiss() }) { Text(stringResource(R.string.save)) }
            GlassButton(onClick = { onSave(""); onDismiss() }) { Text(stringResource(R.string.clear)) }
            GlassButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    }
}
