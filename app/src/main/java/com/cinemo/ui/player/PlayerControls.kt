package com.cinemo.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Forward30
import androidx.compose.material.icons.outlined.Forward5
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Replay30
import androidx.compose.material.icons.outlined.Replay5
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil3.compose.AsyncImage
import com.cinemo.R
import com.cinemo.ui.components.Dot
import com.cinemo.ui.components.tvFocusable
import com.cinemo.ui.icons.LucideIcons
import com.cinemo.ui.theme.Accent
import com.cinemo.ui.theme.AppFontFamily
import com.cinemo.ui.theme.AppTypography
import com.cinemo.ui.theme.Dimens
import com.cinemo.ui.theme.CinemoColors
import com.cinemo.ui.theme.HairlineWidth
import com.cinemo.ui.theme.ImdbGold
import com.cinemo.ui.theme.LocalReduceMotion
import com.cinemo.ui.theme.ShapeXS
import com.cinemo.ui.theme.originPopoverReveal
import com.cinemo.ui.theme.tabularNumbers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Formats milliseconds to "MM:SS" or "H:MM:SS" timecode.
 * If forceHours is true or hours > 0, formats as "H:MM:SS" (or "0:MM:SS") to ensure stable character width.
 */
fun formatTimecode(millis: Long, forceHours: Boolean = false): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0 || forceHours) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

/**
 * Top Scrim Gradient (Section 1):
 * Black ~55% at top edge fading to 0 by 30% of screen height.
 */
@Composable
fun PlayerTopGradient(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeInMs else PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut)),
        exit = fadeOut(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeOutMs else PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.35f)
                .background(PlayerTokens.TopScrim)
        )
    }
}

/**
 * Bottom Scrim Gradient (Section 1):
 * Black fading from 0 at ~50% height to ~78% at bottom edge.
 */
@Composable
fun PlayerBottomGradient(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeInMs else PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut)),
        exit = fadeOut(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeOutMs else PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.55f)
                .background(PlayerTokens.BottomScrim)
        )
    }
}

/**
 * Top Header (Section 3.1):
 * Left: 44 dp circle in Video-Overlay Glass, back arrow outline 22 dp.
 * 12 dp gap. Title block: title (15 sp medium), subtitle (12 sp).
 * Right: row of 44 dp circular Video-Overlay Glass buttons (10 dp gap):
 * extra button (group/watch-together), PiP, Cast, Screen Lock.
 * Outline icons only at 20 dp.
 * Motion: 200 ms ease-out (fade in + 8 dp slide down), 180 ms ease-in (fade out + 8 dp slide up).
 */
