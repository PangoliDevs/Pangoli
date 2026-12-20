package com.pangoli.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pangoli.app.ui.theme.LocalPangoliColors

enum class PangoliTab(val label: String, val icon: ImageVector) {
    CONNECT("Connect", PangoliIcons.Connect),
    VOICE("Voice", PangoliIcons.Voice),
    SETTINGS("Settings", PangoliIcons.Settings)
}

@Composable
fun LiquidGlassBottomBar(
    selectedTab: PangoliTab,
    onSelectTab: (PangoliTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPangoliColors.current
    val dockShape = RoundedCornerShape(30.dp)

    val glassBrush = if (colors.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xD91A1A18),
                Color(0xB80E0E0E)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xEBFFFFFF),
                Color(0xCCF3F3EE)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = dockShape,
                    ambientColor = Color.Black.copy(alpha = 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.16f)
                )
                .clip(dockShape)
                .background(glassBrush)
                .border(
                    width = 1.3.dp,
                    brush = colors.reflectionBorder,
                    shape = dockShape
                )
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PangoliTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val tint by animateColorAsState(
                    targetValue = if (isSelected) colors.onAccent else colors.inkSecondary,
                    label = "tabTint"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) colors.accent else Color.Transparent,
                    label = "tabPill"
                )

                // SVG icon ONLY, no text labels
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(pillBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) { onSelectTab(tab) }
                        .semantics { contentDescription = tab.label },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
