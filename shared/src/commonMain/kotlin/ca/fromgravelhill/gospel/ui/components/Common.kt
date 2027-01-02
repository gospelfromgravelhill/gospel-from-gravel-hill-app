package ca.fromgravelhill.gospel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ca.fromgravelhill.gospel.AppServices
import ca.fromgravelhill.gospel.ui.theme.DeepSea
import ca.fromgravelhill.gospel.ui.theme.Dusk
import ca.fromgravelhill.gospel.ui.theme.Sunset
import coil3.compose.SubcomposeAsyncImage

/** A tract, article or book cover, or with [wide] the whole of a chart. Shows a tidy placeholder with the title while loading or offline. */
@Composable
fun CoverImage(
    url: String?,
    title: String,
    modifier: Modifier = Modifier,
    corner: Dp = 10.dp,
    icon: ImageVector = Icons.AutoMirrored.Filled.MenuBook,
    wide: Boolean = false,
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .aspectRatio(if (wide) 4f / 3f else 300f / 465f)
            .clip(shape)
            .background(if (wide) Color.White else MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (url.isNullOrBlank()) {
            CoverPlaceholder(title, icon)
        } else {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                contentScale = if (wide) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { CoverPlaceholder(title, icon) },
                error = { CoverPlaceholder(title, icon) },
            )
        }
    }
}

@Composable
private fun CoverPlaceholder(title: String, icon: ImageVector) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepSea, Dusk, Sunset))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(10.dp)) {
            Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A square tile used for audio items, which have no cover. */
@Composable
fun AudioTile(modifier: Modifier = Modifier, label: String? = null) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(DeepSea, Dusk, Sunset))),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            Text(label, color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        } else {
            Icon(Icons.Filled.Headphones, contentDescription = null, tint = Color.White)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun EmptyMessage(title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Turns **bold**, *italic* and [link](address) into styled text. */
@Composable
fun richText(text: String): AnnotatedString {
    val linkColor = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        val pattern = Regex("""\*\*(.+?)\*\*|\*(.+?)\*|\[([^\]]+)]\(([^)]+)\)""")
        var last = 0
        for (m in pattern.findAll(text)) {
            append(text.substring(last, m.range.first))
            when {
                m.groups[1] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
                m.groups[2] != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[2]) }
                else -> withLink(
                    LinkAnnotation.Url(
                        m.groupValues[4],
                        TextLinkStyles(style = SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)),
                    ),
                ) { append(m.groupValues[3]) }
            }
            last = m.range.last + 1
        }
        if (last < text.length) append(text.substring(last))
    }
}

fun openWeb(app: AppServices, url: String) {
    if (url.isNotBlank()) app.platform.openWeb(url)
}

fun shareLink(app: AppServices, title: String, url: String) = app.platform.shareLink(title, url)

fun sendEmail(app: AppServices, to: String, subject: String) = app.platform.sendEmail(to, subject)
