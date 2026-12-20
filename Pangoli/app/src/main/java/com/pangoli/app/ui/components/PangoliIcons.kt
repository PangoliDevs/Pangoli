package com.pangoli.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object PangoliIcons {

    // Custom SVG-path Connect icon: two interlocking geometric links
    val Connect: ImageVector by lazy {
        ImageVector.Builder(
            name = "PangoliConnect",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10.2f, 13.8f)
                arcTo(4.2f, 4.2f, 0f, false, false, 16.1f, 13.8f)
                lineTo(18.8f, 11.1f)
                arcTo(4.2f, 4.2f, 0f, false, false, 12.9f, 5.2f)
                lineTo(11.4f, 6.7f)
            }
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(13.8f, 10.2f)
                arcTo(4.2f, 4.2f, 0f, false, false, 7.9f, 10.2f)
                lineTo(5.2f, 12.9f)
                arcTo(4.2f, 4.2f, 0f, false, false, 11.1f, 18.8f)
                lineTo(12.6f, 17.3f)
            }
        }.build()
    }

    // Custom SVG-path Voice icon: clean acoustic capsule + base arc
    val Voice: ImageVector by lazy {
        ImageVector.Builder(
            name = "PangoliVoice",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                arcTo(3f, 3f, 0f, false, true, 15f, 6.5f)
                verticalLineTo(11.5f)
                arcTo(3f, 3f, 0f, false, true, 9f, 11.5f)
                verticalLineTo(6.5f)
                arcTo(3f, 3f, 0f, false, true, 12f, 3.5f)
                close()
            }
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5.5f, 11.5f)
                arcTo(6.5f, 6.5f, 0f, false, false, 18.5f, 11.5f)
                moveTo(12f, 18f)
                verticalLineTo(21f)
                moveTo(8.8f, 21f)
                horizontalLineTo(15.2f)
            }
        }.build()
    }

    // Custom SVG-path Settings icon: three precision horizontal sliders
    val Settings: ImageVector by lazy {
        ImageVector.Builder(
            name = "PangoliSettings",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(10f)
                moveTo(14f, 7f)
                horizontalLineTo(20f)
                moveTo(12f, 5f)
                arcTo(2f, 2f, 0f, true, true, 11.99f, 5f)
                close()

                moveTo(4f, 12f)
                horizontalLineTo(6f)
                moveTo(10f, 12f)
                horizontalLineTo(20f)
                moveTo(8f, 10f)
                arcTo(2f, 2f, 0f, true, true, 7.99f, 10f)
                close()

                moveTo(4f, 17f)
                horizontalLineTo(14f)
                moveTo(18f, 17f)
                horizontalLineTo(20f)
                moveTo(16f, 15f)
                arcTo(2f, 2f, 0f, true, true, 15.99f, 15f)
                close()
            }
        }.build()
    }

    // Unified Pangoli scale mark (matches PC icon & Android launcher exactly)
    val PangoliScaleMark: ImageVector by lazy {
        ImageVector.Builder(
            name = "PangoliScaleMark",
            defaultWidth = 32.dp,
            defaultHeight = 32.dp,
            viewportWidth = 108f,
            viewportHeight = 108f
        ).apply {
            path(fill = SolidColor(Color(0xFF0B0B0B))) {
                moveTo(24f, 4f)
                lineTo(84f, 4f)
                arcTo(20f, 20f, 0f, false, true, 104f, 24f)
                lineTo(104f, 84f)
                arcTo(20f, 20f, 0f, false, true, 84f, 104f)
                lineTo(24f, 104f)
                arcTo(20f, 20f, 0f, false, true, 4f, 84f)
                lineTo(4f, 24f)
                arcTo(20f, 20f, 0f, false, true, 24f, 4f)
                close()
            }
            path(fill = SolidColor(Color(0xFFF5C400))) {
                moveTo(54f, 22f)
                arcTo(32f, 32f, 0f, true, true, 53.99f, 22f)
                close()
            }
            path(
                fill = null,
                stroke = SolidColor(Color(0xFF0B0B0B)),
                strokeLineWidth = 9f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(72f, 62f)
                arcTo(20f, 20f, 0f, true, true, 65f, 37f)
            }
            path(
                fill = null,
                stroke = SolidColor(Color(0xFF0B0B0B)),
                strokeLineWidth = 6f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(43f, 53f)
                arcTo(11f, 11f, 0f, true, true, 58f, 64f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(54f, 48f)
                arcTo(6f, 6f, 0f, true, true, 53.99f, 48f)
                close()
            }
        }.build()
    }
}
