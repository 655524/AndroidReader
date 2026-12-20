package com.sakana.reader.ui.sources

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kyant.backdrop.Backdrop
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.local.BookSourceEntity
import com.sakana.reader.data.repository.BookRepository
import com.sakana.reader.engine.BookSourceEngine
import com.sakana.reader.engine.OnlineBookDetail
import com.sakana.reader.engine.OnlineBookSearchResult
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.LiquidGlassAnchoredMorphPopover
import com.sakana.reader.ui.components.MorphTriggerStyle
import com.sakana.reader.ui.components.toAnchorBoundsPx
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Liquid Glass Book Source Manager Sheet:
 * - Network URL import (GitHub Raw, Cloudflare, personal direct links, Legado JSON collections)
 * - Local JSON/TXT file import & direct raw JSON paste
 * - Toggle individual/all sources, disable JS-dependent sources, search & delete
 */
@Composable
fun BookSourceManagerSheet(
    visible: Boolean,
    anchorBounds: AnchorBoundsPx? = null,
    scrimAlphaBoost: Boolean = false,
    backdrop: Backdrop?,
    sources: List<BookSourceEntity>,
    onImportFromUrl: (String, (Boolean, String) -> Unit) -> Unit,
    onImportFromFile: () -> Unit,
    onImportFromRawJson: (String, (Boolean, String) -> Unit) -> Unit,
    onToggleSource: (String, Boolean) -> Unit,
    onSetAllEnabled: (Boolean) -> Unit,
    onDisableJsSources: () -> Unit,
    onDeleteSource: (String) -> Unit,
    onDeleteAllSources: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReaderTheme.colors
    val context = LocalContext.current
    val glassCardBg = if (colors.isDark) Color.White.copy(alpha = 0.095f) else Color.White.copy(alpha = 0.56f)
    val glassCardBorder = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)

    // 0 = none, 1 = network URL import, 2 = paste raw JSON
    var importPanelMode by remember { mutableIntStateOf(0) }
    var urlInput by remember { mutableStateOf("") }
    var rawJsonInput by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var importStatusMsg by remember { mutableStateOf<String?>(null) }
    var importStatusError by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var clearConfirmAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var clearBtnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    BackHandler(enabled = showClearConfirm) {
        showClearConfirm = false
    }

    val enabledCount = remember(sources) { sources.count { it.enabled && it.bookSourceType == 0 } }
    val jsCount = remember(sources) { sources.count { it.hasJsRules } }
    val filteredSources = remember(sources, filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) sources
        else sources.filter {
            it.bookSourceName.lowercase().contains(q) ||
                it.bookSourceGroup.lowercase().contains(q) ||
                it.bookSourceUrl.lowercase().contains(q)
        }
    }

    fun readClipboardText(): String {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount <= 0) return ""
        return clip.getItemAt(0).coerceToText(context)?.toString().orEmpty().trim()
    }

    LiquidGlassAnchoredMorphPopover(
        visible = visible,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        expandedWidth = 352.dp,
        expandedHeight = 580.dp,
        expandedCornerRadius = 28.dp,
        triggerStyle = if (scrimAlphaBoost) MorphTriggerStyle.RowCard else MorphTriggerStyle.CircleGlass,
        preferHorizontalCenter = true,
        scrimAlphaBoost = scrimAlphaBoost,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "网络书源管理",
                        color = colors.labelPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (sources.isEmpty()) {
                            "兼容开源阅读 (Legado) 轻量静态 JSON 书源"
                        } else {
                            "共 ${sources.size} 条书源 · 已启用 $enabledCount 条${if (jsCount > 0) " · $jsCount 条含 JS" else ""}"
                        },
                        color = colors.labelSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, "关闭", tint = colors.labelSecondary, modifier = Modifier.size(19.dp))
                }
            }

            // Three Quick Import Actions: Network URL / Local JSON / Paste JSON
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SourceActionPill(
                    icon = Icons.Rounded.CloudDownload,
                    label = "网络导入",
                    highlighted = importPanelMode == 1,
                    primaryStyle = true,
                    onClick = {
                        importStatusMsg = null
                        importPanelMode = if (importPanelMode == 1) 0 else 1
                    },
                    modifier = Modifier.weight(1.15f)
                )
                SourceActionPill(
                    icon = Icons.Rounded.UploadFile,
                    label = "本地 JSON",
                    highlighted = false,
                    primaryStyle = false,
                    onClick = {
                        importPanelMode = 0
                        onImportFromFile()
                    },
                    modifier = Modifier.weight(1f)
                )
                SourceActionPill(
                    icon = Icons.Rounded.ContentPaste,
                    label = "粘贴 JSON",
                    highlighted = importPanelMode == 2,
                    primaryStyle = false,
                    onClick = {
                        importStatusMsg = null
                        importPanelMode = if (importPanelMode == 2) 0 else 2
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Expandable Network URL Import Panel
            AnimatedVisibility(
                visible = importPanelMode == 1,
                enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(glassCardBg)
                        .border(0.7.dp, glassCardBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text(
                        text = "输入书源 JSON 链接（GitHub Raw / 网盘直链 / 聚合站）",
                        color = colors.labelSecondary,
                        fontSize = 12.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.cardSurface)
                            .border(0.7.dp, colors.divider, RoundedCornerShape(11.dp))
                            .padding(horizontal = 11.dp, vertical = 10.dp)
                    ) {
                        if (urlInput.isEmpty()) {
                            Text(
                                text = "https://raw.githubusercontent.com/.../sources.json",
                                color = colors.labelTertiary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.labelPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(colors.accentBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.elevatedSurface)
                                .clickable {
                                    val pasted = readClipboardText()
                                    if (pasted.isNotEmpty()) urlInput = pasted
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text("粘贴剪贴板", color = colors.labelPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isImporting || urlInput.isBlank()) colors.accentBlue.copy(alpha = 0.45f) else colors.accentBlue)
                                .clickable(enabled = !isImporting && urlInput.isNotBlank()) {
                                    isImporting = true
                                    importStatusMsg = null
                                    onImportFromUrl(urlInput.trim()) { ok, msg ->
                                        isImporting = false
                                        importStatusMsg = msg
                                        importStatusError = !ok
                                        if (ok) {
                                            urlInput = ""
                                            importPanelMode = 0
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isImporting) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.8.dp, color = Color.White)
                                    Text("导入中…", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Text("下载并导入", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Expandable Raw JSON Paste Panel
            AnimatedVisibility(
                visible = importPanelMode == 2,
                enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(glassCardBg)
                        .border(0.7.dp, glassCardBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text(
                        text = "直接粘贴 Legado 书源 JSON 文本（单条对象或数组均可）",
                        color = colors.labelSecondary,
                        fontSize = 12.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(82.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.cardSurface)
                            .border(0.7.dp, colors.divider, RoundedCornerShape(11.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        if (rawJsonInput.isEmpty()) {
                            Text(
                                text = "[{\"bookSourceName\": \"...\", \"bookSourceUrl\": \"https://...\"}]",
                                color = colors.labelTertiary,
                                fontSize = 12.sp,
                            )
                        }
                        BasicTextField(
                            value = rawJsonInput,
                            onValueChange = { rawJsonInput = it },
                            textStyle = TextStyle(color = colors.labelPrimary, fontSize = 12.sp),
                            cursorBrush = SolidColor(colors.accentBlue),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.elevatedSurface)
                                .clickable {
                                    val pasted = readClipboardText()
                                    if (pasted.isNotEmpty()) rawJsonInput = pasted
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text("读取剪贴板", color = colors.labelPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isImporting || rawJsonInput.isBlank()) colors.accentBlue.copy(alpha = 0.45f) else colors.accentBlue)
                                .clickable(enabled = !isImporting && rawJsonInput.isNotBlank()) {
                                    isImporting = true
                                    importStatusMsg = null
                                    onImportFromRawJson(rawJsonInput) { ok, msg ->
                                        isImporting = false
                                        importStatusMsg = msg
                                        importStatusError = !ok
                                        if (ok) {
                                            rawJsonInput = ""
                                            importPanelMode = 0
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            Text("解析并写入", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Status Feedback Banner
            AnimatedVisibility(visible = !importStatusMsg.isNullOrBlank()) {
                Text(
                    text = importStatusMsg.orEmpty(),
                    color = if (importStatusError) colors.destructiveRed else colors.accentBlue,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (importStatusError) colors.destructiveRed.copy(alpha = 0.12f)
                            else colors.accentBlue.copy(alpha = 0.12f)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Search + Bulk Controls when sources exist
            if (sources.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(glassCardBg)
                        .border(0.7.dp, glassCardBorder, CircleShape)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = colors.labelTertiary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (filterQuery.isEmpty()) {
                            Text("筛选已导入书源（名称 / 分组 / 域名）", color = colors.labelTertiary, fontSize = 12.5.sp)
                        }
                        BasicTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.labelPrimary, fontSize = 12.5.sp),
                            cursorBrush = SolidColor(colors.accentBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (filterQuery.isNotEmpty()) {
                        IconButton(onClick = { filterQuery = "" }, modifier = Modifier.size(22.dp)) {
                            Icon(Icons.Rounded.Close, "清空", tint = colors.labelSecondary, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniChipAction("全部启用", colors.labelPrimary, glassCardBg, glassCardBorder) { onSetAllEnabled(true) }
                    MiniChipAction("全部停用", colors.labelPrimary, glassCardBg, glassCardBorder) { onSetAllEnabled(false) }
                    if (jsCount > 0) {
                        MiniChipAction("停用含 JS 源", Color(0xFFD97706), glassCardBg, glassCardBorder) { onDisableJsSources() }
                    }
                    MiniChipAction(
                        label = "清空全部",
                        textColor = colors.destructiveRed,
                        bgColor = glassCardBg,
                        borderColor = glassCardBorder,
                        modifier = Modifier.onGloballyPositioned { clearBtnCoords = it }
                    ) {
                        clearConfirmAnchor = clearBtnCoords.toAnchorBoundsPx()
                        showClearConfirm = true
                    }
                }
            }

            // Source List or Empty Guide
            if (filteredSources.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = colors.labelTertiary.copy(alpha = 0.6f),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (sources.isEmpty()) "尚未导入网络书源" else "未匹配到相关书源",
                            color = colors.labelPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (sources.isEmpty()) "点击上方「网络导入」贴入开源阅读 JSON 书源链接即可" else "尝试更换筛选关键词",
                            color = colors.labelSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(filteredSources, key = { it.bookSourceUrl }) { src ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glassCardBg)
                                .border(0.7.dp, glassCardBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = src.bookSourceName,
                                        color = colors.labelPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (src.bookSourceGroup.isNotBlank()) {
                                        Text(
                                            text = src.bookSourceGroup.substringBefore(",").take(8),
                                            color = colors.accentBlue,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.accentBlue.copy(alpha = 0.13f))
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                    if (src.hasJsRules) {
                                        Text(
                                            text = "含 JS",
                                            color = Color(0xFFD97706),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0xFFD97706).copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    } else if (src.bookSourceType != 0) {
                                        Text(
                                            text = "非文本",
                                            color = colors.labelTertiary,
                                            fontSize = 10.sp,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.elevatedSurface)
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = src.bookSourceUrl,
                                    color = colors.labelTertiary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = src.enabled,
                                onCheckedChange = { c -> onToggleSource(src.bookSourceUrl, c) }
                            )
                            IconButton(
                                onClick = { onDeleteSource(src.bookSourceUrl) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除书源",
                                    tint = colors.destructiveRed.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    LiquidGlassAnchoredMorphPopover(
        visible = showClearConfirm && visible,
        anchorBounds = clearConfirmAnchor,
        backdrop = backdrop,
        expandedWidth = 296.dp,
        expandedHeight = 186.dp,
        expandedCornerRadius = 26.dp,
        triggerStyle = MorphTriggerStyle.RowCard,
        scrimAlphaBoost = true,
        onDismiss = { showClearConfirm = false },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("清空全部书源", color = colors.labelPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "确定要删除已导入的 ${sources.size} 条网络书源吗？已打包入库的离线 EPUB 不会受影响。",
                    color = colors.labelSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.5.sp
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(glassCardBg)
                        .border(0.7.dp, glassCardBorder, CircleShape)
                        .clickable { showClearConfirm = false }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("取消", color = colors.labelPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(colors.destructiveRed)
                        .clickable {
                            showClearConfirm = false
                            onDeleteAllSources()
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("清空", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Liquid Glass Online Book Detail, Chapter TOC Preview & One-Tap EPUB3 Packaging Sheet.
 */
@Composable
fun OnlineBookDetailSheet(
    visible: Boolean,
    hit: OnlineBookSearchResult?,
    anchorBounds: AnchorBoundsPx? = null,
    backdrop: Backdrop?,
    repo: BookRepository,
    onBookPackaged: (BookEntity) -> Unit,
    onOpenBook: (BookEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReaderTheme.colors
    val scope = rememberCoroutineScope()
    val glassCardBg = if (colors.isDark) Color.White.copy(alpha = 0.095f) else Color.White.copy(alpha = 0.56f)
    val glassCardBorder = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)

    var loadingDetail by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf<String?>(null) }
    var sourceEntity by remember { mutableStateOf<BookSourceEntity?>(null) }
    var detail by remember { mutableStateOf<OnlineBookDetail?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    // Chapter range selection (1-based strings for friendly user input)
    var rangeStartText by remember { mutableStateOf("1") }
    var rangeEndText by remember { mutableStateOf("1") }

    // Packaging progress state
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var isPackaging by remember { mutableStateOf(false) }
    var progressDone by remember { mutableIntStateOf(0) }
    var progressTotal by remember { mutableIntStateOf(0) }
    var progressTitle by remember { mutableStateOf("") }
    var packageError by remember { mutableStateOf<String?>(null) }
    var packagedBook by remember { mutableStateOf<BookEntity?>(null) }

    // Cancel any active packaging cleanly when sheet hides
    DisposableEffect(visible) {
        onDispose {
            if (!visible) {
                downloadJob?.cancel()
                downloadJob = null
            }
        }
    }

    LaunchedEffect(visible, hit?.bookUrl, hit?.sourceUrl, reloadNonce) {
        if (!visible || hit == null) return@LaunchedEffect
        downloadJob?.cancel()
        downloadJob = null
        isPackaging = false
        packagedBook = null
        packageError = null
        detail = null
        detailError = null
        loadingDetail = true
        try {
            val src = repo.getBookSource(hit.sourceUrl)
                ?: error("该书源已被移除")
            sourceEntity = src
            val fetched = BookSourceEngine.fetchBookDetailAndToc(src, hit)
            detail = fetched
            val totalCh = fetched.chapters.size
            rangeStartText = "1"
            rangeEndText = totalCh.coerceAtLeast(1).toString()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            detailError = t.message ?: "加载书籍详情与目录失败"
        } finally {
            loadingDetail = false
        }
    }

    var displayedHit by remember { mutableStateOf(hit) }
    if (hit != null) {
        displayedHit = hit
    }

    LiquidGlassAnchoredMorphPopover(
        visible = visible && hit != null,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        expandedWidth = 360.dp,
        expandedHeight = 608.dp,
        expandedCornerRadius = 30.dp,
        triggerStyle = MorphTriggerStyle.RowCard,
        preferHorizontalCenter = true,
        scrimAlphaBoost = true,
        onDismiss = {
            downloadJob?.cancel()
            onDismiss()
        },
    ) {
        val currentHit = displayedHit ?: return@LiquidGlassAnchoredMorphPopover
        val totalChapters = detail?.chapters?.size ?: 0
        val parsedStart = (rangeStartText.toIntOrNull() ?: 1).coerceIn(1, totalChapters.coerceAtLeast(1))
        val parsedEnd = (rangeEndText.toIntOrNull() ?: totalChapters.coerceAtLeast(1))
            .coerceIn(parsedStart, totalChapters.coerceAtLeast(parsedStart))
        val selectedCount = if (totalChapters > 0) (parsedEnd - parsedStart + 1) else 0

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "书籍详情与离线打包",
                    color = colors.labelPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = {
                        downloadJob?.cancel()
                        onDismiss()
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Rounded.Close, "关闭", tint = colors.labelSecondary, modifier = Modifier.size(19.dp))
                }
            }

            // Book Hero Card (Cover + Title + Author + Source + Intro)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glassCardBg)
                    .border(0.7.dp, glassCardBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                OnlineCoverThumbnail(
                    coverUrl = detail?.coverUrl ?: currentHit.coverUrl,
                    title = detail?.name ?: currentHit.name,
                    modifier = Modifier
                        .width(68.dp)
                        .aspectRatio(0.70f)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = detail?.name ?: currentHit.name,
                        color = colors.labelPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = detail?.author ?: currentHit.author,
                        color = colors.labelSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentHit.sourceName,
                            color = colors.accentBlue,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accentBlue.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                        if (totalChapters > 0) {
                            Text(
                                text = "共 $totalChapters 章",
                                color = colors.labelSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    val introText = (detail?.intro ?: currentHit.intro).trim()
                    if (introText.isNotEmpty()) {
                        Text(
                            text = introText,
                            color = colors.labelSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Middle Section: Loading / Error / Chapter Range + TOC Preview
            when {
                loadingDetail -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = colors.accentBlue, strokeWidth = 2.4.dp, modifier = Modifier.size(30.dp))
                            Text("正在从「${currentHit.sourceName}」解析目录…", color = colors.labelSecondary, fontSize = 13.sp)
                        }
                    }
                }

                detailError != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(detailError ?: "解析失败", color = colors.destructiveRed, fontSize = 13.5.sp)
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accentBlue)
                                    .clickable { reloadNonce++ }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("重试解析", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                totalChapters == 0 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("未能提取到章节目录", color = colors.labelPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "该书源的目录规则可能依赖动态 JS 脚本或站点已改版，可尝试切换其他书源结果。",
                                color = colors.labelSecondary,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                }

                else -> {
                    // Range Picker Strip
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glassCardBg)
                            .border(0.7.dp, glassCardBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("打包章节范围", color = colors.labelSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (totalChapters > 50) {
                                    MiniChipAction("前50章", colors.accentBlue, colors.cardSurface, colors.divider) {
                                        rangeStartText = "1"
                                        rangeEndText = "50"
                                    }
                                }
                                if (totalChapters > 200) {
                                    MiniChipAction("前200章", colors.accentBlue, colors.cardSurface, colors.divider) {
                                        rangeStartText = "1"
                                        rangeEndText = "200"
                                    }
                                }
                                MiniChipAction("全部", colors.accentBlue, colors.cardSurface, colors.divider) {
                                    rangeStartText = "1"
                                    rangeEndText = totalChapters.toString()
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("第", color = colors.labelSecondary, fontSize = 12.5.sp)
                            ChapterNumberBox(
                                value = rangeStartText,
                                enabled = !isPackaging,
                                onValueChange = { rangeStartText = it.filter(Char::isDigit).take(5) },
                                modifier = Modifier.width(66.dp)
                            )
                            Text("章  至  第", color = colors.labelSecondary, fontSize = 12.5.sp)
                            ChapterNumberBox(
                                value = rangeEndText,
                                enabled = !isPackaging,
                                onValueChange = { rangeEndText = it.filter(Char::isDigit).take(5) },
                                modifier = Modifier.width(66.dp)
                            )
                            Text("章（共 $selectedCount 章）", color = colors.labelPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    // Chapter TOC List Preview
                    val chaptersList = detail?.chapters.orEmpty()
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(glassCardBg)
                            .border(0.7.dp, glassCardBorder, RoundedCornerShape(14.dp)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        items(chaptersList, key = { "${it.index}_${it.url}" }) { ch ->
                            val inRange = (ch.index + 1) in parsedStart..parsedEnd
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${ch.index + 1}.",
                                        color = if (inRange) colors.accentBlue else colors.labelTertiary,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier.width(34.dp)
                                    )
                                    Text(
                                        text = ch.title,
                                        color = if (inRange) colors.labelPrimary else colors.labelTertiary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                HorizontalDivider(color = colors.divider.copy(alpha = 0.35f), thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }

            // Bottom Action Area: Packaging Progress / Completed / Start CTA
            when {
                packagedBook != null -> {
                    val readyBook = packagedBook!!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.accentBlue.copy(alpha = if (colors.isDark) 0.18f else 0.11f))
                            .border(0.8.dp, colors.accentBlue.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                            Text(
                                text = "《${readyBook.title}》已打包为标准 EPUB 并加入书库",
                                color = colors.labelPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(colors.accentBlue)
                                .clickable {
                                    onDismiss()
                                    onOpenBook(readyBook)
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.AutoStories, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text("立即打开阅读", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                isPackaging -> {
                    val frac = if (progressTotal > 0) (progressDone.toFloat() / progressTotal.toFloat()).coerceIn(0f, 1f) else 0f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glassCardBg)
                            .border(0.7.dp, glassCardBorder, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "正在缓存 $progressDone / $progressTotal 章",
                                color = colors.labelPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "取消",
                                color = colors.destructiveRed,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        downloadJob?.cancel()
                                        downloadJob = null
                                        isPackaging = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            color = colors.accentBlue,
                            trackColor = colors.divider.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = progressTitle.ifBlank { "准备抓取章节…" },
                            color = colors.labelSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                else -> {
                    if (!packageError.isNullOrBlank()) {
                        Text(
                            text = packageError.orEmpty(),
                            color = colors.destructiveRed,
                            fontSize = 12.sp,
                        )
                    }
                    val canPack = detail != null && sourceEntity != null && selectedCount > 0
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(if (canPack) colors.accentBlue else colors.accentBlue.copy(alpha = 0.35f))
                            .clickable(enabled = canPack) {
                                val src = sourceEntity ?: return@clickable
                                val det = detail ?: return@clickable
                                packageError = null
                                isPackaging = true
                                progressDone = 0
                                progressTotal = selectedCount
                                progressTitle = "准备抓取章节…"
                                downloadJob = scope.launch {
                                    val res = repo.cacheAndPackageBookToEpub(
                                        source = src,
                                        detail = det,
                                        startIndex = parsedStart - 1,
                                        endIndex = parsedEnd - 1,
                                        onProgress = { done, total, chTitle ->
                                            progressDone = done
                                            progressTotal = total
                                            progressTitle = chTitle
                                        }
                                    )
                                    isPackaging = false
                                    res.onSuccess { book ->
                                        packagedBook = book
                                        onBookPackaged(book)
                                    }.onFailure { e ->
                                        if (e !is CancellationException) {
                                            packageError = e.message ?: "缓存打包失败"
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (selectedCount > 0) "缓存 $selectedCount 章并打包 EPUB 入库" else "暂无可缓存章节",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OnlineCoverThumbnail(
    coverUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val palette = remember(title) {
        val seed = (title.hashCode() and 0x7FFFFFFF) % 4
        when (seed) {
            0 -> listOf(Color(0xFF4A777D), Color(0xFF2D4D52))
            1 -> listOf(Color(0xFF5D6B82), Color(0xFF343E4F))
            2 -> listOf(Color(0xFF8C6249), Color(0xFF573B2B))
            else -> listOf(Color(0xFF6B5B7B), Color(0xFF3E334A))
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.linearGradient(palette))
            .border(0.6.dp, colors.divider.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title.take(6),
            color = Color.White.copy(alpha = 0.90f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(5.dp)
        )
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SourceActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    primaryStyle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val bg = when {
        highlighted -> colors.accentBlue
        primaryStyle -> colors.accentBlue.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
        else -> if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.62f)
    }
    val fg = when {
        highlighted -> Color.White
        primaryStyle -> colors.accentBlue
        else -> colors.labelPrimary
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(
                0.7.dp,
                if (highlighted || primaryStyle) colors.accentBlue.copy(alpha = 0.35f)
                else if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f),
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun MiniChipAction(
    label: String,
    textColor: Color,
    bgColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(0.7.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, color = textColor, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ChapterNumberBox(
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.cardSurface)
            .border(0.7.dp, colors.divider, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(color = colors.labelPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            cursorBrush = SolidColor(colors.accentBlue),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
