package com.jeiel85.daddycarbook.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** 굵기가 같은 선으로만 그린 아이콘. */
object AppIcons {
    private fun icon(name: String, data: String, filled: Boolean = false, mirror: Boolean = false, width: Float = 1.8f) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).addPath(
            pathData = addPathNodes(data),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()


    val Ledger by lazy { icon("ledger", "M6 3.5h12.5v17H6zM9.5 3.5v17M12.5 8h3.5M12.5 12h3.5") }
    val Pump by lazy { icon("pump", "M4 20.5V5a1.500 1.500 0 0 1 1.500-1.500h6A1.500 1.500 0 0 1 13 5v15.500M2.500 20.500h12M6.500 6.500h4v4h-4zM13 12h1.500a1.500 1.500 0 0 1 1.500 1.500V17a1.800 1.800 0 0 0 3.600 0V9L16.500 6") }
    val Wrench by lazy { icon("wrench", "M20 7.200a5 5 0 0 1-6.700 5.900L7 19.500a2 2 0 0 1-2.900-2.900L10.600 10.400A5 5 0 0 1 16.600 3.900L13.800 6.700l.4 2.800 2.800.4z") }
    val Receipt by lazy { icon("receipt", "M6 3.500h12v17l-2-1.500-2 1.500-2-1.500-2 1.500-2-1.500-2 1.500zM9 8h6M9 12h6") }
    val Gauge by lazy { icon("gauge", "M4.600 18.500a9 9 0 1 1 14.800 0M12 14l4-5M12 14v.1") }
    val Car by lazy { icon("car", "M4 17v-4.500l2-5.500A1.500 1.500 0 0 1 7.400 6h9.200A1.500 1.500 0 0 1 18 7l2 5.500V17zM4 12.500h16M6 17v2M18 17v2M7.500 14.800h.1M16.400 14.800h.1") }
    val More by lazy { icon("more", "M4.5 7h15M4.5 12h15M4.5 17h15") }
    val Dots by lazy { icon("dots", "M12 5.500v.1M12 12v.1M12 18.500v.1", width = 2.6f) }
    val Plus by lazy { icon("plus", "M12 5v14M5 12h14") }
    val Back by lazy { icon("back", "M15 5l-7 7 7 7", mirror = true) }
    val Forward by lazy { icon("forward", "M9 5l7 7-7 7", mirror = true) }
    val Down by lazy { icon("down", "M6 9l6 6 6-6") }
    val Close by lazy { icon("close", "M6 6l12 12M18 6L6 18") }
    val Calendar by lazy { icon("calendar", "M4 5.5h16v15H4zM4 10h16M8 3v4M16 3v4") }
    val Check by lazy { icon("check", "M5 12.500l4.500 4.500L19 7") }
    val Edit by lazy { icon("edit", "M4.500 19.500l1-4L16 5l3 3L8.500 18.500zM13.500 7.500l3 3") }
    val Trash by lazy { icon("trash", "M4.500 7h15M9.500 7V4h5v3M6.500 7l.8 13h9.400l.8-13M10.300 11v5.500M13.700 11v5.500") }
    val Chart by lazy { icon("chart", "M4 20.500h16M7 17v-5M12 17V5M17 17V9") }
    val Paste by lazy { icon("paste", "M9 4.500H6v16h12v-16h-3M9 3h6v3.500H9zM9 11h6M9 15h4") }
}
