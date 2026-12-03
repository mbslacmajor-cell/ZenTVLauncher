package com.zentv.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.zentv.launcher.ui.theme.ZenColors
import kotlinx.coroutines.delay

/** Surface « verre dépoli » focalisable, style tvOS : agrandissement + halo au focus. */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    focusedScale: Float = 1.06f,
    shape: RoundedCornerShape = RoundedCornerShape(14.dp),
    selected: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = focusedScale),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) ZenColors.GlassStrong else ZenColors.Glass,
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
            pressedContainerColor = Color(0xFFE0E0E0),
            pressedContentColor = Color.Black,
        ),
        glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(Color.White.copy(alpha = 0.25f), 10.dp)),
    ) {
        Row(
            Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = 8.dp, bottom = 2.dp),
        color = ZenColors.TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun ScreenTitle(text: String, subtitle: String? = null) {
    Column(Modifier.padding(bottom = 16.dp)) {
        Text(text, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        if (subtitle != null) Text(subtitle, color = ZenColors.TextSecondary, fontSize = 15.sp)
    }
}

/** Panneau de dialogue centré, focus automatique sur la première action. */
@Composable
fun ZenDialog(
    title: String,
    onDismiss: () -> Unit,
    message: String? = null,
    content: @Composable (firstFocus: FocusRequester) -> Unit,
) {
    val first = remember { FocusRequester() }
    // Protection appui long : la touche OK encore enfoncée (répétitions + relâchement)
    // ne doit pas déclencher le premier bouton. On attend un relâchement d'OK
    // ou 500 ms sans touche OK maintenue avant d'accepter une validation.
    var armed by remember { mutableStateOf(false) }
    var okHeld by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .widthIn(min = 420.dp, max = 640.dp)
                .background(Color(0xF21C1C1E), RoundedCornerShape(24.dp))
                .onPreviewKeyEvent { ev ->
                    val isOk = ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter
                    if (!isOk || armed) return@onPreviewKeyEvent false
                    when (ev.type) {
                        KeyEventType.KeyDown -> okHeld = true
                        KeyEventType.KeyUp -> { okHeld = false; armed = true }
                    }
                    true // OK ignoré tant que la protection est active
                }
                .padding(28.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                if (message != null) Text(message, color = ZenColors.TextSecondary, fontSize = 16.sp)
                content(first)
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { first.requestFocus() }
        delay(420)
        // Ouvert sans appui long (touche Menu, clic simple) : on arme dès que OK n'est plus maintenu
        while (!armed) {
            if (!okHeld) armed = true else delay(100)
        }
    }
}

/** Liste de choix (langue, ville, intervalle…). */
@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    ZenDialog(title = title, onDismiss = onDismiss) { first ->
        val selIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = selIndex)
        LazyColumn(
            Modifier.heightIn(max = 460.dp),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
        ) {
            itemsIndexed(options) { index, (value, label) ->
                GlassButton(
                    onClick = { onSelect(value); onDismiss() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (index == selIndex) Modifier.focusRequester(first) else Modifier),
                    selected = value == selected,
                    focusedScale = 1.03f,
                ) {
                    Text(if (value == selected) "✓  $label" else label, fontSize = 18.sp)
                }
            }
        }
    }
}

fun outlineBorder(color: Color, width: Int = 2, shape: RoundedCornerShape = RoundedCornerShape(14.dp)) =
    Border(border = BorderStroke(width.dp, color), shape = shape)
