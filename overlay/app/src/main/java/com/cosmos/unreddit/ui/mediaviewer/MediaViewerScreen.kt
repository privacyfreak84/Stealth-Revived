package com.cosmos.unreddit.ui.mediaviewer

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cosmos.unreddit.R
import com.cosmos.unreddit.data.model.GalleryMedia
import com.cosmos.unreddit.data.model.Resource
import com.cosmos.unreddit.data.worker.MediaDownloadWorker
import com.cosmos.unreddit.ui.common.compose.ErrorState
import com.cosmos.unreddit.ui.common.compose.LocalLinkActions
import com.cosmos.unreddit.ui.common.compose.stealthApp
import com.cosmos.unreddit.ui.navigation.MediaRequest
import com.cosmos.unreddit.ui.theme.StealthTheme
import com.cosmos.unreddit.util.ExoPlayerHelper
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.PlaybackException
import com.google.android.exoplayer2.PlaybackParameters
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.source.MergingMediaSource
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout
import com.google.android.exoplayer2.ui.StyledPlayerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Full-screen images, galleries and videos with touch-first playback controls. */
@Composable
fun MediaViewerScreen(
    request: MediaRequest?,
    onClose: () -> Unit,
    viewModel: MediaViewerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val links = LocalLinkActions.current

    var controlsVisible by remember { mutableStateOf(true) }
    var videoPlaying by remember { mutableStateOf(false) }
    var playbackSpeed by rememberSaveable { mutableFloatStateOf(1f) }
    var repeatVideo by rememberSaveable { mutableStateOf(true) }
    var fillScreen by rememberSaveable { mutableStateOf(false) }
    var keepScreenAwake by rememberSaveable { mutableStateOf(false) }
    var seekInterval by rememberSaveable { mutableIntStateOf(DEFAULT_SEEK_INTERVAL_SECONDS) }
    var showPlaybackOptions by remember { mutableStateOf(false) }

    LaunchedEffect(request) {
        controlsVisible = true
        videoPlaying = false
        playbackSpeed = 1f
        repeatVideo = true
        fillScreen = false
        keepScreenAwake = false
        seekInterval = DEFAULT_SEEK_INTERVAL_SECONDS
        when (request) {
            is MediaRequest.Gallery -> {
                viewModel.setSelectedPage(
                    request.start.coerceIn(0, (request.items.size - 1).coerceAtLeast(0))
                )
                viewModel.setMedia(request.items)
            }
            is MediaRequest.Link -> viewModel.loadMedia(request.link, request.type)
            null -> onClose()
        }
    }

    val media by viewModel.media.collectAsStateWithLifecycle()
    val mediaRequestHeaders by viewModel.mediaRequestHeaders.collectAsStateWithLifecycle()
    val muted by viewModel.isVideoMuted.collectAsStateWithLifecycle(initialValue = true)
    val helper = remember { ExoPlayerHelper(context) }
    DisposableEffect(helper) { onDispose { helper.release() } }
    val activityWindow = remember(context) { context.findActivityWindow() }
    val wasKeepScreenOn = remember(activityWindow) {
        activityWindow?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
    }
    DisposableEffect(activityWindow) {
        onDispose {
            if (wasKeepScreenOn) {
                activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
    SideEffect {
        if (keepScreenAwake && videoPlaying) {
            activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    BackHandler(onBack = onClose)

    StealthTheme(scheme = context.stealthApp.colorScheme, darkTheme = true) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            when (val state = media) {
                is Resource.Loading -> {
                    ContainedLoadingIndicator(Modifier.align(Alignment.Center).size(72.dp))
                    ViewerCloseButton(
                        Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp),
                        onClose,
                    )
                }

                is Resource.Error -> {
                    ErrorState(
                        Modifier.align(Alignment.Center),
                        message = stringResource(
                            if (state.code == 403 || state.code == 404) {
                                R.string.dialog_media_not_found_body
                            } else {
                                R.string.network_retry_message
                            }
                        ),
                        onRetry = (request as? MediaRequest.Link)?.let { link ->
                            { viewModel.loadMedia(link.link, link.type, true) }
                        },
                    )
                    ViewerCloseButton(
                        Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp),
                        onClose,
                    )
                }

                is Resource.Success -> {
                    val items = state.data
                    if (items.isEmpty()) {
                        ErrorState(
                            Modifier.align(Alignment.Center),
                            message = stringResource(R.string.network_retry_message),
                        )
                    } else {
                        val pager = rememberPagerState(
                            initialPage = viewModel.selectedPage.value.coerceIn(0, items.lastIndex)
                        ) { items.size }

                        LaunchedEffect(pager.currentPage) {
                            viewModel.setSelectedPage(pager.currentPage)
                            videoPlaying = false
                        }
                        LaunchedEffect(
                            controlsVisible,
                            videoPlaying,
                            showPlaybackOptions,
                            pager.currentPage,
                        ) {
                            if (controlsVisible && videoPlaying && !showPlaybackOptions) {
                                delay(CONTROLS_AUTO_HIDE_MS)
                                controlsVisible = false
                            }
                        }

                        HorizontalPager(
                            state = pager,
                            modifier = Modifier.fillMaxSize(),
                            beyondViewportPageCount = 1,
                        ) { page ->
                            val item = items[page]
                            when (item.type) {
                                GalleryMedia.Type.VIDEO -> VideoPage(
                                    item = item,
                                    helper = helper,
                                    requestHeaders = mediaRequestHeaders,
                                    active = page == pager.currentPage,
                                    muted = muted,
                                    playbackSpeed = playbackSpeed,
                                    repeatVideo = repeatVideo,
                                    fillScreen = fillScreen,
                                    seekInterval = seekInterval,
                                    controlsVisible = controlsVisible,
                                    onTap = { controlsVisible = !controlsVisible },
                                    onPlaybackChanged = { playing ->
                                        if (page == pager.currentPage) videoPlaying = playing
                                    },
                                    onMute = { viewModel.setMuted(!muted) },
                                    onOptions = { showPlaybackOptions = true },
                                )

                                else -> ZoomableImage(
                                    url = item.url,
                                    onTap = { controlsVisible = !controlsVisible },
                                )
                            }
                        }

                        val current = items.getOrNull(pager.currentPage)
                        if (controlsVisible && current != null) {
                            ViewerTopBar(
                                index = pager.currentPage,
                                count = items.size,
                                current = current,
                                onClose = onClose,
                                onShare = { links.share(current.url) },
                                onOpen = { links.openBrowser(current.url) },
                            )

                            if (current.type != GalleryMedia.Type.VIDEO) {
                                current.description?.takeIf { it.isNotBlank() }?.let {
                                    ImageCaption(
                                        text = it,
                                        modifier = Modifier.align(Alignment.BottomCenter),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showPlaybackOptions) {
                PlaybackOptionsSheet(
                    playbackSpeed = playbackSpeed,
                    repeatVideo = repeatVideo,
                    fillScreen = fillScreen,
                    keepScreenAwake = keepScreenAwake,
                    seekInterval = seekInterval,
                    onSpeedSelected = { playbackSpeed = it },
                    onRepeatChanged = { repeatVideo = it },
                    onFillScreenChanged = { fillScreen = it },
                    onKeepScreenAwakeChanged = { keepScreenAwake = it },
                    onSeekIntervalChanged = { seekInterval = it },
                    onDismiss = { showPlaybackOptions = false },
                )
            }
        }
    }
}

@Composable
private fun ViewerCloseButton(modifier: Modifier = Modifier, onClose: () -> Unit) {
    Surface(modifier = modifier, color = CONTROL_SURFACE, shape = RoundedCornerShape(50)) {
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, stringResource(R.string.action_close), tint = Color.White)
        }
    }
}

@Composable
private fun ViewerTopBar(
    index: Int,
    count: Int,
    current: GalleryMedia,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit,
) {
    val context = LocalContext.current
    val storagePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) enqueueMediaDownload(context, current)
    }

    Surface(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(
            start = 12.dp,
            end = 12.dp,
            top = 8.dp,
        ),
        color = CONTROL_SURFACE,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, stringResource(R.string.action_close), tint = Color.White)
            }
            if (count > 1) {
                Surface(color = Color.White.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
                    Text(
                        "${index + 1} / $count",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        enqueueMediaDownload(context, current)
                    }
                }
            ) {
                Icon(Icons.Rounded.Download, stringResource(R.string.action_download), tint = Color.White)
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Rounded.Share, stringResource(R.string.menu_share_link), tint = Color.White)
            }
            IconButton(onClick = onOpen) {
                Icon(
                    Icons.AutoMirrored.Rounded.OpenInNew,
                    stringResource(R.string.action_open_in_browser),
                    tint = Color.White,
                )
            }
        }
    }
}

