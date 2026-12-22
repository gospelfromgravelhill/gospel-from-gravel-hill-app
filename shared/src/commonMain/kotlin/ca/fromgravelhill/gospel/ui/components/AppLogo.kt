package ca.fromgravelhill.gospel.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app icon (evening sky, setting sun, sea and the sailboat from the website's favicon),
 * drawn from the same shapes as the Android launcher icon so it looks the same everywhere.
 */
val AppLogo: ImageVector by lazy {
    ImageVector.Builder(
        name = "AppLogo",
        defaultWidth = 108.dp,
        defaultHeight = 108.dp,
        viewportWidth = 108f,
        viewportHeight = 108f,
    ).apply {
        // Evening sky
        addPath(
            pathData = addPathNodes("M0,0h108v108h-108z"),
            fill = Brush.linearGradient(
                0f to Color(0xFF2A3550),
                0.55f to Color(0xFF7D5578),
                1f to Color(0xFFE59A78),
                start = Offset(54f, 0f),
                end = Offset(54f, 72f),
            ),
        )
        // Setting sun
        addPath(
            pathData = addPathNodes("M54,72m-15,0a15,15 0,1 1,30 0a15,15 0,1 1,-30 0"),
            fill = SolidColor(Color(0xFFF6C78A)),
        )
        // Sea
        addPath(
            pathData = addPathNodes("M0,72h108v36h-108z"),
            fill = Brush.linearGradient(
                0f to Color(0xFF3E5F73),
                1f to Color(0xFF1B3140),
                start = Offset(54f, 72f),
                end = Offset(54f, 108f),
            ),
        )
        // Sun on the water
        addPath(
            pathData = addPathNodes("M42,76h24v1.6h-24z M46,80h16v1.4h-16z M50,84h8v1.2h-8z"),
            fill = SolidColor(Color(0x55F6C78A)),
        )
        // Sailboat
        val white = SolidColor(Color.White)
        listOf(
            "M53.2,28h1.8v40h-1.8z",
            "M56.4,31.5C63,39 70,52 73.5,64.5L56.4,64.5Z",
            "M51.8,36.5C47.5,44 41.5,55 36.5,64.5L51.8,64.5Z",
            "M33,67h42.5l-6.2,7.8c-0.5,0.6 -1.2,1 -2,1h-26c-0.8,0 -1.5,-0.4 -2,-1z",
            "M55,28l7,2.4l-7,2.4z",
        ).forEach { addPath(pathData = addPathNodes(it), fill = white) }
    }.build()
}
