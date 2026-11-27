package com.tuanbao.news.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tuanbao.news.data.ChinaNewsRepository
import com.tuanbao.news.data.NewsArticle
import com.tuanbao.news.data.NewsItem
import com.tuanbao.news.util.dateOf
import com.tuanbao.news.util.formatDateZh
import com.tuanbao.news.util.formatTimeZh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(
    items: List<NewsItem>,
    loading: Boolean,
    error: String?,
    updatedAtMs: Long,
    isTablet: Boolean,
    repository: ChinaNewsRepository,
    onRefresh: () -> Unit,
    embedded: Boolean = false,
    onBack: () -> Unit = {},
) {
    var readingItem by remember { mutableStateOf<NewsItem?>(null) }

    BackHandler(enabled = readingItem != null || !embedded) {
        if (readingItem != null) readingItem = null else onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (readingItem != null || !embedded) {
                        IconButton(onClick = {
                            if (readingItem != null) readingItem = null else onBack()
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            text = when {
                                readingItem != null -> "正文"
                                embedded -> "时事新闻"
                                else -> "今日要闻"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "中国新闻网 · 时政",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (readingItem == null) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                        } else {
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        when {
            readingItem != null -> {
                PhoneArticleReader(
                    item = readingItem!!,
                    repository = repository,
                    modifier = Modifier.padding(padding),
                )
            }

            loading && items.isEmpty() -> NewsLoading(Modifier.padding(padding))
            items.isEmpty() -> NewsEmpty(error, onRefresh, Modifier.padding(padding))
            isTablet -> TabletNews(
                items = items,
                updatedAtMs = updatedAtMs,
                repository = repository,
                modifier = Modifier.padding(padding),
            )
            else -> PhoneNews(
                items = items,
                loading = loading,
                error = error,
                updatedAtMs = updatedAtMs,
                onRefresh = onRefresh,
                onOpen = { readingItem = it },
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun PhoneNews(
    items: List<NewsItem>,
    loading: Boolean,
    error: String?,
    updatedAtMs: Long,
    onRefresh: () -> Unit,
    onOpen: (NewsItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SourceStrip(updatedAtMs, items.size) }
        item { FilterRow(items.size) }
        if (error != null) {
            item { NewsErrorBanner(error, onRefresh) }
        }
        items(items, key = { it.link }) { item ->
            NewsCard(
                item = item,
                featured = item == items.first(),
                onClick = { onOpen(item) },
            )
        }
        item {
            Text(
                text = "文字来自中国新闻网官方 RSS，正文在应用内阅读，保留来源署名。",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun TabletNews(
    items: List<NewsItem>,
    updatedAtMs: Long,
    repository: ChinaNewsRepository,
    modifier: Modifier = Modifier,
) {
    var selectedIndex by remember(items) { mutableIntStateOf(0) }
    val selected = items.getOrNull(selectedIndex) ?: items.first()

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .fillMaxHeight(),
        ) {
            SourceStrip(updatedAtMs, items.size)
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(items, key = { it.link }) { item ->
                    val index = items.indexOf(item)
                    NewsListRow(
                        item = item,
                        selected = index == selectedIndex,
                        onClick = { selectedIndex = index },
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            TabletArticleReader(
                item = selected,
                repository = repository,
            )
        }
    }
}

@Composable
private fun TabletArticleReader(
    item: NewsItem,
    repository: ChinaNewsRepository,
) {
    var article by remember(item.link) { mutableStateOf<NewsArticle?>(null) }
    var loading by remember(item.link) { mutableStateOf(true) }
    var error by remember(item.link) { mutableStateOf<String?>(null) }
    var retry by remember(item.link) { mutableIntStateOf(0) }

    LaunchedEffect(item.link, retry) {
        loading = true
        error = null
        try {
            article = repository.loadArticle(item)
        } catch (_: Throwable) {
            error = "正文加载失败，请稍后重试"
        } finally {
            loading = false
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "中国新闻网 · 时政",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = article?.title ?: item.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text = buildString {
                    append("中国新闻网")
                    if (item.publishedAtMs > 0) {
                        append(" · ")
                        append(formatDateZh(dateOf(item.publishedAtMs)))
                        append(" ")
                        append(formatTimeZh(item.publishedAtMs))
                    }
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        if (error != null && article == null) {
            item {
                Text(
                    text = error.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { retry++ },
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text("重新加载")
                }
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }

        article?.let { content ->
            if (content.fallback) {
                item {
                    Text(
                        text = "完整正文暂时未能加载，先显示 RSS 摘要。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
            itemsIndexed(content.paragraphs) { _, paragraph ->
                Text(
                    text = paragraph,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 3.dp),
                )
            }
            item {
                Text(
                    text = "正文来自中国新闻网，仅用于家庭阅读；请保留来源署名。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun PhoneArticleReader(
    item: NewsItem,
    repository: ChinaNewsRepository,
    modifier: Modifier = Modifier,
) {
    var article by remember(item.link) { mutableStateOf<NewsArticle?>(null) }
    var loading by remember(item.link) { mutableStateOf(true) }
    var error by remember(item.link) { mutableStateOf<String?>(null) }
    var retry by remember(item.link) { mutableIntStateOf(0) }

    LaunchedEffect(item.link, retry) {
        loading = true
        error = null
        try {
            article = repository.loadArticle(item)
        } catch (_: Throwable) {
            error = "正文加载失败，请稍后重试"
        } finally {
            loading = false
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = article?.title ?: item.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = buildString {
                    append("中国新闻网")
                    if (item.publishedAtMs > 0) {
                        append(" · ")
                        append(formatDateZh(dateOf(item.publishedAtMs)))
                        append(" ")
                        append(formatTimeZh(item.publishedAtMs))
                    }
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
            )
        }

        if (loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        if (error != null && article == null) {
            item {
                Text(
                    text = error.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { retry++ },
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text("重新加载")
                }
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }

        article?.let { content ->
            if (content.fallback) {
                item {
                    Text(
                        text = "完整正文暂时未能加载，先显示 RSS 摘要。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            itemsIndexed(content.paragraphs) { _, paragraph ->
                Text(
                    text = paragraph,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 3.dp),
                )
            }
            item {
                Text(
                    text = "正文来自中国新闻网，仅用于家庭阅读；请保留来源署名。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun SourceStrip(updatedAtMs: Long, count: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = buildString {
                    append("中国新闻网 RSS · 更新于 ")
                    append(if (updatedAtMs > 0) formatTimeZh(updatedAtMs) else "刚刚")
                    append(" · ")
                    append(count)
                    append(" 条")
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FilterRow(count: Int) {
    Row(
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                text = "时政",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        ) {
            Text(
                text = "$count 条",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun NewsCard(
    item: NewsItem,
    featured: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = item.title,
                style = if (featured) {
                    MaterialTheme.typography.titleLarge
                } else {
                    MaterialTheme.typography.titleMedium
                },
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.summary.isNotBlank()) {
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (featured) 4 else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildString {
                        append("中国新闻网")
                        if (item.publishedAtMs > 0) {
                            append(" · ")
                            append(formatTimeZh(item.publishedAtMs))
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "阅读全文 →",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun NewsListRow(item: NewsItem, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (item.publishedAtMs > 0) formatTimeZh(item.publishedAtMs) else "中国新闻网",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun NewsErrorBanner(message: String, onRefresh: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onRefresh) {
                Text("重试")
            }
        }
    }
}

@Composable
private fun NewsLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text(
                text = "正在加载今日要闻…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NewsEmpty(error: String?, onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (error != null) "今日要闻加载失败" else "今天还没有要闻",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = error ?: "请稍后再试",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            Button(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("重新加载")
            }
        }
    }
}
