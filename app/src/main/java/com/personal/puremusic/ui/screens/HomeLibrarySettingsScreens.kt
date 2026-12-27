package com.personal.puremusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.personal.puremusic.BuildConfig
import com.personal.puremusic.data.LibraryRepository
import com.personal.puremusic.data.MusicSourceEngine
import com.personal.puremusic.model.PlayerMenuSurface
import com.personal.puremusic.model.PreferredAudioQuality
import com.personal.puremusic.model.SearchChannel
import com.personal.puremusic.model.Track
import com.personal.puremusic.service.AudioPlayerController
import com.personal.puremusic.ui.components.LiquidGlassCapsule
import com.personal.puremusic.ui.components.LiquidGlassCard
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    sourceEngine: MusicSourceEngine,
    controller: AudioPlayerController,
    library: LibraryRepository,
    onOpenPlayer: () -> Unit
) {
    val playerState by controller.state.collectAsState()
    val recent by library.recentTracks.collectAsState()
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf(SearchChannel.AGGREGATED) }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }

    fun runSearch() {
        val kw = query.trim()
        if (kw.isEmpty()) return
        searching = true
        searchError = null
        scope.launch {
            try {
                results = sourceEngine.search(
                    keyword = kw,
                    page = 1,
                    channel = channel,
                    customApiBaseUrl = library.activeCustomApiUrl()
                )
                if (results.isEmpty()) searchError = "未搜索到匹配歌曲，请更换关键词重试"
            } catch (e: Exception) {
                searchError = e.localizedMessage ?: "搜索失败"
            } finally {
                searching = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("主页", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }

        // 私人漫游液态玻璃卡片
        item {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        controller.startRadio()
                        onOpenPlayer()
                    },
                cornerRadius = 22.dp,
                tint = Color(0xFF0A84FF)
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radio,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (playerState.roaming) "正在私人漫游" else "私人漫游",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (playerState.preparingRadio) "正在为你挑选推荐曲目…" else "结合你常听的歌手与热门榜，免代理无损直连",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp
                        )
                    }
                    if (playerState.preparingRadio) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }

        // 搜索栏
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索歌曲 / 歌手（支持 FLAC 无损 / 320K）", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White.copy(alpha = 0.45f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                    focusedContainerColor = Color(0xFF14161D),
                    unfocusedContainerColor = Color(0xFF14161D)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 搜索通道切换
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchChannel.entries.forEach { ch ->
                    val selected = ch == channel
                    LiquidGlassCapsule(
                        tint = if (selected) Color(0xFF0A84FF) else null,
                        modifier = Modifier.clickable {
                            channel = ch
                            if (query.isNotBlank()) runSearch()
                        }
                    ) {
                        Text(
                            text = ch.title,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        if (searching) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            }
        }

        searchError?.let { err ->
            item {
                Text(err, color = Color(0xFFFF9F0A), fontSize = 13.sp)
            }
        }

        if (results.isNotEmpty()) {
            item {
                Text("搜索结果 (${results.size})", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            items(results, key = { it.id }) { track ->
                TrackListRow(
                    track = track,
                    isActive = playerState.currentTrack?.id == track.id,
                    isCached = library.isCached(track),
                    onClick = {
                        controller.play(track, results)
                        onOpenPlayer()
                    }
                )
            }
        } else if (recent.isNotEmpty()) {
            item {
                Text("最近播放", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            items(recent.take(15), key = { it.id }) { track ->
                TrackListRow(
                    track = track,
                    isActive = playerState.currentTrack?.id == track.id,
                    isCached = library.isCached(track),
                    onClick = {
                        controller.play(track, recent)
                        onOpenPlayer()
                    }
                )
            }
        }
    }
}

@Composable
fun LibraryScreen(
    controller: AudioPlayerController,
    library: LibraryRepository,
    onOpenPlayer: () -> Unit
) {
    val favorites by library.favorites.collectAsState()
    val playlists by library.playlists.collectAsState()
    val cachedTracks by library.cachedTracks.collectAsState()
    val playerState by controller.state.collectAsState()
    var selectedSection by remember { mutableStateOf(0) } // 0: Favorites, 1: Playlists, 2: Cache

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("音乐库", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("我喜欢 (${favorites.size})", "歌单 (${playlists.size})", "离线缓存 (${cachedTracks.size})").forEachIndexed { idx, label ->
                    val selected = selectedSection == idx
                    LiquidGlassCapsule(
                        tint = if (selected) Color(0xFF0A84FF) else null,
                        modifier = Modifier.clickable { selectedSection = idx }
                    ) {
                        Text(
                            text = label,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> {
                if (favorites.isEmpty()) {
                    item { Text("暂无收藏歌曲，播放时点击星标即可收藏", color = Color.White.copy(alpha = 0.55f), fontSize = 14.sp) }
                } else {
                    items(favorites, key = { it.id }) { track ->
                        TrackListRow(
                            track = track,
                            isActive = playerState.currentTrack?.id == track.id,
                            isCached = library.isCached(track),
                            onClick = {
                                controller.play(track, favorites)
                                onOpenPlayer()
                            }
                        )
                    }
                }
            }
            1 -> {
                if (playlists.isEmpty()) {
                    item { Text("暂无自建歌单，可在播放器「更多」菜单中新建", color = Color.White.copy(alpha = 0.55f), fontSize = 14.sp) }
                } else {
                    items(playlists, key = { it.id }) { pl ->
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    pl.tracks.firstOrNull()?.let { first ->
                                        controller.play(first, pl.tracks)
                                        onOpenPlayer()
                                    }
                                },
                            cornerRadius = 16.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                    Text("${pl.tracks.size} 首歌曲", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                                }
                                IconButton(onClick = { library.deletePlaylist(pl.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "删除歌单", tint = Color.White.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                if (cachedTracks.isEmpty()) {
                    item { Text("暂无离线缓存歌曲", color = Color.White.copy(alpha = 0.55f), fontSize = 14.sp) }
                } else {
                    items(cachedTracks, key = { it.id }) { track ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.weight(1f)) {
                                TrackListRow(
                                    track = track,
                                    isActive = playerState.currentTrack?.id == track.id,
                                    isCached = true,
                                    onClick = {
                                        controller.play(track, cachedTracks)
                                        onOpenPlayer()
                                    }
                                )
                            }
                            IconButton(onClick = { library.deleteCache(track) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "删除缓存", tint = Color.White.copy(alpha = 0.65f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    controller: AudioPlayerController,
    library: LibraryRepository
) {
    val preferredQuality by library.preferredQuality.collectAsState()
    val menuSurface by library.menuSurface.collectAsState()
    val useCustomApi by library.useCustomApi.collectAsState()
    val customApiUrl by library.customApiBaseUrl.collectAsState()
    val favorites by library.favorites.collectAsState()
    val playlists by library.playlists.collectAsState()
    val cachedTracks by library.cachedTracks.collectAsState()
    val clipboard = LocalClipboardManager.current

    var feedback by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("设置", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }

        feedback?.let { msg ->
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, tint = Color(0xFF0A84FF)) {
                    Text(msg, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                }
            }
        }

        // 首选音质
        item {
            Text("播放与下载首选音质", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PreferredAudioQuality.entries.forEach { q ->
                            val selected = q == preferredQuality
                            LiquidGlassCapsule(
                                tint = if (selected) Color(0xFF0A84FF) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        library.setPreferredQuality(q)
                                        controller.reloadForPreferredQuality()
                                        feedback = "首选音质已切换为「${q.title}」"
                                    }
                            ) {
                                Text(
                                    text = q.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.align(Alignment.Center).padding(vertical = 9.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "默认「无损 FLAC」优先；若单曲无无损轨会自动降级 320K 极高 MP3，并经由探活门禁过滤试听片段。",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // 更多菜单样式（与 iOS 同步默认液态玻璃）
        item {
            Text("外观与交互", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("更多菜单样式", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerMenuSurface.entries.forEach { option ->
                            val selected = option == menuSurface
                            LiquidGlassCapsule(
                                tint = if (selected) Color(0xFF0A84FF) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        library.setMenuSurface(option)
                                        feedback = "更多菜单样式已切换为「${option.title}」"
                                    }
                            ) {
                                Text(
                                    text = option.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.align(Alignment.Center).padding(vertical = 9.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "默认启用「液态玻璃」表面，与 iOS 端 PureMusic 3.1.0 视觉同步。",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // 自定义音源 API
        item {
            Text("音源与接口扩展", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("启用自定义音源 API", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(checked = useCustomApi, onCheckedChange = { library.setUseCustomApi(it) })
                    }
                    OutlinedTextField(
                        value = customApiUrl,
                        onValueChange = { library.setCustomApiBaseUrl(it) },
                        placeholder = { Text("https://your-music-api.example.com", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White.copy(alpha = 0.4f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 备份与恢复
        item {
            Text("歌单备份与恢复 (JSON)", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidGlassCapsule(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    clipboard.setText(AnnotatedString(library.exportBackupJson()))
                                    feedback = "已复制歌单备份 JSON 到剪贴板（兼容 iOS 版导入）"
                                }
                        ) {
                            Text("复制备份 JSON", color = Color.White, fontSize = 12.sp, modifier = Modifier.align(Alignment.Center).padding(vertical = 10.dp))
                        }
                        LiquidGlassCapsule(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    val raw = clipboard.getText()?.text.orEmpty()
                                    feedback = if (raw.isBlank()) "剪贴板为空" else runCatching {
                                        library.importBackupJson(raw)
                                    }.getOrElse { "导入失败：${it.localizedMessage}" }
                                }
                        ) {
                            Text("从剪贴板导入", color = Color.White, fontSize = 12.sp, modifier = Modifier.align(Alignment.Center).padding(vertical = 10.dp))
                        }
                    }
                    Text("当前包含 ${favorites.size} 首收藏、${playlists.size} 个自建歌单", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                }
            }
        }

        // 关于
        item {
            Text("关于 PureMusic", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AboutInfoRow("本地音频缓存", "${cachedTracks.size} 首 · ${library.totalCacheSizeText()}")
                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                    AboutInfoRow("主音源引擎", "酷我无损 + 网易云 320K 聚合")
                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                    AboutInfoRow("版本", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) 国内无损直连聚合版")
                }
            }
        }
    }
}

@Composable
private fun AboutInfoRow(title: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = Color.White, fontSize = 14.sp)
        Text(value, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
    }
}

@Composable
fun TrackListRow(
    track: Track,
    isActive: Boolean,
    isCached: Boolean,
    onClick: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = 16.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1F222C)),
                contentAlignment = Alignment.Center
            ) {
                if (track.normalizedCoverUrl != null) {
                    AsyncImage(
                        model = track.normalizedCoverUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.White.copy(alpha = 0.45f))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (isActive) Color(0xFF0A84FF) else Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isCached) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadForOffline,
                            contentDescription = null,
                            tint = Color(0xFF30D158),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    val detail = listOfNotNull(
                        track.artist,
                        track.qualityLabel,
                        track.formattedDuration.takeIf { track.duration > 0 }
                    ).joinToString(" · ")
                    Text(
                        text = detail,
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isActive) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color(0xFF0A84FF))
            }
        }
    }
}

@Composable
fun MiniPlayerBar(
    controller: AudioPlayerController,
    onOpenFullPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by controller.state.collectAsState()
    val track = state.currentTrack ?: return

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable(onClick = onOpenFullPlayer),
        cornerRadius = 20.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1F222C)),
                contentAlignment = Alignment.Center
            ) {
                if (track.normalizedCoverUrl != null) {
                    AsyncImage(
                        model = track.normalizedCoverUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${track.artist} · ${state.currentQualityLabel}", color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { controller.togglePlayPause() }) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "播放/暂停",
                    tint = Color.White
                )
            }
            IconButton(onClick = { controller.nextTrack(userInitiated = true) }) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = Color.White)
            }
        }
    }
}
