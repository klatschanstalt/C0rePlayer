package com.c0replayer.mobile.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.mobile.R
import com.c0replayer.mobile.link.DeepLinks
import com.c0replayer.mobile.link.deepLinkIntent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

/** Zugriff auf Repositories ohne Hilt-Injection (Receiver/Glance werden vom System erzeugt). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface FavoritesWidgetEntryPoint {
    fun liveRepository(): LiveRepository
    fun profileRepository(): ProfileRepository
}

/** Homescreen-Widget: bis zu 6 Favoriten-Sender; Tippen startet den Sender per Deep Link. */
class FavoritesWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val channels = runCatching { load(context) }.getOrDefault(emptyList())
        provideContent { Content(context, channels) }
    }

    private suspend fun load(context: Context): List<Channel> {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, FavoritesWidgetEntryPoint::class.java)
        val locked = entry.liveRepository().lockedCategoryIds().first()
        val profile = entry.profileRepository().activeProfile.first()
        val favorites = entry.liveRepository().favorites().first()
            .filterNot { ProfileFilter.isBlocked(it.categoryId, locked, profile) }
        return FavoritesSelection.select(favorites, locked)
    }

    @Composable
    private fun Content(context: Context, channels: List<Channel>) {
        // Blau/Weiß/Schwarz-Palette mit Tag/Nacht-Variante (Glance wählt je nach Systemmodus).
        val textColor = ColorProvider(day = C0reBrand.Abyss, night = C0reBrand.Ice)
        val dimColor = ColorProvider(day = C0reBrand.Gray700, night = C0reBrand.Gray300)
        val surface = ColorProvider(day = C0reBrand.Frost.copy(alpha = 0.92f), night = C0reBrand.Midnight.copy(alpha = 0.92f))
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(surface)
                .padding(12.dp)
                .clickable(actionStartActivity(deepLinkIntent(context, DeepLinks.liveTvUri()))),
        ) {
            Text(
                text = context.getString(R.string.widget_title),
                style = TextStyle(color = dimColor, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.padding(bottom = 4.dp),
            )
            if (channels.isEmpty()) {
                Text(
                    text = context.getString(R.string.widget_empty),
                    style = TextStyle(color = textColor, fontSize = 13.sp),
                )
            } else {
                channels.forEach { channel ->
                    Text(
                        text = channel.name,
                        maxLines = 1,
                        style = TextStyle(color = textColor, fontSize = 14.sp),
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable(actionStartActivity(deepLinkIntent(context, DeepLinks.channelUri(channel.id)))),
                    )
                }
            }
        }
    }
}

class FavoritesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FavoritesWidget()
}
