package com.zentv.launcher.ui.components

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.zentv.launcher.R
import com.zentv.launcher.data.media.MediaItem
import com.zentv.launcher.data.news.NewsItem
import com.zentv.launcher.ui.theme.ZenColors
import kotlinx.coroutines.delay
import java.util.Locale

// ------------------------------------------------------------------ Actualités

/** Petit bandeau d'actualités : un titre à la fois, rotation toutes les 8 s. */
@Composable
fun NewsTicker(
    news: List<NewsItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    rtl: Boolean = false,
) {
    if (news.isEmpty()) return
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LocalLayoutDirection.current) {
        NewsTickerContent(news, onClick, modifier, label)
    }
}

@Composable
private fun NewsTickerContent(news: List<NewsItem>, onClick: () -> Unit, modifier: Modifier, label: String?) {
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(news) {
        index = 0
        while (true) { delay(8_000); index = (index + 1) % news.size.coerceAtMost(8) }
    }
    GlassButton(
        onClick = onClick,
        modifier = modifier.widthIn(max = 760.dp),
        shape = RoundedCornerShape(50),
        focusedScale = 1.03f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text("📰", fontSize = 14.sp)
        if (label != null) Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        AnimatedContent(
            targetState = news.getOrNull(index) ?: news.first(),
            transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(250)) },
            label = "news",
        ) { item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                if (item.source.isNotBlank()) {
                    Text("  · ${item.source}", fontSize = 12.sp, maxLines = 1, modifier = Modifier.alpha(0.7f))
                }
            }
        }
    }
}

@Composable
fun NewsDialog(news: List<NewsItem>, onDismiss: () -> Unit, title: String? = null, rtl: Boolean = false) {
    val context = LocalContext.current
    val dir = if (rtl) LayoutDirection.Rtl else LocalLayoutDirection.current
    ZenDialog(title = title ?: stringResource(R.string.news_title), onDismiss = onDismiss) { first ->
      CompositionLocalProvider(LocalLayoutDirection provides dir) {
        LazyColumn(
            Modifier.heightIn(max = 440.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(4.dp),
        ) {
            itemsIndexed(news.take(12)) { i, item ->
                GlassButton(
                    onClick = { openUrl(context, item.link) },
                    modifier = Modifier.fillMaxWidth().then(if (i == 0) Modifier.focusRequester(first) else Modifier),
                    focusedScale = 1.02f,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Column {
                        Text(item.title, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (item.source.isNotBlank()) Text(item.source, fontSize = 12.sp, modifier = Modifier.alpha(0.7f))
                    }
                }
            }
        }
        Text(stringResource(R.string.news_source), color = ZenColors.TextSecondary, fontSize = 12.sp)
      }
    }
}

private fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

// ------------------------------------------------------------------ Films & séries

private val PosterShape = RoundedCornerShape(10.dp)

/** Rangée d'affiches compactes (2:3), titre visible au focus. */
@Composable
fun PosterRow(items: List<MediaItem>, onClick: (MediaItem) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        items(items, key = { (if (it.isSeries) "tv" else "mv") + it.id }) { item ->
            PosterCard(item) { onClick(item) }
        }
    }
}

@Composable
private fun PosterCard(item: MediaItem, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            shape = ClickableSurfaceDefaults.shape(PosterShape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
            colors = ClickableSurfaceDefaults.colors(containerColor = Color(0x40FFFFFF), focusedContainerColor = Color(0x66FFFFFF)),
            border = ClickableSurfaceDefaults.border(
                focusedBorder = Border(BorderStroke(2.dp, Color.White.copy(alpha = 0.9f)), shape = PosterShape),
            ),
            glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(Color.White.copy(alpha = 0.3f), 10.dp)),
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.rating > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(3.dp)
                        .background(Color(0xCC000000), RoundedCornerShape(5.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text("★ %.1f".format(Locale.US, item.rating), color = ZenColors.Warn, fontSize = 9.sp)
                }
            }
        }
        Text(
            item.title, fontSize = 10.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp).alpha(if (focused) 1f else 0f),
        )
    }
}

/** Fiche détaillée + recherche du titre sur la TV (Google TV, YouTube…). */
@Composable
fun MediaDialog(item: MediaItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ZenDialog(title = item.title, onDismiss = onDismiss) { first ->
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            AsyncImage(
                model = item.posterUrl, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.width(120.dp).aspectRatio(2f / 3f).background(Color(0x22FFFFFF), PosterShape),
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val kind = stringResource(if (item.isSeries) R.string.media_series else R.string.media_movie)
                Text(listOf(kind, item.year).filter { it.isNotBlank() }.joinToString(" · "),
                    color = ZenColors.TextSecondary, fontSize = 15.sp)
                if (item.rating > 0) Text("★ %.1f / 10".format(Locale.US, item.rating), color = ZenColors.Warn, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    item.overview.ifBlank { stringResource(R.string.media_no_overview) },
                    color = Color.White, fontSize = 14.sp, maxLines = 8, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassButton(onClick = { searchOnTv(context, item.title); onDismiss() }, modifier = Modifier.focusRequester(first)) {
                Text("🔍  " + stringResource(R.string.search_on_tv))
            }
            GlassButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    }
}

private fun searchOnTv(context: Context, query: String) {
    val intents = listOf(
        Intent("android.search.action.GLOBAL_SEARCH").putExtra(SearchManager.QUERY, query),
        Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query))),
    )
    for (i in intents) {
        if (runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
}
