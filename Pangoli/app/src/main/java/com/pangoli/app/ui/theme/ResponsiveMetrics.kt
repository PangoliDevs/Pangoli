package com.pangoli.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ResponsiveMetrics(
    val horizontalPadding: Dp,
    val cardPadding: Dp,
    val buttonHeight: Dp,
    val wakeCircleSize: Dp,
    val headlineSize: TextUnit,
    val bodySize: TextUnit
)

@Composable
fun rememberResponsiveMetrics(): ResponsiveMetrics {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp <= 360 -> ResponsiveMetrics(
            horizontalPadding = 18.dp,
            cardPadding = 14.dp,
            buttonHeight = 48.dp,
            wakeCircleSize = 168.dp,
            headlineSize = 23.sp,
            bodySize = 13.5.sp
        )
        widthDp >= 600 -> ResponsiveMetrics(
            horizontalPadding = 36.dp,
            cardPadding = 20.dp,
            buttonHeight = 56.dp,
            wakeCircleSize = 216.dp,
            headlineSize = 28.sp,
            bodySize = 15.sp
        )
        else -> ResponsiveMetrics(
            horizontalPadding = 24.dp,
            cardPadding = 16.dp,
            buttonHeight = 52.dp,
            wakeCircleSize = 188.dp,
            headlineSize = 26.sp,
            bodySize = 14.sp
        )
    }
}
