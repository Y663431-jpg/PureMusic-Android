package com.personal.puremusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar

private data class HomeMixSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val artists: List<String>,
    val chartId: Long? = null,
    val losslessOnly: Boolean = false,
    val colors: List<Color>
)

private data class HomeChartSpec(
    val id: Long,
    val title: String,
    val subtitle: String,
    val colors: List<Color>
)

private data class HomeMoodSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val keywords: List<String>,
    val colors: List<Color>
)

private val HOME_MIXES = listOf(
    HomeMixSpec("daily", "每日推荐", "每天更新", listOf("周杰伦", "邓紫棋", "孙燕姿"), 3778678L, false, listOf(Color(0xFFE03E5A), Color(0xFF6B1D3B))),
    HomeMixSpec("night", "深夜独享", "安静治愈", listOf("陈绮贞", "房东的猫", "陈粒", "久石让"), null, false, listOf(Color(0xFF283593), Color(0xFF14183B))),
    HomeMixSpec("classic", "华语经典", "时光留声", listOf("张学友", "王菲", "陈奕迅", "周杰伦"), null, false, listOf(Color(0xFFC2731E), Color(0xFF5A310B))),
    HomeMixSpec("drive", "开车必听", "一路畅听", listOf("五月天", "Imagine Dragons", "Beyond", "告五人"), null, false, listOf(Color(0xFF1A73E8), Color(0xFF0E356B))),
    HomeMixSpec("western", "欧美精选", "流行热榜", listOf("Taylor Swift", "Adele", "Bruno Mars"), 2809513713L, false, listOf(Color(0xFF7B3FE4), Color(0xFF351968))),
    HomeMixSpec("love", "伤感情歌", "慢慢释怀", listOf("梁静茹", "薛之谦", "林宥嘉", "刘若英"), null, false, listOf(Color(0xFFB83B68), Color(0xFF4D172E))),
    HomeMixSpec("releases", "新歌速递", "新歌上榜", emptyList(), 3779629L, false, listOf(Color(0xFF0E8F7B), Color(0xFF074138))),
    HomeMixSpec("lossless", "无损精选", "细听原声", listOf("蔡琴", "陈奕迅", "邓紫棋", "王菲"), null, true, listOf(Color(0xFF3949AB), Color(0xFF19204F)))
)

private val HOME_CHARTS = listOf(
    HomeChartSpec(3778678L, "热歌榜", "全网高热度单曲", listOf(Color(0xFFE03A59), Color(0xFF681936))),
    HomeChartSpec(3779629L, "新歌榜", "近期新发精选", listOf(Color(0xFF1D7BD6), Color(0xFF0E3669))),
    HomeChartSpec(19723756L, "飙升榜", "热度飙升最快", listOf(Color(0xFF7D45DE), Color(0xFF331B66))),
    HomeChartSpec(2809513713L, "欧美热歌榜", "全球流行风向", listOf(Color(0xFFDF7624), Color(0xFF66310E)))
)

private val HOME_MOODS = listOf(
    HomeMoodSpec("mandopop", "华语流行", "百听不腻热曲", Icons.Rounded.Mic, listOf("周杰伦", "林俊杰", "邓紫棋"), listOf(Color(0xFFD63E68), Color(0xFF641A36))),
    HomeMoodSpec("cantopop", "粤语金曲", "港乐黄金时代", Icons.Rounded.AutoAwesome, listOf("陈奕迅", "张学友", "Beyond"), listOf(Color(0xFFC47520), Color(0xFF5A310C))),
    HomeMoodSpec("folk", "民谣治愈", "温柔吉他晚风", Icons.Rounded.Eco, listOf("房东的猫", "毛不易", "陈粒"), listOf(Color(0xFF1F996E), Color(0xFF0E4534))),
    HomeMoodSpec("rock", "摇滚燃曲", "能量拉满提神", Icons.Rounded.Bolt, listOf("五月天", "告五人", "Imagine Dragons"), listOf(Color(0xFF8A38CC), Color(0xFF3A1662))),
    HomeMoodSpec("instrumental", "轻音专注", "阅读工作伴奏", Icons.Rounded.Headphones, listOf("久石让", "坂本龙一", "林海"), listOf(Color(0xFF1D74B5), Color(0xFF0E345A))),
    HomeMoodSpec("rnb", "R&B / 都市", "律动复古节奏", Icons.Rounded.GraphicEq, listOf("陶喆", "方大同", "The Weeknd"), listOf(Color(0xFF3950C2), Color(0xFF1A2259)))
)