private fun enqueueMediaDownload(context: android.content.Context, current: GalleryMedia) {
    MediaDownloadWorker.enqueueWork(
        context.applicationContext,
        current.url,
        current.type,
        current.sound,
    )
    Toast.makeText(context, R.string.toast_download_started, Toast.LENGTH_SHORT).show()
}

@Composable
private fun ImageCaption(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        color = CONTROL_SURFACE,
        shape = RoundedCornerShape(22.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
        )
    }
}

/**
 * Pinch and double-tap zoomable image. One-finger drags at 1x remain available to the gallery
 * pager; panning only takes over after the image is zoomed.
 */
@Composable
private fun ZoomableImage(url: String, onTap: () -> Unit) {
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }
    var bounds by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(value: Offset, currentScale: Float): Offset {
        val maxX = bounds.width * (currentScale - 1f) / 2f
        val maxY = bounds.height * (currentScale - 1f) / 2f
        return Offset(
            value.x.coerceIn(-maxX, maxX),
            value.y.coerceIn(-maxY, maxY),
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { bounds = it }
            .tapOrDoubleTap(
                Unit,
                onTap = onTap,
                onDoubleTap = { tap ->
                    if (scale > 1f) {
                        scale = 1f
                        offset = Offset.Zero
                    } else {
                        scale = 2.5f
                        offset = clamp(
                            (Offset(bounds.width / 2f, bounds.height / 2f) - tap) * 1.5f,
                            scale,
                        )
                    }
                },
            )
            .pointerInput(url) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers > 1 || scale > 1f) {
                            val newScale = (scale * event.calculateZoom()).coerceIn(1f, 6f)
                            offset = if (newScale == 1f) {
                                Offset.Zero
                            } else {
                                clamp(offset + event.calculatePan(), newScale)
                            }
                            scale = newScale
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
        )
    }
}

