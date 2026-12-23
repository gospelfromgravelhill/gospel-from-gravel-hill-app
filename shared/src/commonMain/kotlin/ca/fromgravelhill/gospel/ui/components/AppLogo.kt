package ca.fromgravelhill.gospel.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app icon (the cross on the hill of Calvary before the setting sun),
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
                0f to Color(0xFF3A2A5E),
                0.5f to Color(0xFFC4617A),
                1f to Color(0xFFFFC27A),
                start = Offset(54f, 18f),
                end = Offset(54f, 90f),
            ),
        )
        // Setting sun
        addPath(
            pathData = addPathNodes("M34.03,58.22a19.97,19.97 0,1 1,39.94 0a19.97,19.97 0,1 1,-39.94 0Z"),
            fill = SolidColor(Color(0xFFFFE2A8)),
        )
        // The hill of Calvary, then the cross
        val ink = SolidColor(Color(0xFF17163A))
        listOf(
            "M0 90.14L15.19 79.88C30.66 69.47 43.31 66.38 54 66.38C64.69 66.38 77.34 69.47 92.81 79.88L108 90.14V108H0Z",
            "M51.89 35.44H56.11V43.88H64.69V48.09H56.11V68.62H51.89V48.09H43.31V43.88H51.89Z",
        ).forEach { addPath(pathData = addPathNodes(it), fill = ink) }
    }.build()
}