private val DEFAULT_ARTISTS = listOf(
    "周杰伦", "陈奕迅", "王心凌", "林俊杰", "邓紫棋", "薛之谦", "孙燕姿", "王菲", "告五人", "Taylor Swift"
)

private data class CollectionSheetData(
    val title: String,
    val subtitle: String,
    val colors: List<Color>,
    val tracks: List<Track>,
    val isLoading: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    sourceEngine: MusicSourceEngine,
    controller: AudioPlayerController,
    library: LibraryRepository,
    onOpenPlayer: () -> Unit
) {
    val playerState by controller.state.collectAsState()
    val recent by library.recentTracks.collectAsState()
    val favorites by library.favorites.collectAsState()
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf(SearchChannel.AGGREGATED) }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }

    val chartTracks = remember { mutableStateMapOf<Long, List<Track>>() }
    val artistCovers = remember { mutableStateMapOf<String, String>() }
    var hotPicks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loadingPicks by remember { mutableStateOf(false) }
    var pickRefreshNonce by remember { mutableIntStateOf(0) }
    var sheetData by remember { mutableStateOf<CollectionSheetData?>(null) }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..10 -> "早上好"
            in 11..13 -> "中午好"
            in 14..17 -> "下午好"
            in 18..22 -> "晚上好"
            else -> "深夜好"
        }
    }

    val recommendedArtists = remember(favorites, recent) {
        (library.seedArtists() + DEFAULT_ARTISTS).distinct().take(12)
    }

    // 首次进入并行拉取 4 大实时榜单 + 热门精选，内容立刻丰富饱满
    LaunchedEffect(Unit) {
        coroutineScope {
            HOME_CHARTS.forEach { chart ->
                launch {
                    val list = runCatching { sourceEngine.fetchChart(chart.id) }.getOrDefault(emptyList())
                    if (list.isNotEmpty()) {
                        chartTracks[chart.id] = list.take(40)
                    }
                }
            }
            recommendedArtists.take(8).forEach { artist ->
                launch {
                    val found = runCatching { sourceEngine.search(artist, 1) }.getOrDefault(emptyList())
                    val cover = found.firstOrNull { !it.normalizedCoverUrl.isNullOrBlank() }?.normalizedCoverUrl
                    if (cover != null) artistCovers[artist] = cover
                }
            }
        }
    }

    LaunchedEffect(pickRefreshNonce) {
        loadingPicks = true
        val picks = runCatching {
            sourceEngine.fetchRadioBatch(library.seedArtists(), library.dislikedKeys.value)
        }.getOrDefault(emptyList())
        if (picks.isNotEmpty()) {
            hotPicks = picks.map { it.track }
        }
        loadingPicks = false
    }

    fun openChart(chart: HomeChartSpec) {
        val existing = chartTracks[chart.id].orEmpty()
        sheetData = CollectionSheetData(chart.title, chart.subtitle, chart.colors, existing, existing.isEmpty())
        if (existing.isEmpty()) {
            scope.launch {
                val loaded = runCatching { sourceEngine.fetchChart(chart.id).take(50) }.getOrDefault(emptyList())
                if (loaded.isNotEmpty()) chartTracks[chart.id] = loaded
                sheetData = sheetData?.copy(tracks = loaded, isLoading = false)
            }
        }
    }

    fun openMix(mix: HomeMixSpec) {
        sheetData = CollectionSheetData(mix.title, mix.subtitle, mix.colors, emptyList(), true)
        scope.launch {
            val collected = mutableListOf<Track>()
            val seen = mutableSetOf<String>()
            if (mix.chartId != null) {
                val chartSongs = chartTracks[mix.chartId]
                    ?: runCatching { sourceEngine.fetchChart(mix.chartId) }.getOrDefault(emptyList())
                chartSongs.forEach { if (seen.add(it.radioKey)) collected.add(it) }
            }
            val artistJobs = mix.artists.shuffled().take(3).map { artist ->
                async { runCatching { sourceEngine.search(artist, 1) }.getOrDefault(emptyList()) }
            }
            artistJobs.awaitAll().flatten().forEach { t ->
                if ((!mix.losslessOnly || t.qualityLabel == "FLAC") && seen.add(t.radioKey)) {
                    collected.add(t)
                }
            }
            sheetData = sheetData?.copy(tracks = collected.shuffled().take(40), isLoading = false)
        }
    }

    fun openArtist(artist: String) {
        sheetData = CollectionSheetData(artist, "歌手热门歌曲", listOf(Color(0xFF2C3552), Color(0xFF151926)), emptyList(), true)
        scope.launch {
            val found = runCatching { sourceEngine.search(artist, 1) }.getOrDefault(emptyList())
            val exact = found.filter { it.artist.contains(artist, ignoreCase = true) }
            sheetData = sheetData?.copy(tracks = if (exact.isNotEmpty()) exact else found, isLoading = false)
        }
    }

    fun openMood(mood: HomeMoodSpec) {
        sheetData = CollectionSheetData(mood.title, mood.subtitle, mood.colors, emptyList(), true)
        scope.launch {
            val seen = mutableSetOf<String>()
            val songs = mood.keywords.map { kw ->
                async { runCatching { sourceEngine.search(kw, 1) }.getOrDefault(emptyList()) }
            }.awaitAll().flatten().filter { seen.add(it.radioKey) }.shuffled().take(36)
            sheetData = sheetData?.copy(tracks = songs, isLoading = false)
        }
    }

    fun runSearch() {
        val kw = query.trim()
        if (kw.isEmpty()) {
            results = emptyList()
            searchError = null
            return
        }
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
        contentPadding = PaddingValues(top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 问候标题栏
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(greeting, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color(0xFFFF2D55), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(5.dp))
                Text("Sonir", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 搜索框
        item(key = "search_bar") {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (it.isBlank()) {
                        results = emptyList()
                        searchError = null
                    }
                },
                placeholder = { Text("搜索歌曲 / 歌手（FLAC 无损 / 320K）", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = ""; results = emptyList(); searchError = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清空", tint = Color.White.copy(alpha = 0.65f))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White.copy(alpha = 0.4f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                    focusedContainerColor = Color(0xFF14161D),
                    unfocusedContainerColor = Color(0xFF14161D)
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        if (query.isNotBlank()) {
            item(key = "search_channels") {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchChannel.entries.forEach { ch ->
                        val selected = ch == channel
                        LiquidGlassCapsule(
                            tint = if (selected) Color(0xFF0A84FF) else null,
                            modifier = Modifier.clickable {
                                channel = ch
                                runSearch()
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
                item(key = "searching") {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            }
            searchError?.let { err ->
                item(key = "search_err") {
                    Text(err, color = Color(0xFFFF9F0A), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
            if (results.isNotEmpty()) {
                item(key = "results_header") {
                    Text(
                        "搜索结果 (${results.size})",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                items(results, key = { "res_${it.id}" }) { track ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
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
                }
            }
        } else {
            // 快捷入口胶囊栏
            item(key = "quick_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        QuickPill("每日推荐", Icons.Rounded.CalendarToday, Color(0xFFFF375F)) { openMix(HOME_MIXES[0]) }
                    }
                    item {
                        QuickPill("热歌榜", Icons.Rounded.LocalFireDepartment, Color(0xFFFF9F0A)) { openChart(HOME_CHARTS[0]) }
                    }
                    item {
                        QuickPill("飙升榜", Icons.Rounded.TrendingUp, Color(0xFFBF5AF2)) { openChart(HOME_CHARTS[2]) }
                    }
                    item {
                        QuickPill("无损精选", Icons.Rounded.GraphicEq, Color(0xFF0A84FF)) { openMix(HOME_MIXES[7]) }
                    }
                    item {
                        QuickPill("新歌速递", Icons.Rounded.AutoAwesome, Color(0xFF30D158)) { openMix(HOME_MIXES[6]) }
                    }
                }
            }

            // 私人漫游主卡片
            item(key = "radio_card") {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable {
                            controller.startRadio()
                            onOpenPlayer()
                        },
                    cornerRadius = 22.dp,
                    tint = Color(0xFFE03A6E)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Radio, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (playerState.roaming) "正在私人漫游" else "猜你喜欢 · 私人漫游",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (playerState.preparingRadio) "正在挑选歌曲…" else "结合你常听的歌手与热门榜，免代理无损直连",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.94f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (playerState.preparingRadio) {
                                CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Icon(
                                    imageVector = if (playerState.roaming && playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 为你精选（8 大场景主题歌单）
            item(key = "mixes_shelf") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "为你精选",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(HOME_MIXES, key = { it.id }) { mix ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { openMix(mix) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(136.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Brush.linearGradient(mix.colors))
                                        .border(0.7.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = mix.title,
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.BottomStart)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(mix.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(mix.subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 热门榜单（4 大实时排行榜卡片，直接预览 Top 3）
            item(key = "charts_shelf") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("热门榜单", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("实时更新", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(HOME_CHARTS, key = { it.id }) { chart ->
                            val songs = chartTracks[chart.id].orEmpty()
                            Column(
                                modifier = Modifier
                                    .width(248.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Brush.linearGradient(chart.colors))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                                    .clickable { openChart(chart) }
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(chart.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                        Text(chart.subtitle, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.92f))
                                            .clickable(enabled = songs.isNotEmpty()) {
                                                songs.firstOrNull()?.let { first ->
                                                    controller.play(first, songs)
                                                    onOpenPlayer()
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "播放榜单", tint = Color.Black, modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (songs.isEmpty()) {
                                    repeat(3) { idx ->
                                        Text("${idx + 1}. 正在加载榜单…", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                                    }
                                } else {
                                    songs.take(3).forEachIndexed { idx, song ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("${idx + 1}", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(song.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(song.artist, color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 热门歌手横滑栏
            item(key = "artists_shelf") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "热门歌手",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(recommendedArtists, key = { it }) { artist ->
                            val cover = artistCovers[artist]
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(74.dp)
                                    .clickable { openArtist(artist) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1E2230))
                                        .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (cover != null) {
                                        AsyncImage(
                                            model = cover,
                                            contentDescription = artist,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(artist.take(1), color = Color.White.copy(alpha = 0.75f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(artist, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 最近播放（横滑）
            if (recent.isNotEmpty()) {
                item(key = "recent_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "最近播放",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recent.take(15), key = { "rec_${it.id}" }) { track ->
                                Column(
                                    modifier = Modifier
                                        .width(116.dp)
                                        .clickable {
                                            controller.play(track, recent)
                                            onOpenPlayer()
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(116.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF1B1E28)),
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
                                    Spacer(Modifier.height(5.dp))
                                    Text(track.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // 风格与场景（双列彩色卡片）
            item(key = "moods_grid") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("风格与场景", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    HOME_MOODS.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { mood ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Brush.linearGradient(mood.colors))
                                        .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                        .clickable { openMood(mood) }
                                        .padding(horizontal = 12.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(mood.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(mood.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        Text(mood.subtitle, color = Color.White.copy(alpha = 0.78f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 热门精选标题 + 换一批
            item(key = "picks_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("热门精选", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF191C26))
                            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                            .clickable(enabled = !loadingPicks) { pickRefreshNonce += 1 }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("换一批", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            if (loadingPicks && hotPicks.isEmpty()) {
                item(key = "picks_loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            } else {
                items(hotPicks, key = { "pick_${it.id}" }) { track ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        TrackListRow(
                            track = track,
                            isActive = playerState.currentTrack?.id == track.id,
                            isCached = library.isCached(track),
                            onClick = {
                                controller.play(track, hotPicks)
                                onOpenPlayer()
                            }
                        )
                    }
                }
            }
        }
    }

    // 歌单 / 榜单 / 歌手 / 风格详情底部弹窗
    sheetData?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { sheetData = null },
            containerColor = Color(0xFF12131A),
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(sheet.colors))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(sheet.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${sheet.subtitle} · ${sheet.tracks.size} 首", color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp)
                    if (sheet.tracks.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White)
                                    .clickable {
                                        controller.play(sheet.tracks.first(), sheet.tracks)
                                        sheetData = null
                                        onOpenPlayer()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("播放全部", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .clickable {
                                        val shuffled = sheet.tracks.shuffled()
                                        controller.play(shuffled.first(), shuffled)
                                        sheetData = null
                                        onOpenPlayer()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("随机播放", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (sheet.isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(sheet.tracks, key = { idx, t -> "${t.id}_$idx" }) { _, t ->
                            TrackListRow(
                                track = t,
                                isActive = playerState.currentTrack?.id == t.id,
                                isCached = library.isCached(t),
                                onClick = {
                                    controller.play(t, sheet.tracks)
                                    sheetData = null
                                    onOpenPlayer()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPill(
    title: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF171A24))
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
    var selectedSection by remember { mutableIntStateOf(0) }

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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF14161D))
                                .border(0.6.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                                .clickable {
                                    pl.tracks.firstOrNull()?.let { first ->
                                        controller.play(first, pl.tracks)
                                        onOpenPlayer()
                                    }
                                }
                                .padding(14.dp),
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
                        text = "默认启用「液态玻璃」表面，与 iOS 端 PureMusic 3.2.0 视觉同步。",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                }
            }
        }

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

/** 轻量无阴影列表项，杜绝高刷新率列表滑动掉帧。 */
@Composable
fun TrackListRow(
    track: Track,
    isActive: Boolean,
    isCached: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(15.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF14161D))
            .border(0.6.dp, Color.White.copy(alpha = 0.10f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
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