@Composable
fun PlayerTopBar(
    visible: Boolean,
    isScrubbing: Boolean,
    title: String,
    subtitle: String?,
    isTvSeries: Boolean,
    isLiveStream: Boolean = false,
    seasonNumber: Int?,
    episodeNumber: Int?,
    isEpisodeSelectorOpen: Boolean = false,
    isOfflinePlayback: Boolean = false,
    selectedServer: ServerSourceOption? = null,
    isScreenLocked: Boolean = false,
    onToggleLock: (() -> Unit)? = null,
    onServerClick: () -> Unit = {},
    onToggleEpisodeSelector: () -> Unit = {},
    onAudioSubtitlesClick: () -> Unit = {},
    onCastClick: () -> Unit = {},
    onOverflowClick: () -> Unit = {},
    isPipSupported: Boolean = false,
    onEnterPip: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val reduceMotion = LocalReduceMotion.current
    val scrubAlpha by animateFloatAsState(
        targetValue = if (isScrubbing) 0.04f else 1f,
        animationSpec = if (reduceMotion) snap() else tween(150),
        label = "topBarScrubAlpha"
    )

    val enterTransition = remember(reduceMotion, density) {
        if (reduceMotion) {
            fadeIn(tween(PlayerTokens.ReduceMotionFadeInMs))
        } else {
            val slidePx = with(density) { PlayerTokens.ControlsSlideOffset.roundToPx() }
            slideInVertically(
                initialOffsetY = { -slidePx },
                animationSpec = tween(PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut)
            ) + fadeIn(tween(PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut))
        }
    }

    val exitTransition = remember(reduceMotion, density) {
        if (reduceMotion) {
            fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
        } else {
            val slidePx = with(density) { PlayerTokens.ControlsSlideOffset.roundToPx() }
            slideOutVertically(
                targetOffsetY = { -slidePx },
                animationSpec = tween(PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn)
            ) + fadeOut(tween(PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn))
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = enterTransition,
        exit = exitTransition,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = Dimens.spacing24, vertical = Dimens.spacing12)
                .graphicsLayer { alpha = scrubAlpha },
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Back button (44dp visual glass circle inside 48dp hit target)
            Box(
                modifier = Modifier
                    .size(Dimens.minTouchTarget)
                    .tvFocusable(shape = PlayerTokens.RadiusCircle)
                    .playerPressable(
                        role = Role.Button,
                        onClickLabel = "Back",
                        onClick = onBack
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(PlayerTokens.SizeHeaderButton)
                        .videoOverlayGlass(shape = PlayerTokens.RadiusCircle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(PlayerTokens.IconBackArrow)
                    )
                }
            }

            Spacer(modifier = Modifier.width(Dimens.spacing12))

            // Title block (15 sp medium, 12 sp subtitle)
            Column(
                modifier = Modifier.weight(1f, fill = true)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = PlayerTokens.HeaderTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLiveStream) {
                        Spacer(modifier = Modifier.width(Dimens.spacing8))
                        Box(
                            modifier = Modifier
                                .clip(PlayerTokens.RadiusPill)
                                .background(Accent)
                                .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing2)
                        ) {
                            Text(
                                text = "LIVE",
                                color = Color.White,
                                style = AppTypography.badge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Subtitle: S1 E4 / episode title / server / quality
                val metaParts = mutableListOf<String>()
                if (isTvSeries) {
                    val s = seasonNumber ?: 1
                    val e = episodeNumber ?: 1
                    metaParts.add("S$s E$e")
                }
                if (!subtitle.isNullOrBlank() && !metaParts.contains(subtitle)) {
                    metaParts.add(subtitle)
                }
                selectedServer?.serverName?.let { sName ->
                    if (sName.isNotBlank() && !metaParts.contains(sName)) {
                        metaParts.add(sName)
                    }
                }
                selectedServer?.resolutionLabel?.let { res ->
                    if (res.isNotBlank()) metaParts.add(res)
                }

                val subtitleLine = metaParts.joinToString(" — ")
                if (subtitleLine.isNotBlank()) {
                    Spacer(modifier = Modifier.height(Dimens.spacing2))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = subtitleLine,
                            style = PlayerTokens.HeaderSubtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isOfflinePlayback) {
                            Spacer(modifier = Modifier.width(Dimens.spacing8))
                            Box(
                                modifier = Modifier
                                    .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                                    .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing2)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.DownloadDone,
                                        contentDescription = "Offline playback",
                                        tint = Color.White,
                                        modifier = Modifier.size(Dimens.iconXS)
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.spacing4))
                                    Text(
                                        text = "Offline",
                                        style = PlayerTokens.TooltipLabel,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(Dimens.spacing12))

            // Right: Row of 44dp circular Video-Overlay Glass buttons inside 48dp hit targets
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
            ) {
                if (isPipSupported && onEnterPip != null) {
                    Box(
                        modifier = Modifier
                            .size(Dimens.minTouchTarget)
                            .tvFocusable(shape = PlayerTokens.RadiusCircle)
                            .playerPressable(
                                role = Role.Button,
                                onClickLabel = "Picture in Picture",
                                onClick = onEnterPip
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(PlayerTokens.SizeHeaderButton)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusCircle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_player_pip),
                                contentDescription = "Picture in Picture",
                                tint = Color.White,
                                modifier = Modifier.size(PlayerTokens.IconHeader)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .tvFocusable(shape = PlayerTokens.RadiusCircle)
                        .playerPressable(
                            role = Role.Button,
                            onClickLabel = "Cast and External Playback",
                            onClick = onCastClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(PlayerTokens.SizeHeaderButton)
                            .videoOverlayGlass(shape = PlayerTokens.RadiusCircle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_player_cast),
                            contentDescription = "Cast and External Playback",
                            tint = Color.White,
                            modifier = Modifier.size(PlayerTokens.IconHeader)
                        )
                    }
                }

                if (onToggleLock != null) {
                    Box(
                        modifier = Modifier
                            .size(Dimens.minTouchTarget)
                            .tvFocusable(shape = PlayerTokens.RadiusCircle)
                            .playerPressable(
                                role = Role.Button,
                                onClickLabel = if (isScreenLocked) "Unlock Player" else "Lock Player",
                                onClick = onToggleLock
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(PlayerTokens.SizeHeaderButton)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusCircle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isScreenLocked) R.drawable.ic_player_unlock else R.drawable.ic_player_lock
                                ),
                                contentDescription = if (isScreenLocked) "Unlock Player" else "Lock Player",
                                tint = Color.White,
                                modifier = Modifier.size(PlayerTokens.IconHeader)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modern Format Badges (4K, Dolby Vision, Atmos, HDR).
 */
@Composable
fun PlayerFormatBadges(
    formatInfo: MediaFormatInfo,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (!formatInfo.hasAnyBadge) return
    val reduceMotion = LocalReduceMotion.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeInMs else PlayerTokens.ControlsShowDuration)),
        exit = fadeOut(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeOutMs else PlayerTokens.ControlsHideDuration)),
        modifier = modifier
    ) {
        val badges = remember(formatInfo) {
            val list = mutableListOf<String>()
            formatInfo.resolutionBadge?.let { list.add(it) }
            formatInfo.dynamicRangeBadge?.let { list.add(it) }
            formatInfo.audioBadge?.let { list.add(it) }
            list
        }

        if (badges.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                    .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                badges.forEachIndexed { index, badge ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .height(Dimens.spacing12)
                                .width(HairlineWidth)
                                .background(CinemoColors.HairlineBorder)
                        )
                    }
                    Text(
                        text = badge,
                        style = PlayerTokens.PillText,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Center Playback Cluster (Section 3.2 & 3.3):
 * Horizontally centered at ~43% height.
 * Three elements: Rewind 10s (56 dp glass), Play/Pause (76 dp solid white circle), Forward 10s (56 dp glass).
 * Portrait: Play 68 dp, side buttons 48 dp, gaps 32 dp.
 * Buffering: thin spinner (2.5 dp stroke, 36 dp arc, 1.1s linear), 76 dp faint outer ring. Rewind/forward dim to 40%.
 */
@Composable
fun PlayerCenterCluster(
    visible: Boolean,
    isScrubbing: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    isBuffering: Boolean,
    seekIntervalSeconds: Int,
    isLiveStream: Boolean = false,
    hasPreviousEpisode: Boolean = false,
    hasNextEpisode: Boolean = false,
    onPreviousEpisode: () -> Unit = {},
    onNextEpisode: () -> Unit = {},
    onTogglePlayPause: () -> Unit,
    onSeekRelative: (deltaMs: Long) -> Unit,
    onTryAnotherSource: (() -> Unit)? = null,
    playPauseFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    isP2p: Boolean = false,
    p2pPhaseLabel: String? = null,
    p2pPeers: Int = 0,
    p2pSeeds: Int = 0,
    p2pDownloadSpeed: Long = 0L,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.screenHeightDp > configuration.screenWidthDp
    val isSpinning = isLoading || isBuffering
    val reduceMotion = LocalReduceMotion.current

    val playSize = if (isPortrait) PlayerTokens.SizePlayPausePortrait else PlayerTokens.SizePlayPauseLandscape
    val sideSize = if (isPortrait) PlayerTokens.SizeSeekButtonPortrait else PlayerTokens.SizeSeekButtonLandscape
    val gap = if (isPortrait) 32.dp else 44.dp

    val scrubAlpha by animateFloatAsState(
        targetValue = if (isScrubbing) 0.04f else 1f,
        animationSpec = if (reduceMotion) snap() else tween(150),
        label = "centerScrubAlpha"
    )

    // Delay showing buffering spinner by 300 ms to prevent flashing on sub-second stalls
    var showBufferingSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(isSpinning) {
        if (isSpinning) {
            delay(PlayerTokens.BufferingDelayMs)
            showBufferingSpinner = true
        } else {
            showBufferingSpinner = false
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeInMs else PlayerTokens.ControlsShowDuration)),
        exit = fadeOut(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeOutMs else PlayerTokens.ControlsHideDuration)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .wrapContentSize()
                .graphicsLayer { alpha = scrubAlpha },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                if (!isLiveStream) {
                    // Optional Previous Episode (if TV series)
                    if (hasPreviousEpisode) {
                        Box(
                            modifier = Modifier
                                .size(sideSize)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusCircle)
                                .tvFocusable(shape = PlayerTokens.RadiusCircle)
                                .playerPressable(
                                    enabled = !isSpinning,
                                    role = Role.Button,
                                    onClickLabel = "Previous Episode",
                                    onClick = onPreviousEpisode
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SkipPrevious,
                                contentDescription = "Previous Episode",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Rewind 10 seconds button (56 dp circle, rotates 20 deg on tap)
                    SeekIntervalButton(
                        isForward = false,
                        size = sideSize,
                        intervalSeconds = seekIntervalSeconds,
                        dimmed = isSpinning,
                        onClick = { onSeekRelative(-seekIntervalSeconds * 1000L) }
                    )
                }

                // Play / Pause / Buffering Primary Button
                Box(
                    modifier = Modifier.size(playSize),
                    contentAlignment = Alignment.Center
                ) {
                    // Faint outer ring while buffering (76 dp, white 14%, 1 dp)
                    if (showBufferingSpinner) {
                        Box(
                            modifier = Modifier
                                .size(playSize)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        )
                    }

                    // Solid White Play/Pause Circle (THE ONLY solid white element)
                    Box(
                        modifier = Modifier
                            .size(playSize)
                            .clip(CircleShape)
                            .background(Color.White)
                            .tvFocusable(shape = CircleShape)
                            .then(if (playPauseFocusRequester != null) Modifier.focusRequester(playPauseFocusRequester) else Modifier)
                            .playerPressable(
                                enabled = !showBufferingSpinner,
                                isWhiteElement = true,
                                role = Role.Button,
                                onClickLabel = if (isPlaying) "Pause" else "Play",
                                onClick = onTogglePlayPause
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (showBufferingSpinner) {
                            // Thin spinner: 2.5 dp stroke, 36 dp arc, linear 1.1s rotation
                            BufferingSpinnerArc()
                        } else {
                            // Play/Pause crossfade (160 ms with 90%->100% scale on incoming icon)
                            AnimatedContent(
                                targetState = isPlaying,
                                transitionSpec = {
                                    (fadeIn(tween(PlayerTokens.PlayPauseCrossfadeMs)) + scaleIn(tween(PlayerTokens.PlayPauseCrossfadeMs), initialScale = 0.90f))
                                        .togetherWith(fadeOut(tween(PlayerTokens.PlayPauseCrossfadeMs)))
                                },
                                label = "PlayPauseMorph"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) LucideIcons.Pause else LucideIcons.Play,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = PlayerTokens.LabelDark,
                                    modifier = Modifier.size(PlayerTokens.IconPlayPause)
                                )
                            }
                        }
                    }
                }

                if (!isLiveStream) {
                    // Forward 10 seconds button (56 dp circle, rotates 20 deg on tap)
                    SeekIntervalButton(
                        isForward = true,
                        size = sideSize,
                        intervalSeconds = seekIntervalSeconds,
                        dimmed = isSpinning,
                        onClick = { onSeekRelative(seekIntervalSeconds * 1000L) }
                    )

                    // Optional Next Episode (if TV series)
                    if (hasNextEpisode) {
                        Box(
                            modifier = Modifier
                                .size(sideSize)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusCircle)
                                .tvFocusable(shape = PlayerTokens.RadiusCircle)
                                .playerPressable(
                                    enabled = !isSpinning,
                                    role = Role.Button,
                                    onClickLabel = "Next Episode",
                                    onClick = onNextEpisode
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SkipNext,
                                contentDescription = "Next Episode",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            if (showBufferingSpinner && isP2p) {
                    Spacer(modifier = Modifier.height(16.dp))
                    P2pSwarmTelemetryBadge(
                        phaseLabel = p2pPhaseLabel,
                        peers = p2pPeers,
                        seeds = p2pSeeds,
                        downloadSpeed = p2pDownloadSpeed
                    )
                }
            }
        }
    }
}

/**
 * 20-degree feedback rotation on seek button taps.
 */
@Composable
private fun SeekIntervalButton(
    isForward: Boolean,
    size: androidx.compose.ui.unit.Dp,
    intervalSeconds: Int,
    dimmed: Boolean,
    onClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    val reduceMotion = LocalReduceMotion.current

    val icon = when (intervalSeconds) {
        5 -> if (isForward) Icons.Outlined.Forward5 else Icons.Outlined.Replay5
        30 -> if (isForward) Icons.Outlined.Forward30 else Icons.Outlined.Replay30
        else -> if (isForward) Icons.Outlined.Forward10 else Icons.Outlined.Replay10
    }

    val alpha by animateFloatAsState(
        targetValue = if (dimmed) 0.40f else 1f,
        animationSpec = if (reduceMotion) snap() else tween(PlayerTokens.BufferingFadeMs),
        label = "seekDimmedAlpha"
    )

    val labelText = if (isForward) "Forward $intervalSeconds seconds" else "Rewind $intervalSeconds seconds"
    val shortLabel = if (isForward) "Forward ${intervalSeconds}s" else "Rewind ${intervalSeconds}s"

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha }
            .videoOverlayGlass(shape = PlayerTokens.RadiusCircle)
            .tvFocusable(shape = PlayerTokens.RadiusCircle)
            .playerPressable(
                enabled = !dimmed,
                role = Role.Button,
                onClickLabel = labelText,
                onClick = {
                    if (!reduceMotion) {
                        scope.launch {
                            val targetDeg = if (isForward) PlayerTokens.SeekRotateDegrees else -PlayerTokens.SeekRotateDegrees
                            rotation.animateTo(targetDeg, tween(100, easing = PlayerTokens.EaseOut))
                            rotation.animateTo(0f, tween(100, easing = PlayerTokens.EaseIn))
                        }
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = shortLabel,
            tint = Color.White,
            modifier = Modifier
                .size(PlayerTokens.IconSeekButton)
                .graphicsLayer { rotationZ = rotation.value }
        )
    }
}

/**
 * Thin buffering spinner (2.5 dp stroke, 36 dp arc, 1.1s linear rotation).
 */
@Composable
fun BufferingSpinnerArc(
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val angle = if (reduceMotion) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "bufferingSpinner")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(PlayerTokens.BufferingCycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spinnerAngle"
        )
        anim
    }

    Canvas(modifier = modifier.size(36.dp)) {
        drawArc(
            color = PlayerTokens.LabelDark,
            startAngle = angle,
            sweepAngle = 270f,
            useCenter = false,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Centered 56 dp Video-Overlay Glass Spinner for hidden controls buffering and startup.
 */
@Composable
fun BufferingSpinner(
    isStartup: Boolean = false,
    onTryAnotherSource: (() -> Unit)? = null,
    isP2p: Boolean = false,
    p2pPhaseLabel: String? = null,
    p2pPeers: Int = 0,
    p2pSeeds: Int = 0,
    p2pDownloadSpeed: Long = 0L,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.spacing56)
                .videoOverlayGlass(shape = PlayerTokens.RadiusCircle),
            contentAlignment = Alignment.Center
        ) {
            val angle = if (reduceMotion) {
                0f
            } else {
                val infiniteTransition = rememberInfiniteTransition(label = "glassSpinner")
                val anim by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(PlayerTokens.BufferingCycleMs, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "glassSpinnerAngle"
                )
                anim
            }

            Canvas(modifier = Modifier.size(36.dp)) {
                drawArc(
                    color = Color.White.copy(alpha = 0.90f),
                    startAngle = angle,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        if (isP2p) {
            Spacer(modifier = Modifier.height(Dimens.spacing12))
            P2pSwarmTelemetryBadge(
                phaseLabel = p2pPhaseLabel,
                peers = p2pPeers,
                seeds = p2pSeeds,
                downloadSpeed = p2pDownloadSpeed
            )
        }
    }
}

@Composable
fun P2pSwarmTelemetryBadge(
    phaseLabel: String?,
    peers: Int,
    seeds: Int,
    downloadSpeed: Long,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .widthIn(max = 320.dp)
            .videoOverlayGlass(shape = PlayerTokens.RadiusSmall)
            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing8),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing4)
        ) {
            val phase = phaseLabel ?: "Searching DHT and trackers for peers"
            Text(
                text = phase,
                style = PlayerTokens.RowMeta.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val speedStr = com.cinemo.core.p2p.formatP2pSpeed(downloadSpeed)
            Text(
                text = "$peers peers, $seeds seeds ($speedStr)",
                style = PlayerTokens.RowMeta.copy(fontSize = 11.sp).tabularNumbers(),
                color = CinemoColors.TextWhite72,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compatibility alias for SeekIntervalGlyph.
 */
@Composable
fun SeekIntervalGlyph(
    isForward: Boolean,
    intervalSeconds: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SeekIntervalButton(
        isForward = isForward,
        size = 48.dp,
        intervalSeconds = intervalSeconds,
        dimmed = false,
        onClick = onClick
    )
}

/**
 * Liquid Scrubber / Timeline (Section 3.4).
 * Full width between 24 dp side margins (plus insets).
 * Track: 3 dp (grows to 5 dp when touching).
 * Knob: 12 dp white circle (grows to 16 dp when touching).
 * Touch area: 44 dp tall.
 * Tap jumps, drag scrubs and commits on release.
 */
@Composable
fun PlayerScrubber(
    currentPositionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    isScrubbing: Boolean,
    scrubPositionMs: Long,
    showRemainingTime: Boolean = true,
    onToggleRemainingTime: () -> Unit = {},
    onScrubStart: (positionMs: Long) -> Unit,
    onScrubProgress: (positionMs: Long) -> Unit,
    onScrubEnd: (positionMs: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val effectiveDuration = durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val currentEffectiveDuration by rememberUpdatedState(effectiveDuration)
    val currentOnScrubStart by rememberUpdatedState(onScrubStart)
    val currentOnScrubProgress by rememberUpdatedState(onScrubProgress)
    val currentOnScrubEnd by rememberUpdatedState(onScrubEnd)

    val activeFraction = if (isDragging) dragFraction else (currentPositionMs.toFloat() / effectiveDuration).coerceIn(0f, 1f)
    val displayPositionMs = if (isDragging) (dragFraction * effectiveDuration).toLong() else (if (isScrubbing) scrubPositionMs else currentPositionMs)
    val bufferedFraction = (bufferedPositionMs.toFloat() / effectiveDuration).coerceIn(0f, 1f)

    val reduceMotion = LocalReduceMotion.current
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 4.dp,
        animationSpec = if (reduceMotion) snap() else spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "timelineTrackHeight"
    )
    val knobSize by animateDpAsState(
        targetValue = if (isDragging) Dimens.spacing16 else Dimens.spacing12,
        animationSpec = if (reduceMotion) snap() else spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "timelineKnobSize"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(PlayerTokens.TouchTargetMin),
        contentAlignment = Alignment.CenterStart
    ) {
        var componentWidthPx by remember { mutableFloatStateOf(0f) }
        var bubbleWidthPx by remember { mutableFloatStateOf(0f) }

        // Dynamic Floating Seek Bubble: tracks thumb position horizontally
        AnimatedVisibility(
            visible = isDragging && componentWidthPx > 0f,
            enter = if (reduceMotion) {
                fadeIn(tween(PlayerTokens.ReduceMotionFadeInMs))
            } else {
                fadeIn(tween(PlayerTokens.ScrubBadgeEnterMs)) + scaleIn(
                    initialScale = 0.85f,
                    animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium)
                )
            },
            exit = if (reduceMotion) {
                fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
            } else {
                fadeOut(tween(PlayerTokens.ScrubBadgeExitMs)) + scaleOut(targetScale = 0.85f)
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .graphicsLayer {
                    val halfWidth = if (bubbleWidthPx > 0f) bubbleWidthPx / 2f else 50.dp.toPx()
                    val thumbXPx = activeFraction * componentWidthPx
                    val minX = 0f
                    val maxX = (componentWidthPx - (if (bubbleWidthPx > 0f) bubbleWidthPx else 100.dp.toPx())).coerceAtLeast(minX)
                    translationX = (thumbXPx - halfWidth).coerceIn(minX, maxX)
                    translationY = (-56).dp.toPx()
                }
        ) {
            val deltaMs = displayPositionMs - currentPositionMs
            val deltaSign = if (deltaMs >= 0) "+" else "-"
            val hasHours = effectiveDuration >= 3600_000L
            val deltaFormatted = "$deltaSign${formatTimecode(Math.abs(deltaMs), forceHours = hasHours)}"

            Box(
                modifier = Modifier
                    .onSizeChanged { bubbleWidthPx = it.width.toFloat() }
                    .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                    .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing8)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatTimecode(displayPositionMs, forceHours = hasHours),
                        style = PlayerTokens.ScrubBadgeTime
                    )
                    Text(
                        text = deltaFormatted,
                        style = PlayerTokens.ScrubBadgeOffset
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(PlayerTokens.TouchTargetMin)
                .onSizeChanged { componentWidthPx = it.width.toFloat() }
                .semantics {
                    this.progressBarRangeInfo = ProgressBarRangeInfo(activeFraction, 0f..1f)
                    this.contentDescription = "Playback progress, ${formatTimecode(displayPositionMs)} of ${formatTimecode(effectiveDuration)}"
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true
                        val w = size.width.toFloat()
                        dragFraction = if (w > 0f) (down.position.x / w).coerceIn(0f, 1f) else 0f
                        val dur = currentEffectiveDuration
                        val initialTarget = (dragFraction * dur).toLong()
                        currentOnScrubStart(initialTarget)
                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            val currentW = size.width.toFloat()
                            dragFraction = if (currentW > 0f) (change.position.x / currentW).coerceIn(0f, 1f) else 0f
                            val currentTarget = (dragFraction * currentEffectiveDuration).toLong()
                            currentOnScrubProgress(currentTarget)
                        }

                        isDragging = false
                        val finalTarget = (dragFraction * currentEffectiveDuration).toLong()
                        currentOnScrubEnd(finalTarget)
                    }
                }
        ) {
            val width = size.width
            val centerY = size.height / 2f
            val h = trackHeight.toPx()
            val radius = CornerRadius(h / 2f, h / 2f)

            // Unplayed track (white 18%)
            drawRoundRect(
                color = PlayerTokens.TrackUnplayed,
                topLeft = Offset(0f, centerY - h / 2f),
                size = Size(width, h),
                cornerRadius = radius
            )

            // Buffered range (white 32%)
            if (bufferedFraction > 0f) {
                drawRoundRect(
                    color = PlayerTokens.TrackBuffered,
                    topLeft = Offset(0f, centerY - h / 2f),
                    size = Size(width * bufferedFraction, h),
                    cornerRadius = radius
                )
            }

            // Played range (white 90%)
            val playedWidth = (width * activeFraction).coerceIn(0f, width)
            if (playedWidth > 0f) {
                drawRoundRect(
                    color = PlayerTokens.TrackPlayed,
                    topLeft = Offset(0f, centerY - h / 2f),
                    size = Size(playedWidth, h),
                    cornerRadius = radius
                )
            }

            // Knob: 12 dp white circle (grows to 16 dp)
            val knobR = knobSize.toPx() / 2f
            val knobX = playedWidth.coerceIn(knobR, width - knobR)
            drawCircle(
                color = Color.White,
                radius = knobR,
                center = Offset(knobX, centerY)
            )
        }
    }
}

/**
 * Expandable Action Dock (Section 3.5 & 3.6).
 * Beneath timeline (8 dp gap), 44 dp tall, bare outline icons at 22 dp in 40 dp targets on bottom scrim.
 * Dedicated separate buttons for Audio and Subtitles. Speed & Fit removed (available above timeline).
 * Expander chevron in 32 dp glass circle. Timecode pinned at far right.
 */
@Composable
fun PlayerActionDock(
    isTvSeries: Boolean,
    activeSidePanel: PlayerSidePanelType,
    onOpenEpisodes: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenAudio: () -> Unit = {},
    onOpenSubtitles: () -> Unit = {},
    onOpenAudioSubtitles: (() -> Unit)? = null,
    onOpenQuality: (() -> Unit)? = null,
    selectedQuality: VideoQualityOption? = null,
    onOpenTuning: () -> Unit,
    onOpenPip: (() -> Unit)? = null,
    onOpenCast: (() -> Unit)? = null,
    onOpenExternalPlayer: (() -> Unit)? = null,
    onOpenInfo: (() -> Unit)? = null,
    sleepTimerRemainingSeconds: Int? = null,
    currentPositionMs: Long = 0L,
    durationMs: Long = 0L,
    subtitlesActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var showRemainingTime by remember { mutableStateOf(false) }
    val reduceMotion = LocalReduceMotion.current

    // Chevron rotation 180 degrees via fluid rotational spring
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.80f, stiffness = 420f),
        label = "dockChevronRotate"
    )

    // Timecode format: elapsed / total or elapsed / -remaining
    val effectiveDuration = durationMs.coerceAtLeast(1L)
    val remainingMs = (effectiveDuration - currentPositionMs).coerceAtLeast(0L)
    val hasHours = effectiveDuration >= 3600_000L

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(PlayerTokens.TouchTargetMin),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clipToBounds()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing2)
        ) {
            // 1. Audio Button
            DockBareIcon(
                iconRes = R.drawable.ic_player_audio,
                contentDescription = "Audio Tracks",
                hasDot = activeSidePanel == PlayerSidePanelType.AUDIO,
                onClick = {
                    isExpanded = false
                    if (onOpenAudioSubtitles != null) onOpenAudioSubtitles() else onOpenAudio()
                }
            )

            // 2. Subtitles Button
            DockBareIcon(
                iconRes = R.drawable.ic_player_subtitles,
                contentDescription = "Subtitles",
                hasDot = activeSidePanel == PlayerSidePanelType.SUBTITLES || subtitlesActive,
                onClick = {
                    isExpanded = false
                    if (onOpenAudioSubtitles != null) onOpenAudioSubtitles() else onOpenSubtitles()
                }
            )

            // Video Quality Button
            if (onOpenQuality != null) {
                val (qIcon, _) = resolveQualityIconAndLabel(selectedQuality)
                DockBareIcon(
                    iconRes = qIcon,
                    contentDescription = "Video Quality",
                    hasDot = activeSidePanel == PlayerSidePanelType.VIDEO_QUALITY,
                    onClick = {
                        isExpanded = false
                        onOpenQuality()
                    }
                )
            }

            // 3. Sources ("Stream") Button
            DockBareIcon(
                iconRes = R.drawable.ic_player_sources,
                contentDescription = "Stream Sources",
                hasDot = activeSidePanel == PlayerSidePanelType.SOURCES,
                onClick = {
                    isExpanded = false
                    onOpenSources()
                }
            )

            // 4. Episodes (TV Series only, hidden for movies)
            if (isTvSeries) {
                DockBareIcon(
                    iconRes = R.drawable.ic_player_episodes,
                    contentDescription = "Episodes",
                    hasDot = activeSidePanel == PlayerSidePanelType.EPISODES,
                    onClick = {
                        isExpanded = false
                        onOpenEpisodes()
                    }
                )
            }

            // 5. Settings / Tuning
            DockBareIcon(
                iconRes = R.drawable.ic_player_tuning,
                contentDescription = "Player Settings",
                hasDot = activeSidePanel == PlayerSidePanelType.SETTINGS ||
                        activeSidePanel == PlayerSidePanelType.SLEEP_TIMER,
                onClick = {
                    isExpanded = false
                    onOpenTuning()
                }
            )

            // Expanded items with crisp asymmetric animation
            AnimatedVisibility(
                visible = isExpanded,
                enter = if (reduceMotion) {
                    fadeIn(tween(PlayerTokens.ReduceMotionFadeInMs))
                } else {
                    expandHorizontally(
                        animationSpec = tween(PlayerTokens.DockExpandDurationMs, easing = PlayerTokens.EaseOut)
                    ) + fadeIn(tween(PlayerTokens.DockExpandDurationMs, easing = PlayerTokens.EaseOut))
                },
                exit = if (reduceMotion) {
                    fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
                } else {
                    shrinkHorizontally(
                        animationSpec = tween(PlayerTokens.DockCollapseDurationMs, easing = PlayerTokens.EaseIn)
                    ) + fadeOut(tween(PlayerTokens.DockCollapseDurationMs, easing = PlayerTokens.EaseIn))
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing2)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = Dimens.spacing4)
                            .width(HairlineWidth)
                            .height(Dimens.spacing20)
                            .background(CinemoColors.HairlineBorder)
                    )

                    if (onOpenPip != null) {
                        DockBareIcon(
                            iconRes = R.drawable.ic_player_pip,
                            contentDescription = "Picture in Picture",
                            hasDot = false,
                            onClick = onOpenPip
                        )
                    }

                    if (onOpenExternalPlayer != null) {
                        DockBareIcon(
                            iconRes = R.drawable.ic_player_external,
                            contentDescription = "Open in external player",
                            hasDot = false,
                            onClick = onOpenExternalPlayer
                        )
                    }

                    if (onOpenCast != null) {
                        DockBareIcon(
                            iconRes = R.drawable.ic_player_cast,
                            contentDescription = "Cast to Device",
                            hasDot = false,
                            onClick = onOpenCast
                        )
                    }

                    if (onOpenInfo != null) {
                        DockBareIcon(
                            icon = Icons.Outlined.Info,
                            contentDescription = "Info",
                            hasDot = false,
                            onClick = onOpenInfo
                        )
                    }
                }
            }

            // Expander Chevron inside 32 dp Video-Overlay Glass circle in 48 dp touch target
            Box(
                modifier = Modifier
                    .size(PlayerTokens.TouchTargetMin)
                    .playerPressable(
                        role = Role.Button,
                        onClickLabel = if (isExpanded) "Collapse dock" else "Expand dock",
                        onClick = { isExpanded = !isExpanded }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(PlayerTokens.SizeExpanderCircle)
                        .videoOverlayGlass(shape = PlayerTokens.RadiusCircle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(Dimens.iconM)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(Dimens.spacing8))

        // Pinned Timecode at right end of the dock row (13 sp regular tabular, 48dp touch height)
        Box(
            modifier = Modifier
                .heightIn(min = Dimens.minTouchTarget)
                .playerPressable(
                    role = Role.Button,
                    onClickLabel = "Toggle elapsed / remaining time",
                    onClick = { showRemainingTime = !showRemainingTime }
                ),
            contentAlignment = Alignment.CenterEnd
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = formatTimecode(currentPositionMs, forceHours = hasHours),
                    style = PlayerTokens.Timecode,
                    textAlign = TextAlign.End,
                    maxLines = 1
                )
                Text(
                    text = " / ",
                    style = PlayerTokens.Timecode.copy(color = Color.White.copy(alpha = 0.50f)),
                    maxLines = 1
                )
                Text(
                    text = if (showRemainingTime) "-${formatTimecode(remainingMs, forceHours = hasHours)}" else formatTimecode(effectiveDuration, forceHours = hasHours),
                    style = PlayerTokens.Timecode,
                    textAlign = TextAlign.Start,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Bare Outline Dock Icon (48dp touch target, 22dp outline icon).
 * Shows a 4dp white dot underneath for active states.
 * Long press shows an unclipped Popup tooltip pill for 1.5s.
 */
@Composable
private fun DockBareIcon(
    icon: ImageVector? = null,
    iconRes: Int? = null,
    contentDescription: String,
    hasDot: Boolean = false,
    onClick: () -> Unit
) {
    var showTooltip by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    Box(
        modifier = Modifier
            .size(Dimens.minTouchTarget)
            .semantics {
                this.contentDescription = contentDescription
            }
            .playerPressable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onLongClick = {
                    showTooltip = true
                    scope.launch {
                        delay(1500L)
                        showTooltip = false
                    }
                },
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (iconRes != null) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(PlayerTokens.IconDock)
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(PlayerTokens.IconDock)
                )
            }

            if (hasDot) {
                Spacer(modifier = Modifier.height(Dimens.spacing2))
                Box(
                    modifier = Modifier
                        .size(PlayerTokens.SizeActiveDot)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }

        if (showTooltip) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, with(density) { (-40).dp.roundToPx() }),
                onDismissRequest = { showTooltip = false },
                properties = PopupProperties(focusable = false)
            ) {
                Box(
                    modifier = Modifier
                        .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                        .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing4)
                ) {
                    Text(
                        text = contentDescription,
                        style = PlayerTokens.TooltipLabel,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Modern Bottom Controls (Section 3.4 & 3.5).
 */
@Composable
fun PlayerBottomControls(
    visible: Boolean,
    isScrubbing: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    scrubPositionMs: Long,
    playbackSpeed: Float,
    isTvSeries: Boolean,
    isLiveStream: Boolean = false,
    hasNextEpisode: Boolean,
    mediaTitle: String = "",
    episodeTitle: String? = null,
    seasonNumber: Int? = null,
    episodeNumber: Int? = null,
    serverName: String? = null,
    logoUrl: String? = null,
    genres: List<String> = emptyList(),
    rating: String? = null,
    contentRating: String? = null,
    showRemainingTime: Boolean = true,
    aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    selectedServer: ServerSourceOption? = null,
    selectedQuality: VideoQualityOption? = null,
    availableServers: List<ServerSourceOption> = emptyList(),
    activeSidePanel: PlayerSidePanelType = PlayerSidePanelType.NONE,
    sleepTimerRemainingSeconds: Int? = null,
    onToggleRemainingTime: () -> Unit = {},
    onScrubStart: (positionMs: Long) -> Unit,
    onScrubProgress: (positionMs: Long) -> Unit,
    onScrubEnd: (positionMs: Long) -> Unit,
    onOpenEpisodes: (() -> Unit)? = null,
    onOpenSources: (() -> Unit)? = null,
    onSelectServer: ((ServerSourceOption) -> Unit)? = null,
    onOpenSpeed: () -> Unit,
    onOpenAudioSubtitles: () -> Unit,
    onOpenQuality: (() -> Unit)? = null,
    onOpenAudio: (() -> Unit)? = null,
    onOpenSubtitles: (() -> Unit)? = null,
    onOpenExternalPlayer: (() -> Unit)? = null,
    onEnterPip: (() -> Unit)? = null,
    onOpenCast: (() -> Unit)? = null,
    onCycleAspectRatio: (() -> Unit)? = null,
    onSelectAspectRatio: ((AspectRatioMode) -> Unit)? = null,
    onSelectSpeed: ((Float) -> Unit)? = null,
    onLockScreen: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onNextEpisode: () -> Unit,
    subtitlesActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val reduceMotion = LocalReduceMotion.current

    var isSpeedExpanded by remember { mutableStateOf(false) }
    var isAspectExpanded by remember { mutableStateOf(false) }

    val enterTransition = remember(reduceMotion, density) {
        if (reduceMotion) {
            fadeIn(tween(PlayerTokens.ReduceMotionFadeInMs))
        } else {
            val slidePx = with(density) { PlayerTokens.ControlsSlideOffset.roundToPx() }
            slideInVertically(
                initialOffsetY = { slidePx },
                animationSpec = tween(PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut)
            ) + fadeIn(tween(PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut))
        }
    }

    val exitTransition = remember(reduceMotion, density) {
        if (reduceMotion) {
            fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
        } else {
            val slidePx = with(density) { PlayerTokens.ControlsSlideOffset.roundToPx() }
            slideOutVertically(
                targetOffsetY = { slidePx },
                animationSpec = tween(PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn)
            ) + fadeOut(tween(PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn))
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = enterTransition,
        exit = exitTransition,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = Dimens.spacing24, vertical = Dimens.spacing8)
        ) {
            val bottomScrubAlpha by animateFloatAsState(
                targetValue = if (isScrubbing) 0.04f else 1f,
                animationSpec = if (reduceMotion) snap() else tween(150),
                label = "bottomMetadataScrubAlpha"
            )

            // Top Row above Timeline: Content Logo/Title on LEFT, Quality/Aspect/Speed on RIGHT
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing4, vertical = Dimens.spacing4),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // LEFT: Content Logo / Fallback Title + Content Rating + TMDB Rating + Genres
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = Dimens.spacing12)
                        .graphicsLayer { alpha = bottomScrubAlpha },
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Dimens.spacing4),
                        horizontalAlignment = Alignment.Start
                    ) {
                        if (!logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = logoUrl,
                                contentDescription = mediaTitle,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .heightIn(min = Dimens.spacing24, max = 52.dp)
                                    .widthIn(max = 240.dp),
                                alignment = Alignment.BottomStart
                            )
                        } else if (mediaTitle.isNotBlank()) {
                            Text(
                                text = mediaTitle,
                                style = PlayerTokens.HeaderTitle.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 24.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val hasRating = !rating.isNullOrBlank()
                        val hasContentRating = !contentRating.isNullOrBlank()
                        val topGenres = genres.filter { it.isNotBlank() }.take(2)
                        val hasGenres = topGenres.isNotEmpty()

                        if (hasContentRating || hasRating || hasGenres) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                            ) {
                                if (hasContentRating) {
                                    Box(
                                        modifier = Modifier
                                            .clip(ShapeXS)
                                            .border(HairlineWidth, Color.White.copy(alpha = 0.40f), ShapeXS)
                                            .background(CinemoColors.SurfacePressed)
                                            .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing2)
                                    ) {
                                        Text(
                                            text = contentRating!!,
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = "tnum",
                                                color = Color.White,
                                                shadow = PlayerTokens.VideoTextShadow
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                if (hasRating) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = ImdbGold,
                                            modifier = Modifier.size(Dimens.iconS)
                                        )
                                        Text(
                                            text = rating!!,
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = "tnum",
                                                color = CinemoColors.TextWhite96,
                                                shadow = PlayerTokens.VideoTextShadow
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                if ((hasContentRating || hasRating) && hasGenres) {
                                    Dot()
                                }

                                if (hasGenres) {
                                    Text(
                                        text = topGenres.joinToString(", "),
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Normal,
                                            color = CinemoColors.TextWhite82,
                                            shadow = PlayerTokens.VideoTextShadow
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // RIGHT: Quick Accordion row (Quality, Aspect Ratio & Speed) with 48dp touch wrappers
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    if (onOpenQuality != null) {
                        val (qIcon, qBadge) = resolveQualityIconAndLabel(selectedQuality)
                        Box(
                            modifier = Modifier
                                .heightIn(min = Dimens.minTouchTarget)
                                .playerPressable(
                                    role = Role.Button,
                                    onClickLabel = "Video Quality: $qBadge",
                                    onClick = onOpenQuality
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(Dimens.spacing32)
                                    .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                                    .then(
                                        if (reduceMotion) Modifier
                                        else Modifier.animateContentSize(tween(durationMillis = 200, easing = PlayerTokens.EaseOut))
                                    )
                                    .padding(horizontal = Dimens.spacing12),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        painter = painterResource(id = qIcon),
                                        contentDescription = "Video Quality",
                                        tint = Color.White,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.spacing8))
                                    Text(
                                        text = qBadge,
                                        color = Color.White,
                                        style = PlayerTokens.PillText,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Quick Aspect Ratio Expandable Accordion
                    val aspectLabel = when (aspectRatioMode) {
                        AspectRatioMode.FIT -> "Fit"
                        AspectRatioMode.ZOOM -> "Fill"
                        AspectRatioMode.FIXED_16_9 -> "16:9"
                        AspectRatioMode.STRETCH -> "Stretch"
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = Dimens.minTouchTarget)
                            .then(
                                if (isAspectExpanded) Modifier
                                else Modifier.playerPressable(
                                    role = Role.Button,
                                    onClickLabel = "Aspect Ratio: $aspectLabel",
                                    onClick = {
                                        if (onSelectAspectRatio != null) {
                                            isSpeedExpanded = false
                                            isAspectExpanded = true
                                        } else {
                                            onCycleAspectRatio?.invoke()
                                        }
                                    }
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(Dimens.spacing32)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                                .then(
                                    if (reduceMotion) Modifier
                                    else Modifier.animateContentSize(tween(durationMillis = 200, easing = PlayerTokens.EaseOut))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isAspectExpanded) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = Dimens.spacing4),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(Dimens.spacing24)
                                            .clip(CircleShape)
                                            .playerPressable(role = Role.Button, onClickLabel = "Collapse Aspect Ratio") {
                                                isAspectExpanded = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.AspectRatio,
                                            contentDescription = "Aspect Ratio",
                                            tint = Color.White,
                                            modifier = Modifier.size(Dimens.iconS)
                                        )
                                    }
                                    val modes = listOf(
                                        AspectRatioMode.FIT to "Fit",
                                        AspectRatioMode.ZOOM to "Fill",
                                        AspectRatioMode.FIXED_16_9 to "16:9",
                                        AspectRatioMode.STRETCH to "Stretch"
                                    )
                                    modes.forEach { (mode, label) ->
                                        val isSelected = aspectRatioMode == mode
                                        Box(
                                            modifier = Modifier
                                                .height(Dimens.spacing24)
                                                .clip(PlayerTokens.RadiusPill)
                                                .background(if (isSelected) Color.White else Color.Transparent)
                                                .playerPressable(
                                                    isWhiteElement = isSelected,
                                                    role = Role.Button,
                                                    onClickLabel = label
                                                ) {
                                                    onSelectAspectRatio?.invoke(mode) ?: onCycleAspectRatio?.invoke()
                                                    isAspectExpanded = false
                                                }
                                                .padding(horizontal = Dimens.spacing8),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSelected) PlayerTokens.LabelDark else CinemoColors.TextWhite82,
                                                style = PlayerTokens.PillText.copy(
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = Dimens.spacing12)
                                ) {
                                    Icon(
                                        imageVector = LucideIcons.AspectRatio,
                                        contentDescription = "Aspect Ratio",
                                        tint = Color.White,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.spacing8))
                                    Text(
                                        text = aspectLabel,
                                        color = Color.White,
                                        style = PlayerTokens.PillText,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Quick Speed Expandable Accordion
                    val speedLabel = if (playbackSpeed == 1.0f) "Speed" else "${playbackSpeed}x"
                    Box(
                        modifier = Modifier
                            .heightIn(min = Dimens.minTouchTarget)
                            .then(
                                if (isSpeedExpanded) Modifier
                                else Modifier.playerPressable(
                                    role = Role.Button,
                                    onClickLabel = "Speed",
                                    onClick = {
                                        if (onSelectSpeed != null) {
                                            isAspectExpanded = false
                                            isSpeedExpanded = true
                                        } else {
                                            onOpenSpeed()
                                        }
                                    }
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(Dimens.spacing32)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                                .then(
                                    if (reduceMotion) Modifier
                                    else Modifier.animateContentSize(tween(durationMillis = 200, easing = PlayerTokens.EaseOut))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSpeedExpanded) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = Dimens.spacing4),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(Dimens.spacing24)
                                            .clip(CircleShape)
                                            .playerPressable(role = Role.Button, onClickLabel = "Collapse Speed") {
                                                isSpeedExpanded = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.Speed,
                                            contentDescription = "Speed",
                                            tint = Color.White,
                                            modifier = Modifier.size(Dimens.iconS)
                                        )
                                    }
                                    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                    speeds.forEach { spd ->
                                        val isSelected = playbackSpeed == spd
                                        val label = if (spd == 1.0f) "1x" else "${spd}x"
                                        Box(
                                            modifier = Modifier
                                                .height(Dimens.spacing24)
                                                .clip(PlayerTokens.RadiusPill)
                                                .background(if (isSelected) Color.White else Color.Transparent)
                                                .playerPressable(
                                                    isWhiteElement = isSelected,
                                                    role = Role.Button,
                                                    onClickLabel = label
                                                ) {
                                                    onSelectSpeed?.invoke(spd) ?: onOpenSpeed()
                                                    isSpeedExpanded = false
                                                }
                                                .padding(horizontal = Dimens.spacing8),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSelected) PlayerTokens.LabelDark else CinemoColors.TextWhite82,
                                                style = PlayerTokens.PillText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = Dimens.spacing12)
                                ) {
                                    Icon(
                                        imageVector = LucideIcons.Speed,
                                        contentDescription = "Speed",
                                        tint = Color.White,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.spacing4))
                                    Text(
                                        text = speedLabel,
                                        color = Color.White,
                                        style = PlayerTokens.PillText,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimens.spacing4))

            // Timeline / Live Indicator
            if (isLiveStream) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PlayerTokens.TouchTargetMin),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(PlayerTokens.RadiusPill)
                            .background(Accent.copy(alpha = 0.20f))
                            .border(Dimens.StrokeWidth, Accent.copy(alpha = 0.60f), PlayerTokens.RadiusPill)
                            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing4)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(Dimens.spacing8)
                                    .clip(CircleShape)
                                    .background(Accent)
                            )
                            Spacer(modifier = Modifier.width(Dimens.spacing8))
                            Text(
                                text = "LIVE",
                                color = Color.White,
                                style = AppTypography.badge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            } else {
                PlayerScrubber(
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    bufferedPositionMs = bufferedPositionMs,
                    isScrubbing = isScrubbing,
                    scrubPositionMs = scrubPositionMs,
                    showRemainingTime = showRemainingTime,
                    onToggleRemainingTime = onToggleRemainingTime,
                    onScrubStart = onScrubStart,
                    onScrubProgress = onScrubProgress,
                    onScrubEnd = onScrubEnd,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(Dimens.spacing8))

            // Action Dock
            PlayerActionDock(
                isTvSeries = isTvSeries,
                activeSidePanel = activeSidePanel,
                onOpenEpisodes = { onOpenEpisodes?.invoke() },
                onOpenSources = { onOpenSources?.invoke() },
                onOpenQuality = onOpenQuality,
                selectedQuality = selectedQuality,
                onOpenAudio = { onOpenAudio?.invoke() ?: onOpenAudioSubtitles() },
                onOpenSubtitles = { onOpenSubtitles?.invoke() ?: onOpenAudioSubtitles() },
                onOpenTuning = onOpenSettings,
                onOpenPip = onEnterPip,
                onOpenCast = onOpenCast,
                onOpenExternalPlayer = onOpenExternalPlayer,
                sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
                currentPositionMs = currentPositionMs,
                durationMs = durationMs,
                subtitlesActive = subtitlesActive,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Screen Unlock Circle (48dp Video-Overlay Glass circle).
 */
@Composable
fun PlayerUnlockCircle(
    visible: Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    var isUnlockedState by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeInMs else PlayerTokens.ControlsShowDuration)),
        exit = fadeOut(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeOutMs else PlayerTokens.ControlsHideDuration)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(PlayerTokens.SizeLockCircle)
                .videoOverlayGlass(shape = PlayerTokens.RadiusCircle)
                .tvFocusable(shape = PlayerTokens.RadiusCircle)
                .playerPressable(
                    role = Role.Button,
                    onClickLabel = "Unlock Player",
                    onClick = {
                        isUnlockedState = true
                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                        scope.launch {
                            delay(150L)
                            onUnlocked()
                            isUnlockedState = false
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isUnlockedState) LucideIcons.Unlock else LucideIcons.Lock,
                contentDescription = "Unlock",
                tint = Color.White,
                modifier = Modifier.size(PlayerTokens.IconHeader)
            )
        }
    }
}

/**
 * Aspect Ratio & Quality HUD Pill Badge.
 * GPU-only positioning (`graphicsLayer { translationY; scaleX; scaleY; alpha }`),
 * zero layout-thrashing Dp animations, and full `LocalReduceMotion` support.
 */
@Composable
fun PinchAspectBadge(
    label: String?,
    controlsVisible: Boolean = false,
    onDismissed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val reduceMotion = LocalReduceMotion.current
    var currentDisplayLabel by remember { mutableStateOf<String?>(null) }
    val badgeAlpha = remember { Animatable(0.0f) }
    val badgeScale = remember { Animatable(0.92f) }
    val badgeOffsetY = remember { Animatable(-12f) }
    var dismissJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(label, reduceMotion) {
        if (!label.isNullOrBlank()) {
            dismissJob?.cancel()
            val isFirstEnter = currentDisplayLabel == null
            currentDisplayLabel = label

            if (reduceMotion) {
                badgeScale.snapTo(1.0f)
                badgeOffsetY.snapTo(0.0f)
                badgeAlpha.animateTo(1.0f, tween(PlayerTokens.ReduceMotionFadeInMs))
            } else if (isFirstEnter) {
                badgeAlpha.snapTo(0.0f)
                badgeScale.snapTo(0.92f)
                badgeOffsetY.snapTo(-12f)
                launch {
                    badgeAlpha.animateTo(1.0f, tween(140, easing = FastOutSlowInEasing))
                }
                launch {
                    badgeOffsetY.animateTo(
                        targetValue = 0.0f,
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 650f)
                    )
                }
                launch {
                    badgeScale.animateTo(
                        targetValue = 1.0f,
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 650f)
                    )
                }
            } else {
                launch {
                    badgeScale.animateTo(
                        targetValue = 1.04f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 750f)
                    )
                    badgeScale.animateTo(
                        targetValue = 1.0f,
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 650f)
                    )
                }
            }

            val holdDuration = when {
                label.contains("4K", ignoreCase = true) ||
                label.contains("1080", ignoreCase = true) ||
                label.contains("720", ignoreCase = true) ||
                label.contains("HD", ignoreCase = true) ||
                label.contains("Auto", ignoreCase = true) ||
                label.contains("SD", ignoreCase = true) -> 2400L
                else -> PlayerMotionMath.BADGE_DEBOUNCE_HOLD_MS
            }

            dismissJob = launch {
                delay(holdDuration)
                try {
                    if (reduceMotion) {
                        badgeAlpha.animateTo(0.0f, tween(PlayerTokens.ReduceMotionFadeOutMs))
                    } else {
                        launch {
                            badgeScale.animateTo(
                                targetValue = 0.92f,
                                animationSpec = tween(
                                    durationMillis = 180,
                                    easing = PlayerTokens.EaseIn
                                )
                            )
                        }
                        launch {
                            badgeOffsetY.animateTo(
                                targetValue = -6f,
                                animationSpec = tween(
                                    durationMillis = 180,
                                    easing = PlayerTokens.EaseIn
                                )
                            )
                        }
                        badgeAlpha.animateTo(
                            targetValue = 0.0f,
                            animationSpec = tween(
                                durationMillis = 180,
                                easing = PlayerTokens.EaseIn
                            )
                        )
                    }
                } finally {
                    withContext(NonCancellable) {
                        badgeAlpha.snapTo(0.0f)
                        currentDisplayLabel = null
                        onDismissed()
                    }
                }
            }
        } else {
            dismissJob?.cancel()
            if (badgeAlpha.value > 0.01f) {
                try {
                    badgeAlpha.animateTo(
                        targetValue = 0.0f,
                        animationSpec = tween(
                            durationMillis = if (reduceMotion) PlayerTokens.ReduceMotionFadeOutMs else 160,
                            easing = PlayerTokens.EaseIn
                        )
                    )
                } finally {
                    withContext(NonCancellable) {
                        badgeAlpha.snapTo(0.0f)
                        currentDisplayLabel = null
                        onDismissed()
                    }
                }
            } else {
                badgeAlpha.snapTo(0.0f)
                currentDisplayLabel = null
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            dismissJob?.cancel()
        }
    }

    if (badgeAlpha.value > 0.01f && !currentDisplayLabel.isNullOrBlank()) {
        val windowInsets = WindowInsets.displayCutout
        val statusInsets = WindowInsets.statusBars
        val baseTopDp = with(density) {
            maxOf(windowInsets.getTop(density), statusInsets.getTop(density), Dimens.spacing16.roundToPx()).toDp()
        }
        val targetShiftPx = with(density) { (if (controlsVisible) Dimens.spacing56 else 0.dp).toPx() }
        val animatedShiftPx by animateFloatAsState(
            targetValue = targetShiftPx,
            animationSpec = if (reduceMotion) snap() else spring(stiffness = 650f, dampingRatio = 0.76f),
            label = "badgeTopShiftPx"
        )
        val horizontalShiftPx = PlayerMotionMath.calculateBadgeCenterHorizontalShift(
            windowInsets.getLeft(density, androidx.compose.ui.unit.LayoutDirection.Ltr).toFloat(),
            windowInsets.getRight(density, androidx.compose.ui.unit.LayoutDirection.Ltr).toFloat()
        )

        val raw = currentDisplayLabel?.trim() ?: ""
        val rawUpper = raw.uppercase()

        val (badgeIconRes, formattedLabel) = when {
            rawUpper.contains("FIT") -> {
                R.drawable.ic_player_aspect to "Fit to Screen"
            }
            rawUpper.contains("FILL") || rawUpper.contains("ZOOM") -> {
                R.drawable.ic_player_aspect to "Fill Screen"
            }
            rawUpper.contains("16:9") -> {
                R.drawable.ic_player_aspect_styled to "16:9 Widescreen"
            }
            rawUpper.contains("STRETCH") -> {
                R.drawable.ic_player_aspect to "Stretch to Fill"
            }
            rawUpper.contains("4K") || rawUpper.contains("2160") -> {
                R.drawable.ic_quality_4k to raw
            }
            rawUpper.contains("1440") || rawUpper.contains("2K") -> {
                R.drawable.ic_quality_2k to raw
            }
            rawUpper.contains("1080") || rawUpper.contains("FHD") -> {
                R.drawable.ic_quality_fhd to raw
            }
            rawUpper.contains("720") || rawUpper.contains("HD") -> {
                R.drawable.ic_quality_hd to raw
            }
            rawUpper.contains("480") || rawUpper.contains("SD") -> {
                R.drawable.ic_quality_sd to raw
            }
            rawUpper.contains("AUTO") || rawUpper.contains("ADAPTIVE") -> {
                R.drawable.ic_quality_all to raw
            }
            else -> {
                R.drawable.ic_player_aspect to raw
            }
        }

        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = baseTopDp + Dimens.spacing16),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = badgeScale.value
                        scaleY = badgeScale.value
                        translationX = horizontalShiftPx
                        translationY = badgeOffsetY.value.dp.toPx() + animatedShiftPx
                        alpha = badgeAlpha.value
                    }
                    .height(Dimens.chipHeight)
                    .widthIn(max = 320.dp)
                    .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                    .padding(horizontal = Dimens.spacing16),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = formattedLabel,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            (fadeIn(animationSpec = tween(140, easing = FastOutSlowInEasing)) +
                                scaleIn(initialScale = 0.94f, animationSpec = tween(140, easing = FastOutSlowInEasing)))
                                .togetherWith(
                                    fadeOut(animationSpec = tween(100, easing = LinearEasing)) +
                                        scaleOut(targetScale = 0.94f, animationSpec = tween(100, easing = LinearEasing))
                                )
                        }
                    },
                    label = "UnifiedHudBadgeContent"
                ) { textLabel ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                    ) {
                        Icon(
                            painter = painterResource(id = badgeIconRes),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(Dimens.iconS)
                        )
                        Text(
                            text = textLabel,
                            style = PlayerTokens.AspectPillText.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Resume Notice Snackbar restyled with Video-Overlay Glass and white pill action.
 */
@Composable
fun ResumeNoticeSnackbar(
    resumeNotice: String?,
    onStartOver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current

    AnimatedVisibility(
        visible = resumeNotice != null,
        enter = if (reduceMotion) {
            fadeIn(tween(PlayerTokens.ReduceMotionFadeInMs))
        } else {
            fadeIn(tween(PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut)) +
                slideInVertically(tween(PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut)) { it / 2 }
        },
        exit = if (reduceMotion) {
            fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
        } else {
            fadeOut(tween(PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn)) +
                slideOutVertically(tween(PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn)) { it / 2 }
        },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                .padding(start = Dimens.spacing16, end = Dimens.spacing8, top = Dimens.spacing4, bottom = Dimens.spacing4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = resumeNotice ?: "",
                style = PlayerTokens.RowTitle.copy(fontSize = 13.sp).tabularNumbers(),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(Dimens.spacing12))
            Box(
                modifier = Modifier
                    .heightIn(min = Dimens.minTouchTarget)
                    .playerPressable(
                        isWhiteElement = true,
                        role = Role.Button,
                        onClickLabel = "Start Over",
                        onClick = onStartOver
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing4),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Start Over",
                        style = PlayerTokens.PillText,
                        color = PlayerTokens.LabelDark,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * QuickSourceSwitchPopover for quick server switching.
 */
@Composable
fun QuickSourceSwitchPopover(
    visible: Boolean,
    servers: List<ServerSourceOption>,
    selectedServer: ServerSourceOption?,
    onSelectServer: (ServerSourceOption) -> Unit,
    onOpenAllSources: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    var selectedFilter by remember { mutableStateOf("All") }
    val filteredServers = remember(servers, selectedFilter) {
        when (selectedFilter) {
            "4K" -> servers.filter { it.resolutionLabel.contains("4k", ignoreCase = true) || it.resolutionLabel.contains("2160", ignoreCase = true) }
            "1080p" -> servers.filter { it.resolutionLabel.contains("1080", ignoreCase = true) }
            "720p" -> servers.filter { it.resolutionLabel.contains("720", ignoreCase = true) }
            else -> servers
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) {
            fadeIn(tween(PlayerTokens.ReduceMotionFadeInMs))
        } else {
            fadeIn(tween(180, easing = PlayerTokens.EaseOut)) +
                scaleIn(tween(180, easing = PlayerTokens.EaseOut), initialScale = 0.94f)
        },
        exit = if (reduceMotion) {
            fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
        } else {
            fadeOut(tween(130, easing = PlayerTokens.EaseIn)) +
                scaleOut(tween(130, easing = PlayerTokens.EaseIn), targetScale = 0.94f)
        },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .sheetGlass(shape = PlayerTokens.RadiusSheet)
                .padding(Dimens.spacing16)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sources",
                        style = PlayerTokens.RowTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(Dimens.minTouchTarget)
                            .playerPressable(
                                role = Role.Button,
                                onClickLabel = "Close",
                                onClick = onDismiss
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(Dimens.spacing32)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusCircle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(Dimens.iconS)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Dimens.spacing8))

                // Quality Filter Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    listOf("All", "4K", "1080p", "720p").forEach { chip ->
                        val isSelected = selectedFilter == chip
                        Box(
                            modifier = Modifier
                                .heightIn(min = Dimens.minTouchTarget)
                                .playerPressable(
                                    isWhiteElement = isSelected,
                                    role = Role.Button,
                                    onClickLabel = chip,
                                    onClick = { selectedFilter = chip }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(Dimens.spacing32)
                                    .clip(PlayerTokens.RadiusPill)
                                    .background(if (isSelected) Color.White else PlayerTokens.VideoOverlayGlassBase)
                                    .border(HairlineWidth, PlayerTokens.VideoOverlayGlassBorder, PlayerTokens.RadiusPill)
                                    .padding(horizontal = Dimens.spacing12),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = chip,
                                    style = PlayerTokens.PillText,
                                    color = if (isSelected) PlayerTokens.LabelDark else Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Dimens.spacing12))

                // Server list
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
                    filteredServers.take(4).forEach { srv ->
                        val isSelected = srv.id == selectedServer?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.minTouchTarget)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusSmall)
                                .playerPressable(
                                    role = Role.Button,
                                    onClickLabel = srv.serverName,
                                    onClick = { onSelectServer(srv) }
                                )
                                .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = srv.serverName,
                                style = PlayerTokens.RowTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(Dimens.spacing8))
                                Box(
                                    modifier = Modifier
                                        .size(PlayerTokens.SizeCheckCircle)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Selected",
                                        tint = PlayerTokens.LabelDark,
                                        modifier = Modifier.size(PlayerTokens.IconCheck)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
