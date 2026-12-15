package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Cohesive Lucide-inspired 24dp linear vector icon pack (uniform 1.9dp stroke, rounded caps/joins)
 * replacing legacy Material Rounded icons with a sharp, modern agronomic aesthetic.
 */
object AppIcons {

    private inline fun linearIcon(
        name: String,
        strokeWidth: Float = 1.9f,
        crossinline block: ImageVector.Builder.(SolidColor) -> Unit
    ): ImageVector {
        val stroke = SolidColor(Color.Black)
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            block(stroke)
        }.build()
    }

    private fun ImageVector.Builder.strokePath(
        stroke: SolidColor,
        strokeWidth: Float = 1.9f,
        fillAlpha: Float = 0f,
        pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = if (fillAlpha > 0f) stroke else null,
            fillAlpha = fillAlpha,
            stroke = stroke,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = pathBuilder
        )
    }

    val Home: ImageVector by lazy { homeIcon(filled = false) }
    val HomeFilled: ImageVector by lazy { homeIcon(filled = true) }

    private fun homeIcon(filled: Boolean) = linearIcon("Home_$filled") { s ->
        strokePath(s, strokeWidth = if (filled) 2.2f else 1.85f, fillAlpha = if (filled) 0.16f else 0f) {
            moveTo(3f, 10.5f)
            lineTo(12f, 3f)
            lineTo(21f, 10.5f)
            verticalLineTo(20f)
            arcTo(1.5f, 1.5f, 0f, false, true, 19.5f, 21.5f)
            horizontalLineTo(4.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 3f, 20f)
            close()
        }
        strokePath(s, strokeWidth = if (filled) 2.2f else 1.85f) {
            moveTo(9f, 21.5f)
            verticalLineTo(13.5f)
            horizontalLineTo(15f)
            verticalLineTo(21.5f)
        }
    }

    val Camera: ImageVector by lazy { cameraIcon(filled = false) }
    val CameraFilled: ImageVector by lazy { cameraIcon(filled = true) }

    private fun cameraIcon(filled: Boolean) = linearIcon("Camera_$filled") { s ->
        strokePath(s, strokeWidth = if (filled) 2.15f else 1.85f, fillAlpha = if (filled) 0.14f else 0f) {
            moveTo(14.5f, 4f)
            horizontalLineTo(9.5f)
            lineTo(7.5f, 6.5f)
            horizontalLineTo(4f)
            arcTo(2f, 2f, 0f, false, false, 2f, 8.5f)
            verticalLineTo(18.5f)
            arcTo(2f, 2f, 0f, false, false, 4f, 20.5f)
            horizontalLineTo(20f)
            arcTo(2f, 2f, 0f, false, false, 22f, 18.5f)
            verticalLineTo(8.5f)
            arcTo(2f, 2f, 0f, false, false, 20f, 6.5f)
            horizontalLineTo(16.5f)
            close()
        }
        strokePath(s, strokeWidth = if (filled) 2.15f else 1.85f) {
            moveTo(12f, 10f)
            arcTo(3.5f, 3.5f, 0f, true, false, 12f, 17f)
            arcTo(3.5f, 3.5f, 0f, true, false, 12f, 10f)
        }
    }

    val History: ImageVector by lazy { historyIcon(filled = false) }
    val HistoryFilled: ImageVector by lazy { historyIcon(filled = true) }

    private fun historyIcon(filled: Boolean) = linearIcon("History_$filled") { s ->
        strokePath(s, strokeWidth = if (filled) 2.15f else 1.85f) {
            moveTo(3f, 12f)
            arcTo(9f, 9f, 0f, true, false, 6f, 5.3f)
            lineTo(3f, 8f)
        }
        strokePath(s, strokeWidth = if (filled) 2.15f else 1.85f) {
            moveTo(3f, 3.5f)
            verticalLineTo(8f)
            horizontalLineTo(7.5f)
        }
        strokePath(s, strokeWidth = if (filled) 2.15f else 1.85f) {
            moveTo(12f, 7.5f)
            verticalLineTo(12f)
            lineTo(15f, 14f)
        }
    }

    val Farms: ImageVector by lazy { farmsIcon(filled = false) }
    val FarmsFilled: ImageVector by lazy { farmsIcon(filled = true) }

    private fun farmsIcon(filled: Boolean) = linearIcon("Farms_$filled") { s ->
        strokePath(s, strokeWidth = if (filled) 2.15f else 1.85f, fillAlpha = if (filled) 0.14f else 0f) {
            moveTo(3f, 19f)
            lineTo(8.5f, 9.5f)
            lineTo(13f, 16f)
            lineTo(16.5f, 11.5f)
            lineTo(21f, 19f)
            close()
        }
        strokePath(s, strokeWidth = if (filled) 2.15f else 1.85f) {
            moveTo(17.5f, 5.5f)
            arcTo(1.8f, 1.8f, 0f, true, false, 17.5f, 9.1f)
            arcTo(1.8f, 1.8f, 0f, true, false, 17.5f, 5.5f)
        }
    }

    val Sprout: ImageVector by lazy {
        linearIcon("Sprout") { s ->
            strokePath(s) {
                moveTo(12f, 21f)
                verticalLineTo(10f)
            }
            strokePath(s) {
                moveTo(12f, 13f)
                curveTo(12f, 8.5f, 15.8f, 5f, 20f, 5f)
                curveTo(20f, 9.5f, 16.5f, 13f, 12f, 13f)
                close()
            }
            strokePath(s) {
                moveTo(12f, 15.5f)
                curveTo(12f, 11.5f, 8.5f, 8.5f, 4.5f, 8.5f)
                curveTo(4.5f, 12.5f, 8f, 15.5f, 12f, 15.5f)
                close()
            }
        }
    }

    val Leaf: ImageVector by lazy {
        linearIcon("Leaf") { s ->
            strokePath(s) {
                moveTo(11f, 20f)
                arcTo(7f, 7f, 0f, false, true, 9.8f, 6.1f)
                curveTo(15.5f, 5f, 17f, 4.48f, 19f, 2f)
                curveTo(20f, 4f, 21f, 6.18f, 21f, 10f)
                arcTo(9f, 9f, 0f, false, true, 11f, 20f)
                close()
            }
            strokePath(s) {
                moveTo(2f, 21f)
                curveTo(5f, 18f, 8f, 14f, 14f, 11f)
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        linearIcon("Sparkles") { s ->
            strokePath(s) {
                moveTo(12f, 3f)
                lineTo(13.9f, 8.1f)
                lineTo(19f, 10f)
                lineTo(13.9f, 11.9f)
                lineTo(12f, 17f)
                lineTo(10.1f, 11.9f)
                lineTo(5f, 10f)
                lineTo(10.1f, 8.1f)
                close()
            }
            strokePath(s) {
                moveTo(19f, 16f)
                verticalLineTo(20f)
                moveTo(17f, 18f)
                horizontalLineTo(21f)
            }
            strokePath(s) {
                moveTo(5f, 3f)
                verticalLineTo(6f)
                moveTo(3.5f, 4.5f)
                horizontalLineTo(6.5f)
            }
        }
    }

    val FocusScan: ImageVector by lazy {
        linearIcon("FocusScan") { s ->
            strokePath(s) {
                moveTo(3f, 7f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                horizontalLineTo(7f)
                moveTo(17f, 3f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 5f)
                verticalLineTo(7f)
                moveTo(21f, 17f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(17f)
                moveTo(7f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(17f)
            }
            strokePath(s) {
                moveTo(12f, 9f)
                arcTo(3f, 3f, 0f, true, false, 12f, 15f)
                arcTo(3f, 3f, 0f, true, false, 12f, 9f)
            }
        }
    }

    val Wheat: ImageVector by lazy {
        linearIcon("Wheat") { s ->
            strokePath(s) {
                moveTo(2f, 22f)
                lineTo(16f, 8f)
            }
            strokePath(s) {
                moveTo(11f, 13f)
                lineTo(11f, 7.5f)
                moveTo(11f, 13f)
                lineTo(16.5f, 13f)
                moveTo(14.5f, 9.5f)
                lineTo(14.5f, 4.5f)
                moveTo(14.5f, 9.5f)
                lineTo(19.5f, 9.5f)
                moveTo(7.5f, 16.5f)
                lineTo(7.5f, 11f)
                moveTo(7.5f, 16.5f)
                lineTo(13f, 16.5f)
                moveTo(18f, 6f)
                lineTo(20.5f, 3.5f)
            }
        }
    }

    val Flower: ImageVector by lazy {
        linearIcon("Flower") { s ->
            strokePath(s) {
                moveTo(12f, 9.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 12f, 14.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 12f, 9.5f)
            }
            strokePath(s) {
                moveTo(12f, 4.5f)
                arcTo(2.5f, 2.5f, 0f, true, true, 14.5f, 7f)
                moveTo(17f, 7f)
                arcTo(2.5f, 2.5f, 0f, true, true, 17f, 12f)
                moveTo(17f, 14.5f)
                arcTo(2.5f, 2.5f, 0f, true, true, 12f, 17f)
                moveTo(9.5f, 17f)
                arcTo(2.5f, 2.5f, 0f, true, true, 7f, 12f)
                moveTo(7f, 9.5f)
                arcTo(2.5f, 2.5f, 0f, true, true, 12f, 4.5f)
            }
        }
    }

    val Chili: ImageVector by lazy {
        linearIcon("Chili") { s ->
            strokePath(s) {
                moveTo(16f, 4f)
                curveTo(17f, 2.5f, 19f, 2.5f, 20f, 3.5f)
            }
            strokePath(s) {
                moveTo(17f, 5.5f)
                curveTo(13.5f, 5.5f, 11f, 7.5f, 9.5f, 11f)
                curveTo(8f, 14.5f, 6f, 17f, 3.5f, 19.5f)
                curveTo(7f, 20.5f, 11.5f, 19f, 15f, 15.5f)
                curveTo(18f, 12.5f, 19.5f, 8.5f, 17f, 5.5f)
                close()
            }
        }
    }

    val Tree: ImageVector by lazy {
        linearIcon("Tree") { s ->
            strokePath(s) {
                moveTo(12f, 22f)
                verticalLineTo(13f)
                moveTo(12f, 3f)
                lineTo(5f, 13f)
                horizontalLineTo(19f)
                close()
                moveTo(12f, 8.5f)
                lineTo(6.5f, 16.5f)
                horizontalLineTo(17.5f)
                close()
            }
        }
    }

    val CitrusFruit: ImageVector by lazy {
        linearIcon("CitrusFruit") { s ->
            strokePath(s) {
                moveTo(12f, 6f)
                curveTo(7.5f, 6f, 5f, 9.5f, 5f, 13.5f)
                curveTo(5f, 17.5f, 8f, 21f, 12f, 21f)
                curveTo(16f, 21f, 19f, 17.5f, 19f, 13.5f)
                curveTo(19f, 9.5f, 16.5f, 6f, 12f, 6f)
                close()
            }
            strokePath(s) {
                moveTo(12f, 6f)
                curveTo(12f, 4f, 14f, 2.5f, 16f, 3f)
            }
        }
    }

    val Grid: ImageVector by lazy {
        linearIcon("Grid") { s ->
            strokePath(s) {
                moveTo(4f, 4f); horizontalLineTo(10f); verticalLineTo(10f); horizontalLineTo(4f); close()
                moveTo(14f, 4f); horizontalLineTo(20f); verticalLineTo(10f); horizontalLineTo(14f); close()
                moveTo(4f, 14f); horizontalLineTo(10f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(14f, 14f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(14f); close()
            }
        }
    }

    val CloudCheck: ImageVector by lazy {
        linearIcon("CloudCheck") { s ->
            strokePath(s) {
                moveTo(17.5f, 19f)
                horizontalLineTo(6.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 5.7f, 10.1f)
                arcTo(6f, 6f, 0f, false, true, 17.2f, 9.2f)
                arcTo(4f, 4f, 0f, false, true, 17.5f, 19f)
                close()
            }
            strokePath(s) {
                moveTo(9.5f, 14.2f)
                lineTo(11.3f, 16f)
                lineTo(14.8f, 12.2f)
            }
        }
    }

    val CloudOff: ImageVector by lazy {
        linearIcon("CloudOff") { s ->
            strokePath(s) {
                moveTo(22.6f, 16.9f)
                arcTo(4f, 4f, 0f, false, false, 18f, 10f)
                horizontalLineTo(16.7f)
                arcTo(6f, 6f, 0f, false, false, 9.5f, 5.7f)
                moveTo(5.6f, 10.1f)
                arcTo(4.5f, 4.5f, 0f, false, false, 6.5f, 19f)
                horizontalLineTo(16.5f)
            }
            strokePath(s) {
                moveTo(3f, 3f)
                lineTo(21f, 21f)
            }
        }
    }

    val CloudQueue: ImageVector by lazy {
        linearIcon("CloudQueue") { s ->
            strokePath(s) {
                moveTo(17.5f, 18.5f)
                horizontalLineTo(6.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 5.7f, 9.6f)
                arcTo(6f, 6f, 0f, false, true, 17.2f, 8.7f)
                arcTo(4f, 4f, 0f, false, true, 17.5f, 18.5f)
                close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        linearIcon("Refresh") { s ->
            strokePath(s) {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, false, false, 6f, 5.3f)
                lineTo(3f, 8f)
                moveTo(3f, 12f)
                arcTo(9f, 9f, 0f, false, false, 18f, 18.7f)
                lineTo(21f, 16f)
            }
            strokePath(s) {
                moveTo(3f, 3.5f); verticalLineTo(8f); horizontalLineTo(7.5f)
                moveTo(21f, 20.5f); verticalLineTo(16f); horizontalLineTo(16.5f)
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        linearIcon("CheckCircle") { s ->
            strokePath(s) {
                moveTo(12f, 2.5f)
                arcTo(9.5f, 9.5f, 0f, true, false, 12f, 21.5f)
                arcTo(9.5f, 9.5f, 0f, true, false, 12f, 2.5f)
            }
            strokePath(s) {
                moveTo(8.5f, 12.5f)
                lineTo(11f, 15f)
                lineTo(15.8f, 9.8f)
            }
        }
    }

    val AlertTriangle: ImageVector by lazy {
        linearIcon("AlertTriangle") { s ->
            strokePath(s) {
                moveTo(10.3f, 3.8f)
                lineTo(2.4f, 17.5f)
                arcTo(1.8f, 1.8f, 0f, false, false, 4f, 20.2f)
                horizontalLineTo(20f)
                arcTo(1.8f, 1.8f, 0f, false, false, 21.6f, 17.5f)
                lineTo(13.7f, 3.8f)
                arcTo(1.9f, 1.9f, 0f, false, false, 10.3f, 3.8f)
                close()
            }
            strokePath(s) {
                moveTo(12f, 9.5f); verticalLineTo(13.5f)
                moveTo(12f, 17f); verticalLineTo(17.1f)
            }
        }
    }

    val AlertCircle: ImageVector by lazy {
        linearIcon("AlertCircle") { s ->
            strokePath(s) {
                moveTo(12f, 2.5f)
                arcTo(9.5f, 9.5f, 0f, true, false, 12f, 21.5f)
                arcTo(9.5f, 9.5f, 0f, true, false, 12f, 2.5f)
            }
            strokePath(s) {
                moveTo(12f, 8f); verticalLineTo(13f)
                moveTo(12f, 16.5f); verticalLineTo(16.6f)
            }
        }
    }

    val Info: ImageVector by lazy {
        linearIcon("Info") { s ->
            strokePath(s) {
                moveTo(12f, 2.5f)
                arcTo(9.5f, 9.5f, 0f, true, false, 12f, 21.5f)
                arcTo(9.5f, 9.5f, 0f, true, false, 12f, 2.5f)
            }
            strokePath(s) {
                moveTo(12f, 16f); verticalLineTo(11.5f)
                moveTo(12f, 8f); verticalLineTo(8.1f)
            }
        }
    }

    val MapPin: ImageVector by lazy {
        linearIcon("MapPin") { s ->
            strokePath(s) {
                moveTo(20f, 10f)
                curveTo(20f, 15.5f, 12f, 21.5f, 12f, 21.5f)
                curveTo(12f, 21.5f, 4f, 15.5f, 4f, 10f)
                arcTo(8f, 8f, 0f, true, true, 20f, 10f)
                close()
            }
            strokePath(s) {
                moveTo(12f, 7.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 12f, 12.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 12f, 7.5f)
            }
        }
    }

    val Map: ImageVector by lazy {
        linearIcon("Map") { s ->
            strokePath(s) {
                moveTo(3f, 6f)
                lineTo(9f, 3.5f)
                lineTo(15f, 6f)
                lineTo(21f, 3.5f)
                verticalLineTo(18f)
                lineTo(15f, 20.5f)
                lineTo(9f, 18f)
                lineTo(3f, 20.5f)
                close()
            }
            strokePath(s) {
                moveTo(9f, 3.5f); verticalLineTo(18f)
                moveTo(15f, 6f); verticalLineTo(20.5f)
            }
        }
    }

    val Store: ImageVector by lazy {
        linearIcon("Store") { s ->
            strokePath(s) {
                moveTo(3f, 9f)
                lineTo(4.5f, 4f)
                horizontalLineTo(19.5f)
                lineTo(21f, 9f)
            }
            strokePath(s) {
                moveTo(3f, 9f)
                arcTo(3f, 3f, 0f, false, false, 9f, 9f)
                arcTo(3f, 3f, 0f, false, false, 15f, 9f)
                arcTo(3f, 3f, 0f, false, false, 21f, 9f)
            }
            strokePath(s) {
                moveTo(4.5f, 11.8f); verticalLineTo(20f); horizontalLineTo(19.5f); verticalLineTo(11.8f)
            }
        }
    }

    val AgroOffice: ImageVector by lazy {
        linearIcon("AgroOffice") { s ->
            strokePath(s) {
                moveTo(4f, 20f); verticalLineTo(7f); lineTo(12f, 3.5f); lineTo(20f, 7f); verticalLineTo(20f)
                moveTo(2.5f, 20f); horizontalLineTo(21.5f)
                moveTo(9f, 20f); verticalLineTo(14.5f); horizontalLineTo(15f); verticalLineTo(20f)
                moveTo(9f, 10f); horizontalLineTo(10.5f)
                moveTo(13.5f, 10f); horizontalLineTo(15f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        linearIcon("Bell") { s ->
            strokePath(s) {
                moveTo(18f, 9f)
                arcTo(6f, 6f, 0f, false, false, 6f, 9f)
                curveTo(6f, 14.5f, 3.5f, 16.5f, 3.5f, 16.5f)
                horizontalLineTo(20.5f)
                curveTo(20.5f, 16.5f, 18f, 14.5f, 18f, 9f)
                close()
            }
            strokePath(s) {
                moveTo(10.3f, 20f)
                arcTo(2f, 2f, 0f, false, false, 13.7f, 20f)
            }
        }
    }

    val Calendar: ImageVector by lazy {
        linearIcon("Calendar") { s ->
            strokePath(s) {
                moveTo(4f, 5.5f)
                horizontalLineTo(20f)
                arcTo(1.5f, 1.5f, 0f, false, true, 21.5f, 7f)
                verticalLineTo(19.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 20f, 21f)
                horizontalLineTo(4f)
                arcTo(1.5f, 1.5f, 0f, false, true, 2.5f, 19.5f)
                verticalLineTo(7f)
                arcTo(1.5f, 1.5f, 0f, false, true, 4f, 5.5f)
                close()
            }
            strokePath(s) {
                moveTo(8f, 3f); verticalLineTo(6.5f)
                moveTo(16f, 3f); verticalLineTo(6.5f)
                moveTo(2.5f, 10f); horizontalLineTo(21.5f)
            }
        }
    }

    val Clock: ImageVector by lazy {
        linearIcon("Clock") { s ->
            strokePath(s) {
                moveTo(12f, 2.5f)
                arcTo(9.5f, 9.5f, 0f, true, false, 12f, 21.5f)
                arcTo(9.5f, 9.5f, 0f, true, false, 12f, 2.5f)
            }
            strokePath(s) {
                moveTo(12f, 7f); verticalLineTo(12f); lineTo(15.5f, 14f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        linearIcon("Repeat") { s ->
            strokePath(s) {
                moveTo(17f, 2.5f); lineTo(20.5f, 6f); lineTo(17f, 9.5f)
                moveTo(3.5f, 11f); verticalLineTo(9.5f); arcTo(3.5f, 3.5f, 0f, false, true, 7f, 6f); horizontalLineTo(20.5f)
                moveTo(7f, 21.5f); lineTo(3.5f, 18f); lineTo(7f, 14.5f)
                moveTo(20.5f, 13f); verticalLineTo(14.5f); arcTo(3.5f, 3.5f, 0f, false, true, 17f, 18f); horizontalLineTo(3.5f)
            }
        }
    }

    val Snooze: ImageVector by lazy {
        linearIcon("Snooze") { s ->
            strokePath(s) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, false, 12f, 21f)
                arcTo(9f, 9f, 0f, true, false, 12f, 3f)
            }
            strokePath(s) {
                moveTo(9f, 9.5f); horizontalLineTo(15f); lineTo(9f, 14.5f); horizontalLineTo(15f)
            }
        }
    }

    val Gallery: ImageVector by lazy {
        linearIcon("Gallery") { s ->
            strokePath(s) {
                moveTo(4f, 4f); horizontalLineTo(20f)
                arcTo(1.5f, 1.5f, 0f, false, true, 21.5f, 5.5f)
                verticalLineTo(18.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 20f, 20f)
                horizontalLineTo(4f)
                arcTo(1.5f, 1.5f, 0f, false, true, 2.5f, 18.5f)
                verticalLineTo(5.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 4f, 4f)
                close()
            }
            strokePath(s) {
                moveTo(8.5f, 8.5f)
                arcTo(1.5f, 1.5f, 0f, true, false, 8.5f, 11.5f)
                arcTo(1.5f, 1.5f, 0f, true, false, 8.5f, 8.5f)
            }
            strokePath(s) {
                moveTo(21f, 15.5f); lineTo(16f, 10.5f); lineTo(5f, 20f)
            }
        }
    }

    val Compare: ImageVector by lazy {
        linearIcon("Compare") { s ->
            strokePath(s) {
                moveTo(12f, 3f); verticalLineTo(21f)
                moveTo(9f, 6f); horizontalLineTo(5f); arcTo(2f, 2f, 0f, false, false, 3f, 8f); verticalLineTo(16f); arcTo(2f, 2f, 0f, false, false, 5f, 18f); horizontalLineTo(9f)
                moveTo(15f, 6f); horizontalLineTo(19f); arcTo(2f, 2f, 0f, false, true, 21f, 8f); verticalLineTo(16f); arcTo(2f, 2f, 0f, false, true, 19f, 18f); horizontalLineTo(15f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        linearIcon("Plus") { s ->
            strokePath(s) {
                moveTo(12f, 5f); verticalLineTo(19f)
                moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }
    }

    val Close: ImageVector by lazy {
        linearIcon("Close") { s ->
            strokePath(s) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        linearIcon("Trash") { s ->
            strokePath(s) {
                moveTo(3.5f, 6f); horizontalLineTo(20.5f)
                moveTo(8.5f, 6f); verticalLineTo(4f); horizontalLineTo(15.5f); verticalLineTo(6f)
                moveTo(18.5f, 6f); verticalLineTo(19.5f); arcTo(1.5f, 1.5f, 0f, false, true, 17f, 21f); horizontalLineTo(7f); arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 19.5f); verticalLineTo(6f)
                moveTo(10f, 11f); verticalLineTo(16.5f)
                moveTo(14f, 11f); verticalLineTo(16.5f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        linearIcon("Edit") { s ->
            strokePath(s) {
                moveTo(12f, 20f); horizontalLineTo(21f)
                moveTo(16.5f, 3.5f); arcTo(2.12f, 2.12f, 0f, false, true, 19.5f, 6.5f); lineTo(7.5f, 18.5f); lineTo(3f, 20f); lineTo(4.5f, 15.5f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        linearIcon("Search") { s ->
            strokePath(s) {
                moveTo(10.5f, 3.5f)
                arcTo(7f, 7f, 0f, true, false, 10.5f, 17.5f)
                arcTo(7f, 7f, 0f, true, false, 10.5f, 3.5f)
            }
            strokePath(s) {
                moveTo(15.8f, 15.8f); lineTo(20.5f, 20.5f)
            }
        }
    }

    val Mic: ImageVector by lazy {
        linearIcon("Mic") { s ->
            strokePath(s) {
                moveTo(12f, 2.5f)
                arcTo(3f, 3f, 0f, false, false, 9f, 5.5f)
                verticalLineTo(11f)
                arcTo(3f, 3f, 0f, false, false, 15f, 11f)
                verticalLineTo(5.5f)
                arcTo(3f, 3f, 0f, false, false, 12f, 2.5f)
                close()
            }
            strokePath(s) {
                moveTo(19f, 10.5f); verticalLineTo(11.5f)
                arcTo(7f, 7f, 0f, false, true, 5f, 11.5f); verticalLineTo(10.5f)
                moveTo(12f, 18.5f); verticalLineTo(21.5f)
                moveTo(8.5f, 21.5f); horizontalLineTo(15.5f)
            }
        }
    }

    val BookOpen: ImageVector by lazy {
        linearIcon("BookOpen") { s ->
            strokePath(s) {
                moveTo(2.5f, 5f); horizontalLineTo(9f); arcTo(3f, 3f, 0f, false, true, 12f, 8f); verticalLineTo(20f); arcTo(2.5f, 2.5f, 0f, false, false, 9.5f, 17.5f); horizontalLineTo(2.5f); close()
                moveTo(21.5f, 5f); horizontalLineTo(15f); arcTo(3f, 3f, 0f, false, false, 12f, 8f); verticalLineTo(20f); arcTo(2.5f, 2.5f, 0f, false, true, 14.5f, 17.5f); horizontalLineTo(21.5f); close()
            }
        }
    }

    val ShieldCheck: ImageVector by lazy {
        linearIcon("ShieldCheck") { s ->
            strokePath(s) {
                moveTo(12f, 2.5f); lineTo(20f, 5.8f); verticalLineTo(11.5f)
                curveTo(20f, 16.5f, 16.5f, 20f, 12f, 21.5f)
                curveTo(7.5f, 20f, 4f, 16.5f, 4f, 11.5f)
                verticalLineTo(5.8f); close()
            }
            strokePath(s) {
                moveTo(9f, 12f); lineTo(11f, 14f); lineTo(15.5f, 9.5f)
            }
        }
    }

    val MedicalBag: ImageVector by lazy {
        linearIcon("MedicalBag") { s ->
            strokePath(s) {
                moveTo(4f, 7.5f); horizontalLineTo(20f)
                arcTo(1.5f, 1.5f, 0f, false, true, 21.5f, 9f)
                verticalLineTo(19f)
                arcTo(1.5f, 1.5f, 0f, false, true, 20f, 20.5f)
                horizontalLineTo(4f)
                arcTo(1.5f, 1.5f, 0f, false, true, 2.5f, 19f)
                verticalLineTo(9f)
                arcTo(1.5f, 1.5f, 0f, false, true, 4f, 7.5f); close()
            }
            strokePath(s) {
                moveTo(9f, 7.5f); verticalLineTo(5f); arcTo(1.5f, 1.5f, 0f, false, true, 10.5f, 3.5f); horizontalLineTo(13.5f); arcTo(1.5f, 1.5f, 0f, false, true, 15f, 5f); verticalLineTo(7.5f)
                moveTo(12f, 11.5f); verticalLineTo(16.5f)
                moveTo(9.5f, 14f); horizontalLineTo(14.5f)
            }
        }
    }

    val Flask: ImageVector by lazy {
        linearIcon("Flask") { s ->
            strokePath(s) {
                moveTo(9f, 3f); horizontalLineTo(15f)
                moveTo(10f, 3f); verticalLineTo(9f); lineTo(4.5f, 18.5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 5.8f, 20.8f)
                horizontalLineTo(18.2f)
                arcTo(1.5f, 1.5f, 0f, false, false, 19.5f, 18.5f)
                lineTo(14f, 9f); verticalLineTo(3f)
                moveTo(7.5f, 14.5f); horizontalLineTo(16.5f)
            }
        }
    }

    val Send: ImageVector by lazy {
        linearIcon("Send") { s ->
            strokePath(s) {
                moveTo(21f, 3.5f); lineTo(10.5f, 14f)
                moveTo(21f, 3.5f); lineTo(14.5f, 21f); lineTo(10.5f, 14f); lineTo(3f, 10f); close()
            }
        }
    }

    val ExternalLink: ImageVector by lazy {
        linearIcon("ExternalLink") { s ->
            strokePath(s) {
                moveTo(14f, 4f); horizontalLineTo(20f); verticalLineTo(10f)
                moveTo(10f, 14f); lineTo(20f, 4f)
                moveTo(18f, 13.5f); verticalLineTo(19f); arcTo(1.5f, 1.5f, 0f, false, true, 16.5f, 20.5f); horizontalLineTo(5f); arcTo(1.5f, 1.5f, 0f, false, true, 3.5f, 19f); verticalLineTo(7.5f); arcTo(1.5f, 1.5f, 0f, false, true, 5f, 6f); horizontalLineTo(10.5f)
            }
        }
    }

    val ArrowRight: ImageVector by lazy {
        linearIcon("ArrowRight") { s ->
            strokePath(s) {
                moveTo(5f, 12f); horizontalLineTo(19f)
                moveTo(13.5f, 6.5f); lineTo(19f, 12f); lineTo(13.5f, 17.5f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        linearIcon("ChevronDown") { s ->
            strokePath(s) {
                moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        linearIcon("ChevronUp") { s ->
            strokePath(s) {
                moveTo(6f, 15f); lineTo(12f, 9f); lineTo(18f, 15f)
            }
        }
    }

    val LogOut: ImageVector by lazy {
        linearIcon("LogOut") { s ->
            strokePath(s) {
                moveTo(9f, 20.5f); horizontalLineTo(5f); arcTo(1.5f, 1.5f, 0f, false, true, 3.5f, 19f); verticalLineTo(5f); arcTo(1.5f, 1.5f, 0f, false, true, 5f, 3.5f); horizontalLineTo(9f)
                moveTo(15.5f, 16.5f); lineTo(20f, 12f); lineTo(15.5f, 7.5f)
                moveTo(20f, 12f); horizontalLineTo(9f)
            }
        }
    }

    val Languages: ImageVector by lazy {
        linearIcon("Languages") { s ->
            strokePath(s) {
                moveTo(5f, 8f); lineTo(11f, 14f)
                moveTo(4f, 14f); lineTo(10f, 8f); lineTo(12f, 5f)
                moveTo(2f, 5f); horizontalLineTo(14f)
                moveTo(7f, 2.5f); verticalLineTo(5f)
                moveTo(21.5f, 21f); lineTo(17f, 11f); lineTo(12.5f, 21f)
                moveTo(14f, 17.5f); horizontalLineTo(20f)
            }
        }
    }

    val Palette: ImageVector by lazy {
        linearIcon("Palette") { s ->
            strokePath(s) {
                moveTo(12f, 2.5f)
                arcTo(9.5f, 9.5f, 0f, false, false, 2.5f, 12f)
                arcTo(9.5f, 9.5f, 0f, false, false, 12f, 21.5f)
                arcTo(2.3f, 2.3f, 0f, false, false, 14.3f, 19.2f)
                verticalLineTo(17.2f)
                arcTo(2.2f, 2.2f, 0f, false, true, 16.5f, 15f)
                horizontalLineTo(18.5f)
                arcTo(3f, 3f, 0f, false, false, 21.5f, 12f)
                arcTo(9.5f, 9.5f, 0f, false, false, 12f, 2.5f)
                close()
            }
            strokePath(s, strokeWidth = 2.2f) {
                moveTo(8f, 9.5f); verticalLineTo(9.6f)
                moveTo(12f, 7.5f); verticalLineTo(7.6f)
                moveTo(16f, 9.5f); verticalLineTo(9.6f)
                moveTo(7.5f, 14f); verticalLineTo(14.1f)
            }
        }
    }

    val Navigation: ImageVector by lazy {
        linearIcon("Navigation") { s ->
            strokePath(s) {
                moveTo(3f, 11f)
                lineTo(21f, 3.5f)
                lineTo(13.5f, 21f)
                lineTo(11f, 13.5f)
                close()
            }
        }
    }

    val Phone: ImageVector by lazy {
        linearIcon("Phone") { s ->
            strokePath(s) {
                moveTo(21f, 16.5f)
                verticalLineTo(19.5f)
                arcTo(1.8f, 1.8f, 0f, false, true, 19.04f, 21.3f)
                arcTo(18f, 18f, 0f, false, true, 11.2f, 18.5f)
                arcTo(17.5f, 17.5f, 0f, false, true, 5.5f, 12.8f)
                arcTo(18f, 18f, 0f, false, true, 2.7f, 4.96f)
                arcTo(1.8f, 1.8f, 0f, false, true, 4.5f, 3f)
                horizontalLineTo(7.5f)
                arcTo(1.8f, 1.8f, 0f, false, true, 9.3f, 4.55f)
                lineTo(10f, 7.2f)
                arcTo(1.8f, 1.8f, 0f, false, true, 9.5f, 8.9f)
                lineTo(8.1f, 10.3f)
                arcTo(14.4f, 14.4f, 0f, false, false, 13.7f, 15.9f)
                lineTo(15.1f, 14.5f)
                arcTo(1.8f, 1.8f, 0f, false, true, 16.8f, 14f)
                lineTo(19.45f, 14.7f)
                arcTo(1.8f, 1.8f, 0f, false, true, 21f, 16.5f)
                close()
            }
        }
    }

    val ListView: ImageVector by lazy {
        linearIcon("ListView") { s ->
            strokePath(s) {
                moveTo(8f, 6f); horizontalLineTo(20.5f)
                moveTo(8f, 12f); horizontalLineTo(20.5f)
                moveTo(8f, 18f); horizontalLineTo(20.5f)
                moveTo(3.5f, 6f); horizontalLineTo(4.2f)
                moveTo(3.5f, 12f); horizontalLineTo(4.2f)
                moveTo(3.5f, 18f); horizontalLineTo(4.2f)
            }
        }
    }

    val Minus: ImageVector by lazy {
        linearIcon("Minus") { s ->
            strokePath(s) {
                moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }
    }

    val MoreVert: ImageVector by lazy {
        linearIcon("MoreVert") { s ->
            strokePath(s, strokeWidth = 2.4f) {
                moveTo(12f, 5.5f); verticalLineTo(5.6f)
                moveTo(12f, 12f); verticalLineTo(12.1f)
                moveTo(12f, 18.5f); verticalLineTo(18.6f)
            }
        }
    }

    val Check: ImageVector by lazy {
        linearIcon("Check") { s ->
            strokePath(s, strokeWidth = 2.3f) {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7.5f)
            }
        }
    }

    val Share: ImageVector by lazy {
        linearIcon("Share") { s ->
            strokePath(s) {
                moveTo(18f, 3f)
                arcTo(2.5f, 2.5f, 0f, true, false, 18f, 8f)
                arcTo(2.5f, 2.5f, 0f, true, false, 18f, 3f)
                moveTo(6f, 9.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 6f, 14.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 6f, 9.5f)
                moveTo(18f, 16f)
                arcTo(2.5f, 2.5f, 0f, true, false, 18f, 21f)
                arcTo(2.5f, 2.5f, 0f, true, false, 18f, 16f)
            }
            strokePath(s) {
                moveTo(8.2f, 10.7f); lineTo(15.8f, 6.8f)
                moveTo(8.2f, 13.3f); lineTo(15.8f, 17.2f)
            }
        }
    }

    val ThumbUp: ImageVector by lazy {
        linearIcon("ThumbUp") { s ->
            strokePath(s) {
                moveTo(7f, 10.5f); verticalLineTo(20.5f)
                moveTo(15f, 5.5f)
                lineTo(11f, 10.5f)
                horizontalLineTo(4f)
                arcTo(1.5f, 1.5f, 0f, false, false, 2.5f, 12f)
                verticalLineTo(19f)
                arcTo(1.5f, 1.5f, 0f, false, false, 4f, 20.5f)
                horizontalLineTo(16.8f)
                arcTo(2f, 2f, 0f, false, false, 18.8f, 18.8f)
                lineTo(20.1f, 12.2f)
                arcTo(1.8f, 1.8f, 0f, false, false, 18.3f, 10f)
                horizontalLineTo(14.5f)
                verticalLineTo(6.2f)
                arcTo(2.2f, 2.2f, 0f, false, false, 12.3f, 4f)
                lineTo(15f, 5.5f)
            }
        }
    }

    val ThumbDown: ImageVector by lazy {
        linearIcon("ThumbDown") { s ->
            strokePath(s) {
                moveTo(17f, 13.5f); verticalLineTo(3.5f)
                moveTo(9f, 18.5f)
                lineTo(13f, 13.5f)
                horizontalLineTo(20f)
                arcTo(1.5f, 1.5f, 0f, false, false, 21.5f, 12f)
                verticalLineTo(5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 20f, 3.5f)
                horizontalLineTo(7.2f)
                arcTo(2f, 2f, 0f, false, false, 5.2f, 5.2f)
                lineTo(3.9f, 11.8f)
                arcTo(1.8f, 1.8f, 0f, false, false, 5.7f, 14f)
                horizontalLineTo(9.5f)
                verticalLineTo(17.8f)
                arcTo(2.2f, 2.2f, 0f, false, false, 11.7f, 20f)
                lineTo(9f, 18.5f)
            }
        }
    }

    val Volume2: ImageVector by lazy {
        linearIcon("Volume2") { s ->
            strokePath(s) {
                moveTo(11f, 5f)
                lineTo(6f, 9f)
                horizontalLineTo(2f)
                verticalLineTo(15f)
                horizontalLineTo(6f)
                lineTo(11f, 19f)
                close()
                moveTo(15.54f, 8.46f)
                arcTo(5f, 5f, 0f, false, true, 15.54f, 15.54f)
                moveTo(19.07f, 4.93f)
                arcTo(10f, 10f, 0f, false, true, 19.07f, 19.07f)
            }
        }
    }

    val VolumeOff: ImageVector by lazy {
        linearIcon("VolumeOff") { s ->
            strokePath(s) {
                moveTo(11f, 5f)
                lineTo(6f, 9f)
                horizontalLineTo(2f)
                verticalLineTo(15f)
                horizontalLineTo(6f)
                lineTo(11f, 19f)
                close()
                moveTo(22f, 9f); lineTo(16f, 15f)
                moveTo(16f, 9f); lineTo(22f, 15f)
            }
        }
    }

    val MessageCircle: ImageVector by lazy {
        linearIcon("MessageCircle") { s ->
            strokePath(s) {
                moveTo(21f, 11.5f)
                arcTo(8.38f, 8.38f, 0f, false, true, 20.1f, 15.3f)
                arcTo(8.5f, 8.5f, 0f, false, true, 12.5f, 20f)
                arcTo(8.38f, 8.38f, 0f, false, true, 8.7f, 19.1f)
                lineTo(3f, 21f)
                lineTo(4.9f, 15.3f)
                arcTo(8.38f, 8.38f, 0f, false, true, 4f, 11.5f)
                arcTo(8.5f, 8.5f, 0f, false, true, 8.7f, 3.9f)
                arcTo(8.38f, 8.38f, 0f, false, true, 12.5f, 3f)
                horizontalLineTo(13f)
                arcTo(8.48f, 8.48f, 0f, false, true, 21f, 11f)
                close()
            }
        }
    }

    val TrendingUp: ImageVector by lazy {
        linearIcon("TrendingUp") { s ->
            strokePath(s) {
                moveTo(22f, 7f)
                lineTo(13.5f, 15.5f)
                lineTo(8.5f, 10.5f)
                lineTo(2f, 17f)
                moveTo(16f, 7f)
                horizontalLineTo(22f)
                verticalLineTo(13f)
            }
        }
    }

    val TrendingDown: ImageVector by lazy {
        linearIcon("TrendingDown") { s ->
            strokePath(s) {
                moveTo(22f, 17f)
                lineTo(13.5f, 8.5f)
                lineTo(8.5f, 13.5f)
                lineTo(2f, 7f)
                moveTo(16f, 17f)
                horizontalLineTo(22f)
                verticalLineTo(11f)
            }
        }
    }
}
