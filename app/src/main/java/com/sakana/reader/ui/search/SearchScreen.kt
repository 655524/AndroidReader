package com.sakana.reader.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.BookCoverSnapshotBounds
import com.sakana.reader.ui.components.BookCoverView
import com.sakana.reader.ui.components.LocalBookCoverBoundsRegistry
import com.sakana.reader.ui.components.LocalStableStatusBarTop
import com.sakana.reader.ui.theme.ReaderTheme

/**
 * Matches Screenshot 2: minimalist "搜索" screen with pill search field and centered icon empty state.
 */
@Composable
fun SearchScreen(
    books: List<BookEntity>,
    onOpenBook: (BookEntity) -> Unit,
    onBookMoreClick: (BookEntity, AnchorBoundsPx) -> Unit,
) {
    val colors = ReaderTheme.colors
    var query by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = query.isNotEmpty()) {
        query = ""
    }

    val matchedBooks = remember(books, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else books.filter {
            it.title.lowercase().contains(q) ||
                it.author.lowercase().contains(q) ||
                (it.seriesName?.lowercase()?.contains(q) == true) ||
                it.format.lowercase().contains(q)
        }
    }

    val liveStatusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val stableStatusBarTop = LocalStableStatusBarTop.current
    val statusBarTop = if (stableStatusBarTop > 0.dp) stableStatusBarTop else liveStatusBarTop

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(top = statusBarTop)
    ) {
        // Large Title
        Text(
            text = "搜索",
            color = colors.labelPrimary,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
        )

        // Pill Search Field matching Screenshot 2
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(44.dp)
                .clip(CircleShape)
                .background(colors.cardSurface)
                .border(0.6.dp, colors.divider, CircleShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.labelSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "你的书库",
                        color = colors.labelSecondary,
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.labelPrimary,
                        fontSize = 15.sp,
                    ),
                    cursorBrush = SolidColor(colors.accentBlue),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(tween(160)) + scaleIn(tween(180), initialScale = 0.7f),
                exit = fadeOut(tween(120)) + scaleOut(tween(140), targetScale = 0.7f),
            ) {
                IconButton(onClick = { query = "" }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清除",
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        val searchMode = when {
            query.isBlank() -> 0
            matchedBooks.isEmpty() -> 1
            else -> 2
        }
        AnimatedContent(
            targetState = searchMode,
            transitionSpec = {
                (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(220)) { it / 28 }) togetherWith fadeOut(tween(140))
            },
            label = "search_state_transition",
            modifier = Modifier.weight(1f)
        ) { mode ->
            when (mode) {
                0 -> {
                    // Centered empty state matching Screenshot 2
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 110.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.labelTertiary.copy(alpha = 0.55f),
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "搜索书库",
                                color = colors.labelPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "按书名、作者、丛书或格式快速查找",
                                color = colors.labelSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                1 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 110.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "未找到包含「$query」的图书",
                            color = colors.labelSecondary,
                            fontSize = 15.sp
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 128.dp)
                    ) {
                        items(matchedBooks, key = { it.id }) { book ->
                            val registry = LocalBookCoverBoundsRegistry.current
                            var coverBounds by remember { mutableStateOf<BookCoverSnapshotBounds?>(null) }
                            Column(modifier = Modifier.animateItem()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            registry?.pinClickOrigin(book.id, coverBounds)
                                            onOpenBook(book)
                                        }
                                        .padding(horizontal = 20.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BookCoverView(
                                        book = book,
                                        modifier = Modifier
                                            .width(48.dp)
                                            .aspectRatio(0.70f),
                                        cornerRadius = 4.dp,
                                        transitionPriority = 2,
                                        onBoundsMeasured = { coverBounds = it },
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = book.title,
                                            color = colors.labelPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${book.author} · ${book.format} · ${book.progressPercent}%",
                                            color = colors.labelSecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    var moreAnchor by remember { mutableStateOf(AnchorBoundsPx(0f, 0f, 96f, 96f)) }
                                    IconButton(
                                        onClick = { onBookMoreClick(book, moreAnchor) },
                                        modifier = Modifier.onGloballyPositioned { coords ->
                                            val pos = coords.positionInRoot()
                                            moreAnchor = AnchorBoundsPx(
                                                left = pos.x,
                                                top = pos.y,
                                                width = coords.size.width.toFloat(),
                                                height = coords.size.height.toFloat(),
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Rounded.MoreHoriz, "更多", tint = colors.labelSecondary)
                                    }
                                }
                                HorizontalDivider(
                                    color = colors.divider.copy(alpha = 0.45f),
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 82.dp, end = 20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
