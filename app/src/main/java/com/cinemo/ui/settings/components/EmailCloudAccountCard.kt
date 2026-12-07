package com.cinemo.ui.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.cinemo.data.preferences.PreferencesRepository
import com.cinemo.data.sync.supabase.SupabaseSyncManager
import com.cinemo.data.sync.supabase.SyncStatus
import com.cinemo.ui.components.CinemoGlassDialog
import com.cinemo.ui.components.EmailPasswordAuthDialog
import com.cinemo.ui.components.LocalSnackbarController
import com.cinemo.ui.theme.AppGlassTypography
import com.cinemo.ui.theme.AppTypography
import com.cinemo.ui.theme.Dimens
import com.cinemo.ui.theme.CinemoColors
import com.cinemo.ui.theme.CinemoMotionTokens
import com.cinemo.ui.theme.LocalAmoledMode
import com.cinemo.ui.theme.LocalReduceMotion
import com.cinemo.ui.theme.Motion
import com.cinemo.ui.theme.ShapeL
import com.cinemo.ui.theme.tabularNumbers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@Composable
fun EmailCloudAccountCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbarController = LocalSnackbarController.current
    val scope = rememberCoroutineScope()
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current

    val prefs = remember { PreferencesRepository.getInstance(context) }
    val syncManager = remember { SupabaseSyncManager.getInstance(context) }
    val profileManager = remember(context) { com.cinemo.data.profile.ProfileManager.getInstance(context) }
    val activeProfile by profileManager.activeProfile.collectAsState()
    val equippedBannerKey = activeProfile.equippedPixelBannerKey()

    val session by syncManager.sessionFlow.collectAsState()
    val syncStatus by syncManager.syncStatus.collectAsState()
    val syncErrorMessage by syncManager.syncErrorMessage.collectAsState()
    val lastSyncTs by syncManager.lastSyncTimestamp.collectAsState()

    val syncPlayback by prefs.supabaseSyncPlayback.collectAsState(initial = true)
    val syncWatchlist by prefs.supabaseSyncWatchlist.collectAsState(initial = true)
    val syncPlaylists by prefs.supabaseSyncPlaylists.collectAsState(initial = true)
    val syncSettings by prefs.supabaseSyncSettings.collectAsState(initial = true)

    var isConnecting by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }
    var showDisconnectDialog by remember { mutableStateOf(false) }
    var showEmailAuthDialog by remember { mutableStateOf(false) }
    var emailAuthError by remember { mutableStateOf<String?>(null) }

    // Only run pulse transition while actively syncing and motion is enabled (zero idle GPU work)
    val pulseAlpha = if (syncStatus == SyncStatus.SYNCING && !reduceMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "pulseSync")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0.40f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = Motion.EaseOutQuint),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )
        anim
    } else {
        1f
    }

    // Smooth Animatable rotation that spins only while SYNCING and settles cleanly
    val syncRotation = remember { Animatable(0f) }
    LaunchedEffect(syncStatus, reduceMotion) {
        if (syncStatus == SyncStatus.SYNCING && !reduceMotion) {
            while (isActive) {
                syncRotation.animateTo(
                    targetValue = syncRotation.value + 360f,
                    animationSpec = tween(durationMillis = 900, easing = LinearEasing)
                )
            }
        } else {
            syncRotation.snapTo(0f)
        }
    }

    val surfaceBg = if (isAmoled) {
        CinemoColors.GlassAmoledBase.copy(alpha = 0.92f)
    } else {
        CinemoColors.SurfaceLow.copy(alpha = 0.80f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeL)
            .background(surfaceBg)
            .border(
                width = Dimens.HairlineWidth,
                color = CinemoColors.HairlineBorder,
                shape = ShapeL
            )
    ) {
        if (!equippedBannerKey.isNullOrBlank()) {
            com.cinemo.ui.gifts.PixelArtBannerBackdrop(
                bannerKey = equippedBannerKey,
                topScrimAlpha = 0.40f,
                bottomScrimAlpha = 0.68f,
                horizontalLeftScrimAlpha = 0.56f,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.spacing16)
        ) {
            if (session == null) {
            // Unlinked State: Email sign-in for cloud sync
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(Dimens.spacing48)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CinemoColors.SurfaceSubtle)
                        .border(
                            width = Dimens.HairlineWidth,
                            color = CinemoColors.HairlineBorder,
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Email,
                        contentDescription = null,
                        tint = CinemoColors.TextWhite96,
                        modifier = Modifier.size(Dimens.iconL)
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.spacing12))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Email Cloud Sync",
                        style = AppTypography.titleSmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = CinemoColors.TextWhite96
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing4))
                    Text(
                        text = "Sync continue watching, watchlist, playlists & settings",
                        style = AppGlassTypography.caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.spacing12))

                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .settingsPressable(
                            enabled = !isConnecting,
                            scaleDown = CinemoMotionTokens.PressScaleLarge,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                emailAuthError = null
                                showEmailAuthDialog = true
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(Dimens.chipHeight)
                            .clip(CircleShape)
                            .background(if (isConnecting) Color.White.copy(alpha = 0.70f) else Color.White)
                            .padding(horizontal = Dimens.spacing16),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.iconS),
                                color = CinemoColors.TextDark,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Connect",
                                style = AppGlassTypography.primaryButton.copy(fontSize = 13.sp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        } else {
            // Linked State: Connected email account + granular sync controls
            val currentSession = session!!
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(Dimens.spacing48)
                            .clip(CircleShape)
                            .background(CinemoColors.SurfaceElevated)
                            .border(
                                width = Dimens.HairlineWidth,
                                color = CinemoColors.HairlineBorder,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!currentSession.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(currentSession.avatarUrl)
                                    .crossfade(!reduceMotion)
                                    .build(),
                                contentDescription = currentSession.displayName ?: "User Avatar",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            val initials = (currentSession.displayName ?: currentSession.email ?: "U")
                                .take(1).uppercase()
                            Text(
                                text = initials,
                                style = AppTypography.titleMedium.copy(color = Color.White)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(Dimens.spacing12))

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            Text(
                                text = currentSession.displayName ?: currentSession.email?.substringBefore("@") ?: "Cinemo Account",
                                style = AppTypography.titleSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = CinemoColors.TextWhite96
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                tint = CinemoColors.TextWhite72,
                                modifier = Modifier.size(Dimens.iconS)
                            )
                        }

                        Spacer(modifier = Modifier.height(Dimens.spacing2))

                        Text(
                            text = currentSession.email ?: "Cloud sync active",
                            style = AppGlassTypography.caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing4))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            val pulseColor = when (syncStatus) {
                                SyncStatus.SYNCING -> CinemoColors.Warning
                                SyncStatus.ERROR -> CinemoColors.Error
                                else -> CinemoColors.Success
                            }

                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .graphicsLayer { alpha = pulseAlpha }
                                    .clip(CircleShape)
                                    .background(pulseColor)
                            )

                            val statusText = when (syncStatus) {
                                SyncStatus.SYNCING -> "Syncing library..."
                                SyncStatus.ERROR -> "Sync error — retry"
                                else -> formatRelativeTime(lastSyncTs)
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing2)) {
                                Text(
                                    text = statusText,
                                    style = AppTypography.labelSmall.tabularNumbers().copy(
                                        color = if (syncStatus == SyncStatus.ERROR) CinemoColors.DestructiveText else CinemoColors.TextWhite72
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (syncStatus == SyncStatus.ERROR && !syncErrorMessage.isNullOrBlank()) {
                                    Text(
                                        text = syncErrorMessage.orEmpty(),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        style = AppTypography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            color = CinemoColors.DestructiveText.copy(alpha = 0.85f)
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(Dimens.spacing8))

                    // Actions: Manual Sync Button & Manage Accordion Pill (48dp touch wrappers)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(Dimens.minTouchTarget)
                                .settingsPressable(
                                    enabled = syncStatus != SyncStatus.SYNCING,
                                    scaleDown = CinemoMotionTokens.PressScaleCompact,
                                    onClickLabel = "Sync now",
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        scope.launch {
                                            syncManager.syncAll(forceFull = true)
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(Dimens.chipHeight)
                                    .clip(CircleShape)
                                    .background(CinemoColors.SurfaceSubtle)
                                    .border(
                                        width = Dimens.HairlineWidth,
                                        color = CinemoColors.HairlineBorder,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Sync,
                                    contentDescription = "Sync now",
                                    tint = CinemoColors.TextWhite88,
                                    modifier = Modifier
                                        .size(Dimens.iconM)
                                        .graphicsLayer { rotationZ = syncRotation.value }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .settingsPressable(
                                    scaleDown = CinemoMotionTokens.PressScaleCompact,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isExpanded = !isExpanded
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(Dimens.chipHeight)
                                    .clip(CircleShape)
                                    .background(if (isExpanded) CinemoColors.SurfaceSelected else CinemoColors.SurfaceSubtle)
                                    .border(
                                        width = Dimens.HairlineWidth,
                                        color = if (isExpanded) CinemoColors.HairlineBorderActive else CinemoColors.HairlineBorder,
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = Dimens.spacing12),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                                ) {
                                    Text(
                                        text = if (isExpanded) "Close" else "Manage",
                                        style = AppTypography.labelMedium.copy(color = CinemoColors.TextWhite96),
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = CinemoColors.TextWhite72,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                }
                            }
                        }
                    }
                }

                // Expandable Granular Sync Preferences (hairline-divided, zero nested cards)
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = if (reduceMotion) {
                        fadeIn(snap())
                    } else {
                        expandVertically(spring(dampingRatio = 0.84f, stiffness = 400f)) +
                            fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint))
                    },
                    exit = if (reduceMotion) {
                        fadeOut(snap())
                    } else {
                        shrinkVertically(spring(dampingRatio = 0.90f, stiffness = 460f)) +
                            fadeOut(tween(Motion.DurationExit, easing = Motion.EaseOutQuint))
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Dimens.spacing16)
                    ) {
                        HorizontalDivider(
                            color = CinemoColors.HairlineDividerSubtle,
                            thickness = Dimens.HairlineWidth
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing12))

                        Text(
                            text = "Sync categories",
                            style = AppGlassTypography.sectionLabel
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing8))

                        SyncPreferenceRow(
                            title = "Playback & Progress",
                            subtitle = "Sync continue watching position and watch history",
                            checked = syncPlayback,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncPlayback(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(color = CinemoColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

                        SyncPreferenceRow(
                            title = "Watchlist & Bookmarks",
                            subtitle = "Sync saved titles and custom status across devices",
                            checked = syncWatchlist,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncWatchlist(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(color = CinemoColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

                        SyncPreferenceRow(
                            title = "Playlists & Collections",
                            subtitle = "Sync user-created custom playlists and collections",
                            checked = syncPlaylists,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncPlaylists(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(color = CinemoColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

                        SyncPreferenceRow(
                            title = "Settings & Preferences",
                            subtitle = "Sync subtitle styling, player gestures & theme settings",
                            checked = syncSettings,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncSettings(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(color = CinemoColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

                        Spacer(modifier = Modifier.height(Dimens.spacing8))

                        // Disconnect Button Row (>= 48dp touch target)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .settingsPressable(
                                    scaleDown = CinemoMotionTokens.PressScaleCard,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showDisconnectDialog = true
                                    }
                                )
                                .padding(horizontal = Dimens.spacing4),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = CinemoColors.DestructiveText,
                                modifier = Modifier.size(Dimens.iconM)
                            )
                            Spacer(modifier = Modifier.width(Dimens.spacing12))
                            Text(
                                text = "Disconnect account",
                                style = AppTypography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CinemoColors.DestructiveText
                                )
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showEmailAuthDialog) {
        EmailPasswordAuthDialog(
            isLoading = isConnecting,
            error = emailAuthError,
            onDismiss = { if (!isConnecting) showEmailAuthDialog = false },
            onClearError = { emailAuthError = null },
            onSubmit = { email, password, createAccount ->
                emailAuthError = null
                isConnecting = true
                scope.launch {
                    val result = syncManager.signInWithEmailPassword(email, password, createAccount)
                    isConnecting = false
                    result.onSuccess {
                        showEmailAuthDialog = false
                        snackbarController.show("Email account connected to cloud sync")
                    }.onFailure { error ->
                        emailAuthError = error.message ?: "Email sign-in failed. Please try again."
                    }
                }
            },
        )
    }

    if (showDisconnectDialog) {
        val email = session?.email ?: "this Cinemo account"
        CinemoGlassDialog(
            title = "Cloud Sync Account",
            message = "Signed in as $email.\n\nDisconnecting will stop cloud synchronization across devices. Your local watch history, watchlist, and playlists will remain safely on this device.",
            confirmText = "Disconnect",
            dismissText = "Keep Connected",
            icon = Icons.Outlined.CloudOff,
            onConfirm = {
                showDisconnectDialog = false
                scope.launch {
                    syncManager.signOut()
                    snackbarController.show("Cloud sync account disconnected")
                }
            },
            onDismiss = {
                showDisconnectDialog = false
            }
        )
    }
}

@Composable
private fun SyncPreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .semantics(mergeDescendants = true) { role = Role.Switch }
            .settingsPressable(
                scaleDown = CinemoMotionTokens.PressScaleCard,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(vertical = Dimens.spacing12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = CinemoColors.TextWhite96
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(Dimens.spacing2))
            Text(
                text = subtitle,
                style = AppGlassTypography.caption,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(Dimens.spacing12))

        CustomGlassToggle(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Not synced yet"
    val diffMs = System.currentTimeMillis() - timestampMs
    if (diffMs < 45_000L) return "Synced just now"
    val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    if (mins < 60L) return "Synced ${mins}m ago"
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    if (hours < 24L) return "Synced ${hours}h ago"
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return "Synced ${days}d ago"
}

