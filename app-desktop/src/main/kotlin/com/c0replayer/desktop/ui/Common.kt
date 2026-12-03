package com.c0replayer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.c0replayer.core.model.ContentResolver

/** Markenfarben von „C0re Liquid Glass“ (Blau/Schwarz/Weiß/Grau). */
val C0reColors = darkColorScheme(
    primary = Color(0xFF3D8BFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0B3D91),
    onPrimaryContainer = Color(0xFFE8F2FF),
    secondary = Color(0xFF7DB8FF),
    secondaryContainer = Color(0xFF16233F),
    onSecondaryContainer = Color(0xFFE8F2FF),
    background = Color(0xFF05070D),
    surface = Color(0xFF0A1224),
    surfaceVariant = Color(0xFF111B33),
    surfaceContainer = Color(0xFF0D1629),
    surfaceContainerLowest = Color(0xFF05070D),
    surfaceContainerLow = Color(0xFF0A1224),
    surfaceContainerHigh = Color(0xFF111B33),
    surfaceContainerHighest = Color(0xFF16233F),
    onSurface = Color(0xFFE8F2FF),
    onSurfaceVariant = Color(0xFFC5CAD3),
    onBackground = Color(0xFFE8F2FF),
    outline = Color(0xFF34405A),
)

/**
 * Bild aus einer Quelle: Platzhalter-URLs (`c0re://source/…`) werden erst zur Laufzeit mit Zugangsdaten
 * aufgelöst (wie auf Android), normale URLs direkt geladen.
 */
@Composable
fun RemoteImage(
    url: String?,
    resolver: ContentResolver,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholder: String? = null,
) {
    val resolved by produceState<String?>(null, url) {
        value = url?.takeIf { it.isNotBlank() }?.let { runCatching { resolver.resolveUrl(it) }.getOrNull() }
    }
    Box(modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (placeholder != null) {
            Text(
                placeholder,
                modifier = Modifier.align(Alignment.Center).padding(8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
            )
        }
        if (resolved != null) {
            AsyncImage(model = resolved, contentDescription = null, contentScale = contentScale, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Uhrzeit `HH:mm` in lokaler Zeitzone. */
fun clockTime(ms: Long): String =
    java.time.format.DateTimeFormatter.ofPattern("HH:mm").format(
        java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()),
    )
