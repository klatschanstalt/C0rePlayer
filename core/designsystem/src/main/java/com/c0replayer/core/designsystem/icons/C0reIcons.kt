package com.c0replayer.core.designsystem.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Zentrale App-Icons, einheitlich `Icons.Rounded.*`. Screens verwenden ausschliesslich diese Accessoren,
 * damit der Stil app-weit konsistent bleibt (und an einer Stelle austauschbar ist).
 * Farben setzt der Aufrufer ueber `tint` - das Designsystem kennt kein Rot; "Record" wird in Blau getoent.
 */
object C0reIcons {
    val Home: ImageVector get() = Icons.Rounded.Home
    val LiveTv: ImageVector get() = Icons.Rounded.LiveTv
    val Movie: ImageVector get() = Icons.Rounded.Movie
    val Search: ImageVector get() = Icons.Rounded.Search
    val Settings: ImageVector get() = Icons.Rounded.Settings
    val Play: ImageVector get() = Icons.Rounded.PlayArrow
    val Pause: ImageVector get() = Icons.Rounded.Pause
    val Favorite: ImageVector get() = Icons.Rounded.Favorite
    val FavoriteOutline: ImageVector get() = Icons.Rounded.FavoriteBorder
    val Record: ImageVector get() = Icons.Rounded.FiberManualRecord
    val Cast: ImageVector get() = Icons.Rounded.Cast
    val Pip: ImageVector get() = Icons.Rounded.PictureInPictureAlt
    val Subtitles: ImageVector get() = Icons.Rounded.Subtitles
    val Audio: ImageVector get() = Icons.Rounded.Audiotrack
    val Speed: ImageVector get() = Icons.Rounded.Speed
    val Timer: ImageVector get() = Icons.Rounded.Timer
    val Zoom: ImageVector get() = Icons.Rounded.ZoomIn
    val Back: ImageVector get() = Icons.AutoMirrored.Rounded.ArrowBack
    val Close: ImageVector get() = Icons.Rounded.Close
    val Add: ImageVector get() = Icons.Rounded.Add
    val Edit: ImageVector get() = Icons.Rounded.Edit
    val Delete: ImageVector get() = Icons.Rounded.Delete
    val Lock: ImageVector get() = Icons.Rounded.Lock
    val Refresh: ImageVector get() = Icons.Rounded.Refresh
    val Download: ImageVector get() = Icons.Rounded.Download
    val Qr: ImageVector get() = Icons.Rounded.QrCode2
    val Profile: ImageVector get() = Icons.Rounded.AccountCircle
    val Info: ImageVector get() = Icons.Rounded.Info

    /** Hinweis-Symbol im Info-Stil (Kreis mit Ausrufezeichen) - Farbe kommt aus dem Theme, nicht aus Rot. */
    val Warning: ImageVector get() = Icons.Rounded.ErrorOutline
    val Epg: ImageVector get() = Icons.Rounded.CalendarMonth
    val Category: ImageVector get() = Icons.Rounded.Category
    val Check: ImageVector get() = Icons.Rounded.Check
    val Kids: ImageVector get() = Icons.Rounded.ChildCare
    val Series: ImageVector get() = Icons.Rounded.VideoLibrary
}
