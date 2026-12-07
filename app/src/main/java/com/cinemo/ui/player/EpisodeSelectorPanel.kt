package com.cinemo.ui.player

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import com.cinemo.ui.theme.LocalReduceMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.outlined.Close
import com.cinemo.ui.components.AnchoredInWindowGlassPopup
import com.cinemo.ui.components.AppAsyncImage
import com.cinemo.core.model.EpisodeItem
import com.cinemo.data.local.PlaybackHistoryEntity
import com.cinemo.ui.theme.Dimens
import com.cinemo.ui.theme.CinemoColors
import com.cinemo.ui.theme.HairlineWidth
import com.cinemo.ui.theme.ShapeS
import com.cinemo.ui.theme.originPopoverReveal
import com.cinemo.ui.components.tvFocusable

/**
 * Top HUD Trigger Pill for Series Playback ("S1 E3").
 * Compact 36dp visual capsule wrapped in a 48dp accessible hit target.
 */
@Composable
fun EpisodeSelectorPill(
    seasonNumber: Int?,
    episodeNumber: Int?,
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = seasonNumber ?: 1
    val e = episodeNumber ?: 1

    val reduceMotion = LocalReduceMotion.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (isOpen) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(PlayerTokens.DockChevronRotateMs, easing = PlayerTokens.EaseOut),
        label = "chevronRotation"
    )

    Box(
        modifier = modifier
            .heightIn(min = Dimens.minTouchTarget)
            .tvFocusable(shape = PlayerTokens.RadiusPill)
            .playerPressable(
                role = Role.Button,
                onClickLabel = if (isOpen) "Close Episode Selector" else "Open Episode Selector",
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .height(Dimens.chipHeight)
                .videoOverlayGlass(PlayerTokens.RadiusPill)
                .padding(horizontal = Dimens.spacing12),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "S$s E$e",
                    color = Color.White,
                    style = PlayerTokens.PillText,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(Dimens.spacing4))
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = if (isOpen) "Close Episode Selector" else "Open Episode Selector",
                    tint = Color.White,
                    modifier = Modifier
                        .size(Dimens.iconS)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }
        }
    }
}

/**
 * Top HUD Playback Speed Pill ("1x").
 * Compact 36dp visual capsule wrapped in a 48dp accessible hit target.
 */
