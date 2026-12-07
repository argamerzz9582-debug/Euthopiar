package com.cinemo.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cinemo.ui.icons.LucideIcons
import com.cinemo.ui.theme.AppTypography
import com.cinemo.ui.theme.Dimens
import com.cinemo.ui.theme.CinemoColors
import com.cinemo.ui.theme.LocalReduceMotion

@Composable
fun NextEpisodeCountdownOverlay(
    visible: Boolean,
    nextEpisodeTitle: String,
    countdownSeconds: Int,
    onPlayNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current

    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) {
            fadeIn(tween(PlayerTokens.ReduceMotionFadeInMs))
        } else {
            fadeIn(tween(PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut)) +
                slideInVertically(tween(PlayerTokens.ControlsShowDuration, easing = PlayerTokens.EaseOut)) { it / 3 }
        },
        exit = if (reduceMotion) {
            fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
        } else {
            fadeOut(tween(PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn)) +
                slideOutVertically(tween(PlayerTokens.ControlsHideDuration, easing = PlayerTokens.EaseIn)) { it / 3 }
        },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .width(320.dp)
                .videoOverlayGlass(PlayerTokens.RadiusMedium)
                .padding(Dimens.spacing16)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Up next in ${countdownSeconds}s",
                        style = PlayerTokens.SheetSubtitle,
                        color = CinemoColors.TextWhite72,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .size(Dimens.minTouchTarget)
                            .playerPressable(
                                role = Role.Button,
                                onClickLabel = "Cancel countdown",
                                onClick = onCancel
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(Dimens.iconL)
                                .videoOverlayGlass(CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cancel",
                                tint = CinemoColors.TextWhite72,
                                modifier = Modifier.size(Dimens.iconS)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Dimens.spacing4))

                Text(
                    text = nextEpisodeTitle,
                    style = PlayerTokens.RowTitle,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(Dimens.spacing16))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(Dimens.buttonHeight)
                            .clip(CircleShape)
                            .background(Color.White)
                            .playerPressable(
                                isWhiteElement = true,
                                role = Role.Button,
                                onClickLabel = "Play now",
                                onClick = onPlayNow
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = Dimens.spacing8)
                        ) {
                            Icon(
                                imageVector = LucideIcons.Play,
                                contentDescription = null,
                                tint = PlayerTokens.LabelDark,
                                modifier = Modifier.size(Dimens.iconM)
                            )
                            Spacer(modifier = Modifier.width(Dimens.spacing8))
                            Text(
                                text = "Play now",
                                color = PlayerTokens.LabelDark,
                                style = AppTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(Dimens.buttonHeight)
                            .videoOverlayGlass(CircleShape)
                            .playerPressable(
                                role = Role.Button,
                                onClickLabel = "Cancel",
                                onClick = onCancel
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            color = Color.White,
                            style = AppTypography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
