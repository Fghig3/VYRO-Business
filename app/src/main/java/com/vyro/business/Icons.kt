package com.vyro.business

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class VI {
    Send, Plus, Back, More, Photo, Close, Trash, Check, Store, Chats, Share, Copy, Edit,
    Phone, Link, Search, Users, Camera, Eye, Logout, Info, Pin, Tag, Bell
}

// mode: 0 = فقط خط، 1 = توپر، 2 = پرشدگی ملایم + خط
private class IconSpec(val d: String, val mode: Int = 0)

private val iconSpecs: Map<VI, List<IconSpec>> = mapOf(
    VI.Send to listOf(IconSpec("M22 12L3 4l3.5 8L3 20z", 2), IconSpec("M22 12H6.5")),
    VI.Plus to listOf(IconSpec("M12 5v14"), IconSpec("M5 12h14")),
    VI.Back to listOf(IconSpec("M15 18l-6-6 6-6")),
    VI.Close to listOf(IconSpec("M18 6L6 18 M6 6l12 12")),
    VI.Check to listOf(IconSpec("M20 6L9 17l-5-5")),
    VI.More to listOf(
        IconSpec("M11 5a1 1 0 1 0 2 0a1 1 0 1 0-2 0z", 1),
        IconSpec("M11 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0z", 1),
        IconSpec("M11 19a1 1 0 1 0 2 0a1 1 0 1 0-2 0z", 1)
    ),
    VI.Photo to listOf(
        IconSpec("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", 2),
        IconSpec("M10 8.5a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0z"),
        IconSpec("M21 15l-5-5L5 21")
    ),
    VI.Trash to listOf(
        IconSpec("M3 6h18"),
        IconSpec("M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"),
        IconSpec("M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
    ),
    VI.Store to listOf(
        IconSpec("M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z", 2),
        IconSpec("M3 6h18"),
        IconSpec("M16 10a4 4 0 0 1-8 0")
    ),
    VI.Chats to listOf(IconSpec("M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z", 2)),
    VI.Share to listOf(
        IconSpec("M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"),
        IconSpec("M16 6l-4-4-4 4"),
        IconSpec("M12 2v13")
    ),
    VI.Copy to listOf(
        IconSpec("M20 9h-9a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2v-9a2 2 0 0 0-2-2z"),
        IconSpec("M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1")
    ),
    VI.Edit to listOf(
        IconSpec("M12 20h9"),
        IconSpec("M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z")
    ),
    VI.Phone to listOf(
        IconSpec("M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z", 2)
    ),
    VI.Link to listOf(
        IconSpec("M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"),
        IconSpec("M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71")
    ),
    VI.Search to listOf(
        IconSpec("M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16z"),
        IconSpec("M21 21l-4.35-4.35")
    ),
    VI.Users to listOf(
        IconSpec("M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"),
        IconSpec("M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0z", 2),
        IconSpec("M23 21v-2a4 4 0 0 0-3-3.87"),
        IconSpec("M16 3.13a4 4 0 0 1 0 7.75")
    ),
    VI.Camera to listOf(
        IconSpec("M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z", 2),
        IconSpec("M12 17a4 4 0 1 0 0-8 4 4 0 0 0 0 8z")
    ),
    VI.Eye to listOf(
        IconSpec("M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"),
        IconSpec("M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z")
    ),
    VI.Logout to listOf(
        IconSpec("M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"),
        IconSpec("M16 17l5-5-5-5"),
        IconSpec("M21 12H9")
    ),
    VI.Info to listOf(
        IconSpec("M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z"),
        IconSpec("M12 16v-4"),
        IconSpec("M12 8h.01")
    ),
    VI.Pin to listOf(
        IconSpec("M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z", 2),
        IconSpec("M12 13a3 3 0 1 0 0-6 3 3 0 0 0 0 6z")
    ),
    VI.Tag to listOf(
        IconSpec("M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z", 2),
        IconSpec("M7 7h.01")
    ),
    VI.Bell to listOf(
        IconSpec("M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"),
        IconSpec("M13.73 21a2 2 0 0 1-3.46 0")
    )
)

@Composable
fun VIcon(
    kind: VI,
    size: Dp = 22.dp,
    tint: Color = Color.White,
    strokeWidth: Float = 2f,
    mirror: Boolean = false
) {
    val paths = remember(kind) {
        (iconSpecs[kind] ?: emptyList()).map { spec ->
            spec to PathParser().parsePathString(spec.d).toPath()
        }
    }

    Spacer(
        Modifier
            .size(size)
            .drawWithCache {
                val px = this.size.minDimension
                val unit = px / 24f
                val strokePx = kotlin.math.round(strokeWidth * unit).coerceAtLeast(2f)
                val sx = if (mirror) -unit else unit
                val tx = if (mirror) px else 0f

                val matrix = Matrix(
                    floatArrayOf(
                        sx, 0f, 0f, 0f,
                        0f, unit, 0f, 0f,
                        0f, 0f, 1f, 0f,
                        tx, 0f, 0f, 1f
                    )
                )
                val scaled = paths.map { (spec, path) ->
                    spec to Path().apply {
                        addPath(path)
                        transform(matrix)
                    }
                }
                val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

                onDrawBehind {
                    scaled.forEach { (spec, path) ->
                        if (spec.mode == 1) drawPath(path, tint)
                        if (spec.mode == 2) drawPath(path, tint.copy(alpha = 0.22f))
                        drawPath(path, tint, style = stroke)
                    }
                }
            }
    )
}
