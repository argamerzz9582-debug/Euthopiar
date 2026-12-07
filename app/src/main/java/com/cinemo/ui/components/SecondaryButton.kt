package com.cinemo.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinemo.data.preferences.GlassStyle
import com.cinemo.ui.theme.AppTypography
import com.cinemo.ui.theme.Dimens
import com.cinemo.ui.theme.CinemoColors
import com.cinemo.ui.theme.CinemoLiquidGlassTokens
import com.cinemo.ui.theme.GlassDefaults
import com.cinemo.ui.theme.LiquidGlassVariant
import com.cinemo.ui.theme.LocalGlassStyle
import com.cinemo.ui.theme.LocalUiBlurEnabled
import com.cinemo.ui.theme.ShapeFull
import com.cinemo.ui.theme.SurfaceMid
import com.cinemo.ui.theme.TextPrimary
import com.cinemo.ui.theme.isLowEndHardware
import com.cinemo.ui.theme.liquidGlassButtonEdgeOverlay
import com.cinemo.ui.theme.pressable
import com.cinemo.ui.theme.appleFrostedEdgeIllumination
import com.cinemo.ui.theme.LocalAmoledMode
import com.cinemo.ui.theme.CinemoGlassTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Secondary Action Button (e.g. "Details", "Add to Watchlist", "Download").
 * Calm SurfaceMid background with hairline outline and 48dp height, or frosted glass when hazeState is provided.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    iconSize: Dp = Dimens.iconM,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
    hazeState: HazeState? = null,
) {
    val context = LocalContext.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val canBlur = hazeState != null && uiBlurEnabled && !isLowEnd && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val backgroundModifier = if (hazeState != null) {
        (if (canBlur) {
            Modifier.hazeEffect(state = hazeState) {
                backgroundColor = CinemoGlassTokens.backdropBaseColor(isAmoled)
                blurRadius = if (isLiquidGlass) {
                    CinemoLiquidGlassTokens.CrystalBlurRadius
                } else {
                    CinemoGlassTokens.AppleFrostBlurRadius
                }
                tints = if (isLiquidGlass) {
                    CinemoLiquidGlassTokens.crystalHazeTints(
                        isAmoled = isAmoled,
                        variant = LiquidGlassVariant.DARK_CRYSTAL
                    )
                } else {
                    GlassDefaults.appleChromeTints(
                        material = CinemoGlassTokens.AppleHazeMaterial.ULTRA_THIN,
                        isAmoled = isAmoled
                    )
                }
                fallbackTint = HazeTint(CinemoGlassTokens.fallbackFill(isAmoled))
                noiseFactor = if (isLiquidGlass) 0f else CinemoGlassTokens.AppleFrostNoiseFactor
            }
        } else {
            Modifier.background(CinemoGlassTokens.fallbackFill(isAmoled), ShapeFull)
        })
            .then(
                if (isLiquidGlass) {
                    Modifier.liquidGlassButtonEdgeOverlay(
                        shape = ShapeFull,
                        isAmoled = isAmoled
                    )
                } else {
                    Modifier.appleFrostedEdgeIllumination(
                        shape = ShapeFull,
                        isAmoled = isAmoled,
                        borderWidth = 0.85.dp,
                        showBodySheen = canBlur,
                        showInnerTopGlow = canBlur
                    )
                }
            )
    } else {
        Modifier
            .background(SurfaceMid)
            .border(Dimens.HairlineWidth, CinemoColors.HairlineBorder, ShapeFull)
    }

    Row(
        modifier = modifier
            .height(Dimens.buttonHeight)
            .defaultMinSize(minWidth = 80.dp)
            .clip(ShapeFull)
            .then(backgroundModifier)
            .pressable(enabled = enabled, onClickLabel = text, onClick = onClick)
            .tvFocusable(shape = ShapeFull)
            .padding(horizontal = Dimens.spacing16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null, // decorative - button label provided by Text
                tint = TextPrimary,
                modifier = Modifier
                    .padding(end = Dimens.spacing8)
                    .size(iconSize)
            )
        }
        Text(
            text = text,
            style = AppTypography.labelLarge.copy(fontSize = fontSize),
            fontWeight = fontWeight,
            color = TextPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
