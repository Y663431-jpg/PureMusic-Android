package com.personal.puremusic.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.personal.puremusic.data.LibraryRepository
import com.personal.puremusic.model.PlaybackMode
import com.personal.puremusic.model.PlayerMenuSurface
import com.personal.puremusic.model.PreferredAudioQuality
import com.personal.puremusic.model.SleepTimerOption
import com.personal.puremusic.model.Track
import com.personal.puremusic.service.AudioPlayerController
import com.personal.puremusic.ui.components.LiquidGlassCapsule
import com.personal.puremusic.ui.components.LiquidGlassCard
import com.personal.puremusic.ui.components.LiquidGlassCircle
import com.personal.puremusic.ui.components.LiquidGlassSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    controller: AudioPlayerController,
    library: LibraryRepository,
    onDismiss: () -> Unit
) {
    val state by controller.state.collectAsState()
    val favorites by library.favorites.collectAsState()
    val playlists by library.playlists.collectAsState()
    val cachedTracks by library.cachedTracks.collectAsState()
    val downloadProgress by library.downloadProgress.collectAsState()
    val preferredQuality by library.preferredQuality.collectAsState()
    val menuSurface by library.menuSurface.collectAsState()

    var showingLyrics by remember { mutableStateOf(false) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragSeconds by remember { mutableFloatStateOf(0f) }

    val track = state.currentTrack
    val isFavorite = track != null && favorites.any { it.id == track.id }
    val isCached = track != null && (cachedTracks.any { it.id == track.id } || library.isCached(track))
    val downloadPct = track?.let { downloadProgress[it.id]?.let { p -> (p * 100).toInt() } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 动态专辑封面氛围光背景
        if (track?.normalizedCoverUrl != null) {
            AsyncImage(
                model = track.normalizedCoverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(56.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.42f),
                            Color.Black.copy(alpha = 0.56f),
                            Color.Black.copy(alpha = 0.84f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 26.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 顶部下拉收起条
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onDismiss
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.48f))
                )
            }

            // 错误提示条
            state.errorMessage?.let { err ->
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    cornerRadius = 14.dp,
                    tint = Color(0xFFFF9500)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = Color(0xFFFFD60A),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = err,
                            color = Color.White,
                            fontSize = 12.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 封面 / 实时歌词舞台
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (showingLyrics) {
                    val progress by controller.progress.collectAsState()
                    LyricsStage(
                        lyrics = state.lyrics,
                        activeIndex = progress.currentLyricIndex,
                        isFetching = state.isFetchingLyrics,
                        onSeek = { controller.seekTo(it) },
                        onTapEmpty = { showingLyrics = false }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .aspectRatio(1f)
                            .shadow(28.dp, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF1C1C22))
                            .clickable { showingLyrics = true },
                        contentAlignment = Alignment.Center
                    ) {
                        if (track?.normalizedCoverUrl != null) {
                            AsyncImage(
                                model = track.normalizedCoverUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.4f),
                                modifier = Modifier.size(64.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 歌名 + 歌手 + 收藏 + 更多按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "未在播放",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = track?.artist ?: "Sonir",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (track != null) {
                    IconButton(onClick = { library.toggleFavorite(track) }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "收藏",
                            tint = if (isFavorite) Color(0xFFFFD60A) else Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    LiquidGlassCircle(
                        modifier = Modifier
                            .size(36.dp)
                            .clickable { showOptionsMenu = true }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "更多",
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // 音质胶囊 + 首选音质标签
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassCapsule(
                    modifier = Modifier.clickable { showQualitySheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = state.currentQualityLabel,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "首选 ${preferredQuality.shortTitle}",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 12.sp
                )
            }

            if (state.roaming) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = state.radioReason,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { controller.dislikeCurrentTrack() }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ThumbDownOffAlt,
                            contentDescription = "不喜欢",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("不喜欢", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 进度条（独立订阅 controller.progress，避免每 250ms 重组整个全屏播放器）
            FullPlayerSliderSection(
                controller = controller,
                fallbackDuration = track?.duration ?: 0.0
            )

            Spacer(Modifier.height(10.dp))

            // 主播控按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { controller.previousTrack() }, modifier = Modifier.size(54.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", tint = Color.White, modifier = Modifier.size(38.dp))
                }
                IconButton(onClick = { controller.togglePlayPause() }, modifier = Modifier.size(68.dp)) {
                    if (state.isLoading) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(50.dp)
                        )
                    }
                }
                IconButton(onClick = { controller.nextTrack(userInitiated = true) }, modifier = Modifier.size(54.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = Color.White, modifier = Modifier.size(38.dp))
                }
            }

            Spacer(Modifier.height(12.dp))

            // 底部工具栏（歌词 / 队列）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showingLyrics = !showingLyrics }) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "歌词",
                        tint = if (showingLyrics) Color.White else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = { showQueueSheet = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "播放队列",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // 液态玻璃「更多」浮动菜单（与 iOS 3.1.0 同步）
        AnimatedVisibility(
            visible = showOptionsMenu && track != null,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.94f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.16f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { showOptionsMenu = false }
                    )
            ) {
                if (track != null) {
                    PlayerOptionsMenuPanel(
                        surface = menuSurface,
                        modeTitle = if (state.roaming) "退出私人漫游" else "播放模式 · ${state.playbackMode.title}",
                        modeIcon = when {
                            state.roaming -> Icons.Rounded.Repeat
                            state.playbackMode == PlaybackMode.SINGLE_LOOP -> Icons.Rounded.RepeatOne
                            state.playbackMode == PlaybackMode.SHUFFLE -> Icons.Rounded.Shuffle
                            else -> Icons.Rounded.Repeat
                        },
                        timerTitle = if (state.sleepTimerOption == SleepTimerOption.OFF) "定时关闭" else "定时关闭 · ${state.sleepTimerOption.title}",
                        isCached = isCached,
                        downloadPercent = downloadPct,
                        qualityLabel = state.currentQualityLabel,
                        onDismiss = { showOptionsMenu = false },
                        onToggleMode = {
                            showOptionsMenu = false
                            controller.cyclePlaybackMode()
                        },
                        onTimer = {
                            showOptionsMenu = false
                            showSleepTimerDialog = true
                        },
                        onAddToPlaylist = {
                            showOptionsMenu = false
                            showPlaylistSheet = true
                        },
                        onDownload = {
                            showOptionsMenu = false
                            library.downloadTrack(track)
                        },
                        onCancelDownload = {
                            showOptionsMenu = false
                            library.cancelDownload(track.id)
                        },
                        onQuality = {
                            showOptionsMenu = false
                            showQualitySheet = true
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 22.dp, bottom = 36.dp)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = {}
                            )
                    )
                }
            }
        }
    }

    // 音质切换弹窗
    if (showQualitySheet) {
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            containerColor = Color(0xFF14151A),
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("音质与音源", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(12.dp))
                Text("首选音质偏好", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
                Spacer(Modifier.height(8.dp))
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
                                }
                        ) {
                            Text(
                                text = q.title,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("当前实测可用音质轨", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
                Spacer(Modifier.height(8.dp))
                if (state.availableCandidates.isEmpty()) {
                    Text("当前暂无可切换的其他音质轨道", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                } else {
                    state.availableCandidates.forEach { cand ->
                        val active = cand.id == state.activeCandidateId
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    controller.switchQuality(cand)
                                    showQualitySheet = false
                                },
                            cornerRadius = 14.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${cand.qualityLabel} · ${cand.sourceName}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("${cand.fileExtension.uppercase()} · ${cand.bitrate} kbps", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                                }
                                if (active) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF30D158))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // 播放队列弹窗
    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = Color(0xFF14151A),
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("播放队列 (${state.queue.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(360.dp)) {
                    itemsIndexed(state.queue, key = { idx, t -> "${t.id}_$idx" }) { index, item ->
                        val current = item.id == state.currentTrack?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    controller.playQueueAt(index)
                                    showQueueSheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = if (current) Color(0xFF0A84FF) else Color.White,
                                    fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.artist,
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (current) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color(0xFF0A84FF))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // 添加到歌单弹窗
    if (showPlaylistSheet && track != null) {
        var newName by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showPlaylistSheet = false },
            containerColor = Color(0xFF14151A),
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text("添加到歌单", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("输入新歌单名称") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        val pl = library.createPlaylist(newName)
                        library.addTrackToPlaylist(track, pl.id)
                        showPlaylistSheet = false
                    }) {
                        Text("新建并加入")
                    }
                }
                Spacer(Modifier.height(12.dp))
                playlists.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                library.addTrackToPlaylist(track, pl.id)
                                showPlaylistSheet = false
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("${pl.tracks.size} 首歌曲", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // 定时关闭对话框
    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = { Text("定时关闭") },
            text = {
                Column {
                    SleepTimerOption.entries.forEach { opt ->
                        val selected = opt == state.sleepTimerOption
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    controller.setSleepTimer(opt)
                                    showSleepTimerDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selected) "✓ ${opt.title}" else opt.title,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun PlayerOptionsMenuPanel(
    surface: PlayerMenuSurface,
    modeTitle: String,
    modeIcon: ImageVector,
    timerTitle: String,
    isCached: Boolean,
    downloadPercent: Int?,
    qualityLabel: String,
    onDismiss: () -> Unit,
    onToggleMode: () -> Unit,
    onTimer: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onQuality: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        modifier = modifier.widthIn(min = 236.dp, max = 256.dp),
        shape = RoundedCornerShape(26.dp),
        surface = surface,
        elevation = 20.dp
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "更多",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭菜单",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                color = Color.White.copy(alpha = 0.18f)
            )

            MenuOptionRow(modeTitle, modeIcon, onClick = onToggleMode)
            MenuOptionRow(timerTitle, Icons.Rounded.Bedtime, onClick = onTimer)
            MenuOptionRow("添加到歌单", Icons.AutoMirrored.Rounded.PlaylistAdd, onClick = onAddToPlaylist)
            when {
                isCached -> MenuOptionRow("已缓存", Icons.Rounded.CheckCircle, enabled = false, onClick = {})
                downloadPercent != null -> MenuOptionRow("取消缓存 · $downloadPercent%", Icons.Rounded.DownloadForOffline, onClick = onCancelDownload)
                else -> MenuOptionRow("离线缓存", Icons.Rounded.DownloadForOffline, onClick = onDownload)
            }
            MenuOptionRow(qualityLabel, Icons.Rounded.GraphicEq, onClick = onQuality)
        }
    }
}

@Composable
private fun MenuOptionRow(
    title: String,
    icon: ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (enabled) 0.96f else 0.55f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = Color.White.copy(alpha = if (enabled) 0.98f else 0.55f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LyricsStage(
    lyrics: List<com.personal.puremusic.model.LyricLine>,
    activeIndex: Int,
    isFetching: Boolean,
    onSeek: (Double) -> Unit,
    onTapEmpty: () -> Unit
) {
    if (isFetching && lyrics.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().clickable(onClick = onTapEmpty), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White)
        }
        return
    }
    if (lyrics.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().clickable(onClick = onTapEmpty), contentAlignment = Alignment.Center) {
            Text("暂无滚动歌词，轻点返回封面", color = Color.White.copy(alpha = 0.65f), fontSize = 15.sp)
        }
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex in lyrics.indices) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        itemsIndexed(lyrics, key = { _, line -> line.id }) { idx, line ->
            val active = idx == activeIndex
            Text(
                text = line.text,
                color = Color.White.copy(alpha = if (active) 1f else 0.44f),
                fontSize = if (active) 24.sp else 20.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                lineHeight = 32.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSeek(line.timeSec) }
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun FullPlayerSliderSection(
    controller: AudioPlayerController,
    fallbackDuration: Double
) {
    val progress by controller.progress.collectAsState()
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragSeconds by remember { mutableFloatStateOf(0f) }

    val effectiveDuration = maxOf(progress.durationSec, fallbackDuration, 1.0)
    val displaySec = if (isDraggingSlider) sliderDragSeconds.toDouble() else progress.currentTimeSec

    Slider(
        value = displaySec.toFloat().coerceIn(0f, effectiveDuration.toFloat()),
        onValueChange = {
            isDraggingSlider = true
            sliderDragSeconds = it
        },
        onValueChangeFinished = {
            isDraggingSlider = false
            controller.seekTo(sliderDragSeconds.toDouble())
        },
        valueRange = 0f..effectiveDuration.toFloat(),
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
        ),
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = Track.formatTime(displaySec),
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 11.sp
        )
        Text(
            text = "-${Track.formatTime((effectiveDuration - displaySec).coerceAtLeast(0.0))}",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 11.sp
        )
    }
}