/** Video player with buffered progress, seek controls, speed and per-video display options. */
@Composable
private fun VideoPage(
    item: GalleryMedia,
    helper: ExoPlayerHelper,
    requestHeaders: Map<String, String>,
    active: Boolean,
    muted: Boolean,
    playbackSpeed: Float,
    repeatVideo: Boolean,
    fillScreen: Boolean,
    seekInterval: Int,
    controlsVisible: Boolean,
    onTap: () -> Unit,
    onPlaybackChanged: (Boolean) -> Unit,
    onMute: () -> Unit,
    onOptions: () -> Unit,
) {
    val context = LocalContext.current
    val requestProperties = remember(item.url, requestHeaders) {
        val host = item.url.toHttpUrlOrNull()?.host.orEmpty()
        if (host.endsWith("redgifs.com", ignoreCase = true)) {
            mapOf(
                "Referer" to "https://www.redgifs.com/",
                "Origin" to "https://www.redgifs.com",
            ) + requestHeaders
        } else {
            emptyMap()
        }
    }

    val videoItem = remember(item.url) { helper.getMediaItem(item.url) }
    val player = remember(item.url, item.sound, requestProperties) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(helper.defaultMediaSourceFactory)
            .build()
            .apply {
                val videoSource = helper.getMediaSource(videoItem, requestProperties)
                if (item.sound != null) {
                    setMediaSource(MergingMediaSource(videoSource, helper.getMediaSource(item.sound)))
                } else {
                    setMediaSource(videoSource)
                }
            }
    }

    var userWantsPlayback by remember(item.url) { mutableStateOf(true) }
    var isPlaying by remember(item.url) { mutableStateOf(false) }
    var isBuffering by remember(item.url) { mutableStateOf(true) }
    var playbackError by remember(item.url) { mutableStateOf(false) }
    var audioFallbackAttempted by remember(item.url) { mutableStateOf(false) }
    var position by remember(item.url) { mutableLongStateOf(0L) }
    var bufferedPosition by remember(item.url) { mutableLongStateOf(0L) }
    var duration by remember(item.url) { mutableLongStateOf(0L) }
    var scrubbing by remember(item.url) { mutableStateOf<Float?>(null) }
    var skipHint by remember(item.url) { mutableStateOf<Int?>(null) }
    var pageWidth by remember(item.url) { mutableIntStateOf(0) }
    val currentActive by rememberUpdatedState(active)
    val currentOnPlaybackChanged by rememberUpdatedState(onPlaybackChanged)
    val currentPlaybackIntent by rememberUpdatedState(userWantsPlayback)

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                currentOnPlaybackChanged(playing && currentActive)
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                duration = player.duration.takeIf { it > 0L } ?: 0L
            }

            override fun onPlayerError(error: PlaybackException) {
                if (item.sound != null && !audioFallbackAttempted) {
                    audioFallbackAttempted = true
                    player.setMediaSource(helper.getMediaSource(videoItem, requestProperties))
                    player.prepare()
                    player.playWhenReady = currentActive && currentPlaybackIntent
                } else {
                    playbackError = true
                    userWantsPlayback = false
                    isBuffering = false
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(active, userWantsPlayback) {
        if (active && player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }
        player.playWhenReady = active && userWantsPlayback
    }
    LaunchedEffect(muted) {
        player.volume = if (muted) 0f else 1f
    }
    LaunchedEffect(playbackSpeed) {
        player.setPlaybackParameters(PlaybackParameters(playbackSpeed))
    }
    LaunchedEffect(repeatVideo) {
        player.repeatMode = if (repeatVideo) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }
    LaunchedEffect(active, player, scrubbing) {
        while (active) {
            duration = player.duration.takeIf { it > 0L } ?: 0L
            if (scrubbing == null) position = player.currentPosition.coerceAtLeast(0L)
            bufferedPosition = player.bufferedPosition.coerceAtLeast(0L)
            delay(180L)
        }
        if (!active) onPlaybackChanged(false)
    }
    LaunchedEffect(skipHint) {
        if (skipHint != null) {
            delay(700L)
            skipHint = null
        }
    }

    fun skip(byMillis: Long) {
        val end = player.duration.takeIf { it > 0L } ?: return
        player.seekTo((player.currentPosition + byMillis).coerceIn(0L, end))
        position = player.currentPosition
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { pageWidth = it.width }
            .tapOrDoubleTap(
                player,
                onTap = onTap,
                onDoubleTap = { tap ->
                    val forward = tap.x > pageWidth / 2f
                    skip(if (forward) seekInterval * 1_000L else -seekInterval * 1_000L)
                    skipHint = if (forward) seekInterval else -seekInterval
                },
            ),
    ) {
        AndroidView(
            factory = {
                StyledPlayerView(it).apply {
                    useController = false
                    resizeMode = if (fillScreen) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = {
                it.player = player
                it.resizeMode = if (fillScreen) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (active && isBuffering && !playbackError) {
            ContainedLoadingIndicator(Modifier.align(Alignment.Center).size(52.dp))
        }

        AnimatedVisibility(
            visible = active && playbackError,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(color = CONTROL_SURFACE, shape = RoundedCornerShape(24.dp)) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(20.dp),
                ) {
                    Text(
                        stringResource(R.string.media_playback_error),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.media_playback_error_summary),
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(
                        onClick = {
                            playbackError = false
                            audioFallbackAttempted = false
                            userWantsPlayback = true
                            player.seekTo(0L)
                            player.prepare()
                        }
                    ) {
                        Text(stringResource(R.string.media_retry))
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = active && skipHint != null,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(if ((skipHint ?: 0) > 0) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 32.dp),
        ) {
            Surface(shape = RoundedCornerShape(50), color = CONTROL_SURFACE) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(
                        if ((skipHint ?: 0) > 0) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = Color.White,
                    )
                    Text(
                        "${if ((skipHint ?: 0) > 0) "+" else ""}$skipHint s",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }

        if (active && controlsVisible && !playbackError) {
            VideoControlPanel(
                position = position,
                duration = duration,
                bufferedPosition = bufferedPosition,
                muted = muted,
                playbackSpeed = playbackSpeed,
                isPlaying = isPlaying || (userWantsPlayback && isBuffering),
                onMute = onMute,
                onOptions = onOptions,
                onTogglePlayback = {
                    if (player.playbackState == Player.STATE_ENDED) {
                        player.seekToDefaultPosition()
                        userWantsPlayback = true
                    } else {
                        userWantsPlayback = !userWantsPlayback
                    }
                },
                onSkipBackward = { skip(-seekInterval * 1_000L) },
                onSkipForward = { skip(seekInterval * 1_000L) },
                scrubbing = scrubbing,
                onScrubbingChanged = { scrubbing = it },
                onScrubFinished = {
                    scrubbing?.let { value ->
                        if (duration > 0L) player.seekTo((value * duration).toLong())
                    }
                    position = player.currentPosition
                    scrubbing = null
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun VideoControlPanel(
    position: Long,
    duration: Long,
    bufferedPosition: Long,
    muted: Boolean,
    playbackSpeed: Float,
    isPlaying: Boolean,
    onMute: () -> Unit,
    onOptions: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSkipBackward: () -> Unit,
    onSkipForward: () -> Unit,
    scrubbing: Float?,
    onScrubbingChanged: (Float?) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = scrubbing ?: if (duration > 0L) position.toFloat() / duration else 0f
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        color = CONTROL_SURFACE,
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    formatDuration(
                        if (scrubbing != null && duration > 0L) {
                            (scrubbing * duration).toLong()
                        } else {
                            position
                        }
                    ),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (duration > 0L) formatDuration(duration) else "--:--",
                    color = Color.White.copy(alpha = 0.70f),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            val bufferedFraction = if (duration > 0L) {
                (bufferedPosition.toFloat() / duration).coerceIn(0f, 1f)
            } else {
                0f
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(40.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.20f), CircleShape)
                )
                Box(
                    Modifier
                        .fillMaxWidth(bufferedFraction)
                        .padding(start = 10.dp)
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.42f), CircleShape)
                )
                Slider(
                    value = fraction.coerceIn(0f, 1f),
                    onValueChange = { onScrubbingChanged(it) },
                    onValueChangeFinished = onScrubFinished,
                    enabled = duration > 0L,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.Transparent,
                    ),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onSkipBackward) {
                        Icon(Icons.Rounded.FastRewind, stringResource(R.string.media_seek_backward), tint = Color.White)
                    }
                    FilledIconButton(onClick = onTogglePlayback) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
                        )
                    }
                    IconButton(onClick = onSkipForward) {
                        Icon(Icons.Rounded.FastForward, stringResource(R.string.media_seek_forward), tint = Color.White)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onOptions) {
                        Icon(Icons.Rounded.Speed, null, tint = Color.White)
                        Text(
                            formatPlaybackSpeed(playbackSpeed),
                            color = Color.White,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                    IconButton(onClick = onMute) {
                        Icon(
                            if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            stringResource(if (muted) R.string.action_unmute else R.string.action_mute),
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = onOptions) {
                        Icon(Icons.Rounded.MoreVert, stringResource(R.string.media_playback_options), tint = Color.White)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackOptionsSheet(
    playbackSpeed: Float,
    repeatVideo: Boolean,
    fillScreen: Boolean,
    keepScreenAwake: Boolean,
    seekInterval: Int,
    onSpeedSelected: (Float) -> Unit,
    onRepeatChanged: (Boolean) -> Unit,
    onFillScreenChanged: (Boolean) -> Unit,
    onKeepScreenAwakeChanged: (Boolean) -> Unit,
    onSeekIntervalChanged: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.media_playback_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.media_playback_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.media_playback_speed), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    supportedPlaybackSpeeds.forEach { speed ->
                        FilterChip(
                            selected = playbackSpeed == speed,
                            onClick = { onSpeedSelected(speed) },
                            label = { Text(formatPlaybackSpeed(speed)) },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PlaybackSwitchRow(
                title = stringResource(R.string.media_loop_title),
                summary = stringResource(R.string.media_loop_summary),
                checked = repeatVideo,
                onCheckedChange = onRepeatChanged,
            )
            PlaybackSwitchRow(
                title = stringResource(R.string.media_fill_screen_title),
                summary = stringResource(R.string.media_fill_screen_summary),
                checked = fillScreen,
                onCheckedChange = onFillScreenChanged,
            )
            PlaybackSwitchRow(
                title = stringResource(R.string.media_keep_screen_on_title),
                summary = stringResource(R.string.media_keep_screen_on_summary),
                checked = keepScreenAwake,
                onCheckedChange = onKeepScreenAwakeChanged,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.media_seek_interval), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    supportedSeekIntervals.forEach { seconds ->
                        FilterChip(
                            selected = seekInterval == seconds,
                            onClick = { onSeekIntervalChanged(seconds) },
                            label = { Text(stringResource(R.string.media_seek_interval_value, seconds)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun Modifier.tapOrDoubleTap(
    key: Any?,
    onTap: () -> Unit,
    onDoubleTap: (Offset) -> Unit,
): Modifier = pointerInput(key) {
    awaitEachGesture {
        awaitFirstDown()
        val firstUp = waitForUpOrCancellation() ?: return@awaitEachGesture
        firstUp.consume()
        onTap()
        withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitFirstDown() }
            ?: return@awaitEachGesture
        val secondUp = waitForUpOrCancellation() ?: return@awaitEachGesture
        secondUp.consume()
        onTap()
        onDoubleTap(secondUp.position)
    }
}

internal fun formatDuration(millis: Long): String {
    val total = millis.coerceAtLeast(0L) / 1_000L
    val hours = total / 3_600
    val minutes = (total % 3_600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private const val DEFAULT_SEEK_INTERVAL_SECONDS = 10
private const val CONTROLS_AUTO_HIDE_MS = 3_200L
private val CONTROL_SURFACE = Color(0xE61B1D24)

private fun Context.findActivityWindow(): Window? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current.window
        current = current.baseContext
    }
    return null
}