@Composable
fun TopBarSpeedPill(
    playbackSpeed: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val speedLabel = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x"
    val isCustomSpeed = playbackSpeed != 1.0f

    Box(
        modifier = modifier
            .heightIn(min = Dimens.minTouchTarget)
            .tvFocusable(shape = PlayerTokens.RadiusPill)
            .playerPressable(
                role = Role.Button,
                onClickLabel = "Playback Speed: $speedLabel",
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .height(Dimens.chipHeight)
                .videoOverlayGlass(PlayerTokens.RadiusPill)
                .padding(horizontal = Dimens.spacing12),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isCustomSpeed) {
                    Box(
                        modifier = Modifier
                            .size(PlayerTokens.SizeActiveDot)
                            .clip(PlayerTokens.RadiusCircle)
                            .background(Color.White)
                    )
                    Spacer(modifier = Modifier.width(Dimens.spacing8))
                }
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

/**
 * Dropdown Season and Episode Selector Panel styled with Sheet Glass and 16:9 thumbnails.
 */
@Composable
fun EpisodeSelectorPanel(
    isOpen: Boolean,
    currentSeason: Int?,
    currentEpisode: Int?,
    selectedSeasonInPanel: Int,
    availableSeasons: List<Int>,
    episodes: List<EpisodeItem>,
    playbackMap: Map<Pair<Int, Int>, PlaybackHistoryEntity>,
    isLoading: Boolean,
    onSeasonSelect: (Int) -> Unit,
    onEpisodeSelect: (EpisodeItem) -> Unit,
    onDismiss: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isOpen) return

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current

    BackHandler(enabled = isOpen) {
        onDismiss()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(15f)
    ) {
        // Video dimming scrim (30% black)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PlayerTokens.SidePanelScrim)
                .pointerInput(Unit) {
                    detectTapGestures {
                        onDismiss()
                    }
                }
        )

        AnimatedVisibility(
            visible = isOpen,
            enter = if (reduceMotion) {
                fadeIn(tween(PlayerTokens.ReduceMotionFadeInMs))
            } else {
                fadeIn(animationSpec = tween(PlayerTokens.SidePanelEnterMs, easing = PlayerTokens.EaseOut)) +
                    scaleIn(
                        initialScale = 0.96f,
                        animationSpec = tween(PlayerTokens.SidePanelEnterMs, easing = PlayerTokens.EaseOut)
                    )
            },
            exit = if (reduceMotion) {
                fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
            } else {
                fadeOut(animationSpec = tween(PlayerTokens.SidePanelExitMs, easing = PlayerTokens.EaseIn)) +
                    scaleOut(
                        targetScale = 0.96f,
                        animationSpec = tween(PlayerTokens.SidePanelExitMs, easing = PlayerTokens.EaseIn)
                    )
            },
            modifier = Modifier
                .align(if (isLandscape) Alignment.TopEnd else Alignment.TopCenter)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(
                    top = Dimens.spacing64,
                    start = if (isLandscape) 0.dp else Dimens.spacing16,
                    end = if (isLandscape) Dimens.spacing24 else Dimens.spacing16
                )
        ) {
            val maxHeight = (configuration.screenHeightDp * 0.65f).dp

            Box(
                modifier = Modifier
                    .then(
                        if (isLandscape) {
                            Modifier.width(400.dp)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    )
                    .heightIn(max = maxHeight)
                    .sheetGlass(PlayerTokens.RadiusSheet)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            onInteraction()
                        }
                    }
                    .padding(Dimens.spacing16)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Top: Season Selector Bar with Glass Dropdown
                    val seasonsList = if (availableSeasons.isNotEmpty()) availableSeasons else listOf(1)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = Dimens.spacing12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (seasonsList.size <= 1) {
                            Text(
                                text = "Season ${seasonsList.firstOrNull() ?: 1}",
                                color = Color.White,
                                style = PlayerTokens.SheetHeadline.copy(fontSize = 18.sp, lineHeight = 22.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = Dimens.spacing8)
                            )
                        } else {
                            SeasonGlassDropdown(
                                seasons = seasonsList,
                                selectedSeason = selectedSeasonInPanel,
                                onSeasonSelect = onSeasonSelect,
                                onInteraction = onInteraction,
                                modifier = Modifier.widthIn(min = 140.dp, max = 220.dp)
                            )
                        }

                        // Close button on top-right of panel (48dp touch target)
                        Box(
                            modifier = Modifier
                                .size(PlayerTokens.TouchTargetMin)
                                .tvFocusable(shape = PlayerTokens.RadiusCircle)
                                .playerPressable(
                                    role = Role.Button,
                                    onClickLabel = "Close Episode Selector",
                                    onClick = onDismiss
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(Dimens.chipHeight)
                                    .videoOverlayGlass(shape = PlayerTokens.RadiusCircle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Close",
                                    tint = Color.White,
                                    modifier = Modifier.size(Dimens.iconM)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(Dimens.spacing4))

                    // Episodes Content with cross-fade animation
                    AnimatedContent(
                        targetState = selectedSeasonInPanel,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                            }
                        },
                        label = "episodesListCrossfade",
                        modifier = Modifier.weight(1f, fill = false)
                    ) { targetSeason ->
                        val seasonEpisodes = remember(episodes, targetSeason) {
                            episodes.filter { it.seasonNumber == targetSeason }
                        }

                        if (isLoading && seasonEpisodes.isEmpty()) {
                            EpisodeListSkeleton()
                        } else if (seasonEpisodes.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No episodes available",
                                    color = CinemoColors.TextWhite72,
                                    style = PlayerTokens.SheetSubtitle
                                )
                            }
                        } else {
                            val listState = rememberLazyListState()

                            LaunchedEffect(targetSeason, currentSeason, currentEpisode) {
                                val activeIndex = seasonEpisodes.indexOfFirst {
                                    it.seasonNumber == (currentSeason ?: 1) && it.episodeNumber == (currentEpisode ?: 1)
                                }
                                if (activeIndex >= 0) {
                                    listState.scrollToItem(activeIndex.coerceAtLeast(0))
                                }
                            }

                            LazyColumn(
                                state = listState,
                                verticalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(
                                    items = seasonEpisodes,
                                    key = { it.id.ifBlank { "${it.seasonNumber}_${it.episodeNumber}" } }
                                ) { episodeItem ->
                                    val isNowPlaying = (currentSeason ?: 1) == episodeItem.seasonNumber &&
                                            (currentEpisode ?: 1) == episodeItem.episodeNumber

                                    val historyEntry = playbackMap[episodeItem.seasonNumber to episodeItem.episodeNumber]
                                    val isCompleted = historyEntry?.isCompleted == true
                                    val watchProgress = if (historyEntry != null && historyEntry.durationMs > 0L) {
                                        (historyEntry.currentPositionMs.toFloat() / historyEntry.durationMs.toFloat()).coerceIn(0f, 1f)
                                    } else 0f

                                    EpisodeSelectorRow(
                                        episode = episodeItem,
                                        isNowPlaying = isNowPlaying,
                                        isCompleted = isCompleted,
                                        watchProgress = watchProgress,
                                        onClick = {
                                            if (isNowPlaying) {
                                                onDismiss()
                                            } else {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onEpisodeSelect(episodeItem)
                                            }
                                        },
                                        onScrollInteraction = onInteraction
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

/**
 * Episode row with 16:9 thumbnail (128x72dp), progress bar, and metadata.
 */
@Composable
private fun EpisodeSelectorRow(
    episode: EpisodeItem,
    isNowPlaying: Boolean,
    isCompleted: Boolean,
    watchProgress: Float,
    onClick: () -> Unit,
    onScrollInteraction: () -> Unit
) {
    val rowBg = if (isNowPlaying) Color.White.copy(alpha = 0.08f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 80.dp)
            .clip(PlayerTokens.RadiusSmall)
            .background(rowBg)
            .tvFocusable(shape = PlayerTokens.RadiusSmall)
            .playerPressable(
                role = Role.Button,
                onClickLabel = episode.title.ifBlank { "Episode ${episode.episodeNumber}" }
            ) {
                onScrollInteraction()
                onClick()
            }
            .padding(Dimens.spacing8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: 16:9 Thumbnail (128dp x 72dp, concentric ShapeS 8dp inside 12dp row + 8dp pad)
        Box(
            modifier = Modifier
                .width(128.dp)
                .height(Dimens.spacing72)
                .clip(ShapeS)
                .background(Color.White.copy(alpha = 0.05f))
                .border(
                    width = if (isNowPlaying) Dimens.StrokeWidthEmphasized else HairlineWidth,
                    color = if (isNowPlaying) Color.White else PlayerTokens.StandardGlassBorder,
                    shape = ShapeS
                )
        ) {
            AppAsyncImage(
                model = episode.thumbnail,
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                titleForFallback = "E${episode.episodeNumber}",
                modifier = Modifier.fillMaxSize()
            )

            if (isCompleted) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Dimens.spacing4)
                        .size(PlayerTokens.SizeCheckCircle)
                        .clip(PlayerTokens.RadiusCircle)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Watched",
                        tint = PlayerTokens.LabelDark,
                        modifier = Modifier.size(PlayerTokens.IconCheck)
                    )
                }
            }

            if (!isCompleted && watchProgress > 0.03f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.spacing4)
                        .align(Alignment.BottomStart)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(watchProgress)
                            .fillMaxHeight()
                            .background(Color.White)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(Dimens.spacing12))

        // Right Metadata Column
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Dimens.spacing2),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = episode.title.ifBlank { "Episode ${episode.episodeNumber}" },
                color = Color.White,
                style = PlayerTokens.RowTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(Dimens.spacing2))

            if (isNowPlaying) {
                Text(
                    text = "Now playing",
                    color = CinemoColors.TextWhite96,
                    style = PlayerTokens.RowMeta.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                val dur = episode.duration?.ifBlank { null }
                val metaLine = if (dur != null) "Episode ${episode.episodeNumber} — $dur" else "Episode ${episode.episodeNumber}"
                Text(
                    text = metaLine,
                    color = CinemoColors.TextWhite72,
                    style = PlayerTokens.RowMeta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val epDesc = episode.description
            if (!epDesc.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = epDesc.trim(),
                    color = CinemoColors.TextWhite72,
                    style = PlayerTokens.RowMeta.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Skeleton loading state for episode rows.
 */
@Composable
private fun EpisodeListSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
        repeat(3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(PlayerTokens.RadiusSmall)
                    .background(Color.White.copy(alpha = 0.05f))
                    .padding(Dimens.spacing8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(128.dp)
                        .height(Dimens.spacing64)
                        .clip(ShapeS)
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Spacer(modifier = Modifier.width(Dimens.spacing12))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(14.dp)
                            .clip(ShapeS)
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.4f)
                            .height(12.dp)
                            .clip(ShapeS)
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                }
            }
        }
    }
}

/**
 * Frosted Glass Season Dropdown with 48dp touch targets and origin-aware popover reveal.
 */
@Composable
private fun SeasonGlassDropdown(
    seasons: List<Int>,
    selectedSeason: Int,
    onSeasonSelect: (Int) -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var triggerBounds by remember { mutableStateOf<Rect?>(null) }
    val playerHaze = LocalPlayerHazeState.current
    val density = LocalDensity.current
    val reduceMotion = LocalReduceMotion.current
    val chevronAngle by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(180, easing = PlayerTokens.EaseOut),
        label = "seasonChevronAngle"
    )

    Box(
        modifier = modifier.onGloballyPositioned { triggerBounds = it.boundsInRoot() }
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = Dimens.minTouchTarget)
                .tvFocusable(shape = PlayerTokens.RadiusSmall)
                .playerPressable(
                    role = Role.DropdownList,
                    onClickLabel = "Season selector, currently Season $selectedSeason",
                    onClick = {
                        onInteraction()
                        isExpanded = !isExpanded
                    }
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .height(Dimens.chipHeight)
                    .videoOverlayGlass(shape = PlayerTokens.RadiusSmall)
                    .padding(horizontal = Dimens.spacing12),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Season $selectedSeason",
                        color = Color.White,
                        style = PlayerTokens.PillText.copy(fontSize = 13.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(Dimens.spacing8))
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(Dimens.iconS)
                            .graphicsLayer { rotationZ = chevronAngle }
                    )
                }
            }
        }

        AnchoredInWindowGlassPopup(
            overlayKey = "player_season_dropdown",
            visible = isExpanded,
            triggerBoundsInRoot = triggerBounds,
            alignment = Alignment.TopStart,
            verticalOffsetPx = with(density) { Dimens.spacing48.roundToPx() },
            onDismissRequest = { isExpanded = false }
        ) { inWindowHaze ->
            val resolvedHaze = playerHaze ?: inWindowHaze
            Box(
                modifier = Modifier
                    .originPopoverReveal(visible = true, pivotFractionX = 0f, pivotFractionY = 0f)
                    .widthIn(min = 160.dp, max = 220.dp)
                    .sheetGlass(PlayerTokens.RadiusMedium, hazeStateOverride = resolvedHaze)
                    .padding(Dimens.spacing8)
            ) {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                ) {
                    items(seasons, key = { it }) { seasonNum ->
                        val isSelected = seasonNum == selectedSeason
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.minTouchTarget)
                                .clip(PlayerTokens.RadiusSmall)
                                .background(if (isSelected) CinemoColors.SurfacePressed else Color.Transparent)
                                .tvFocusable(shape = PlayerTokens.RadiusSmall)
                                .playerPressable(
                                    role = Role.Button,
                                    onClickLabel = "Select Season $seasonNum"
                                ) {
                                    onInteraction()
                                    onSeasonSelect(seasonNum)
                                    isExpanded = false
                                }
                                .padding(horizontal = Dimens.spacing12),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Season $seasonNum",
                                color = Color.White,
                                style = PlayerTokens.RowTitle.copy(fontSize = 13.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(Dimens.spacing8))
                                Box(
                                    modifier = Modifier
                                        .size(PlayerTokens.SizeCheckCircle)
                                        .clip(PlayerTokens.RadiusCircle)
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
