package com.zukydeveloper.kerbshield.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zukydeveloper.kerbshield.R
import com.zukydeveloper.kerbshield.ui.theme.ParkingAllowedGreen
import com.zukydeveloper.kerbshield.ui.theme.ParkingDeniedRed
import com.zukydeveloper.kerbshield.ui.theme.SignageYellow

/**
 * Tri-state status card. Height and icon size are derived from screen height by the caller
 * (0.35x / 0.12x) to match the iOS layout.
 */
@Composable
fun ParkingStatusCard(
    canPark: Boolean?,
    height: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    val background = when (canPark) {
        true -> ParkingAllowedGreen
        false -> ParkingDeniedRed
        null -> SignageYellow
    }
    val contentColor = if (canPark == null) Color.Black else Color.White
    val icon: ImageVector = when (canPark) {
        true -> Icons.Filled.CheckCircle
        false -> Icons.Filled.Cancel
        null -> Icons.Filled.Warning
    }
    val label = stringResource(
        when (canPark) {
            true -> R.string.status_can_park
            false -> R.string.status_do_not_park
            null -> R.string.status_check_signs
        },
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(15.dp))
            .background(background)
            // One merged node: TalkBack reads the status text once, without the icon.
            .semantics(mergeDescendants = true) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(iconSize),
            )
            Spacer(Modifier.height(8.dp))
            AutoShrinkStatusText(label, contentColor)
        }
    }
}

@Composable
private fun AutoShrinkStatusText(text: String, color: Color) {
    var fontSize by remember(text) { mutableFloatStateOf(48f) }
    Text(
        text = text,
        color = color,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 2,
        onTextLayout = { layout ->
            // Mirrors the iOS minimumScaleFactor of 0.6 (48 * 0.6 = 28.8).
            if (layout.hasVisualOverflow && fontSize > MIN_FONT_SIZE) {
                fontSize = (fontSize * 0.9f).coerceAtLeast(MIN_FONT_SIZE)
            }
        },
    )
}

private const val MIN_FONT_SIZE = 28.8f
