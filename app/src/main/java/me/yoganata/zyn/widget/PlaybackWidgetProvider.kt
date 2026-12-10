package me.yoganata.zyn.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.widget.RemoteViews
import androidx.media3.common.Player
import coil3.Image
import coil3.request.ImageRequest
import coil3.target.Target
import coil3.toBitmap
import java.util.Locale
import me.yoganata.zyn.MainActivity
import me.yoganata.zyn.MusicApplication
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.AppPreferences
import me.yoganata.zyn.player.PlaybackService

/**
 * Home screen player: cover, title, and previous/play/next. The service pushes
 * every state change so the widget follows playback even when the app UI is
 * gone; the last snapshot lives in preferences so the widget also paints
 * before a session exists.
 */
class PlaybackWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = AppPreferences(context)
        val views = buildViews(
            context = context,
            title = prefs.widgetTitle,
            artist = prefs.widgetArtist,
            isPlaying = prefs.widgetPlaying,
            artwork = prefs.widgetArtwork
        )
        appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
        if (prefs.widgetArtwork.isNotEmpty()) {
            loadArtwork(context, appWidgetIds, prefs.widgetArtwork)
        }
    }

    companion object {
        /** Builds the widget for [player], stores the snapshot, and repaints every instance. */
        fun refresh(context: Context, player: Player) {
            val metadata = player.currentMediaItem?.mediaMetadata
            val title = metadata?.title?.toString().orEmpty()
            val artist = metadata?.artist?.toString().orEmpty()
            val artwork = metadata?.artworkUri?.toString().orEmpty()
            val isPlaying = player.isPlaying

            AppPreferences(context).saveWidgetSnapshot(title, artist, artwork, isPlaying)

            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(
                ComponentName(context, PlaybackWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val views = buildViews(context, title, artist, isPlaying, artwork)
            ids.forEach { manager.updateAppWidget(it, views) }
            if (artwork.isNotEmpty()) loadArtwork(context, ids, artwork)
        }

        private var lastArtworkUrl: String = ""
        private var lastArtwork: Bitmap? = null
        private var pendingArtworkUrl: String = ""

        private fun buildViews(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            artwork: String
        ): RemoteViews {
            val localized = localizedContext(context)
            val hasSong = title.isNotEmpty()
            return RemoteViews(localized.packageName, R.layout.widget_playback).apply {
                setTextViewText(
                    R.id.widget_title,
                    if (hasSong) title else localized.getString(R.string.widget_empty_title)
                )
                setTextViewText(
                    R.id.widget_artist,
                    if (hasSong) artist else localized.getString(R.string.widget_empty_artist)
                )
                setImageViewResource(
                    R.id.widget_play,
                    if (isPlaying) R.drawable.widget_pause else R.drawable.widget_play
                )
                setContentDescription(
                    R.id.widget_play,
                    localized.getString(
                        if (isPlaying) R.string.widget_pause else R.string.widget_play
                    )
                )
                val cached = lastArtwork.takeIf {
                    hasSong && artwork.isNotEmpty() && artwork == lastArtworkUrl
                }
                if (cached != null) {
                    setImageViewBitmap(R.id.widget_cover, cached)
                } else if (!hasSong || artwork.isEmpty()) {
                    setImageViewResource(R.id.widget_cover, R.drawable.widget_placeholder)
                }
                setOnClickPendingIntent(
                    R.id.widget_previous,
                    if (hasSong) {
                        serviceIntent(context, PlaybackService.ACTION_WIDGET_PREVIOUS, 11)
                    } else {
                        openAppPendingIntent(context)
                    }
                )
                setOnClickPendingIntent(
                    R.id.widget_play,
                    if (hasSong) {
                        serviceIntent(context, PlaybackService.ACTION_WIDGET_PLAY_PAUSE, 12)
                    } else {
                        openAppPendingIntent(context)
                    }
                )
                setOnClickPendingIntent(
                    R.id.widget_next,
                    if (hasSong) {
                        serviceIntent(context, PlaybackService.ACTION_WIDGET_NEXT, 13)
                    } else {
                        openAppPendingIntent(context)
                    }
                )
                setOnClickPendingIntent(R.id.widget_cover, openAppPendingIntent(context))
                setOnClickPendingIntent(R.id.widget_title, openAppPendingIntent(context))
                setOnClickPendingIntent(R.id.widget_artist, openAppPendingIntent(context))
            }
        }

        private fun loadArtwork(context: Context, ids: IntArray, url: String) {
            val app = context.applicationContext as MusicApplication
            pendingArtworkUrl = url
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(200)
                .target(object : Target {
                    override fun onSuccess(result: Image) {
                        if (url != pendingArtworkUrl) return
                        val bitmap = result.toBitmap().toSoftware()
                        lastArtworkUrl = url
                        lastArtwork = bitmap
                        val manager = AppWidgetManager.getInstance(context) ?: return
                        ids.forEach { id ->
                            val cover = RemoteViews(context.packageName, R.layout.widget_playback)
                            cover.setImageViewBitmap(R.id.widget_cover, bitmap)
                            manager.partiallyUpdateAppWidget(id, cover)
                        }
                    }
                })
                .build()
            app.imageLoader.enqueue(request)
        }

        private fun Bitmap.toSoftware(): Bitmap =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                config == Bitmap.Config.HARDWARE
            ) {
                copy(Bitmap.Config.ARGB_8888, false) ?: this
            } else {
                this
            }

        private fun serviceIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent =
            PendingIntent.getService(
                context,
                requestCode,
                Intent(context, PlaybackService::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        private fun openAppPendingIntent(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                10,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        /** The widget follows the language picked in Settings, not the system locale. */
        private fun localizedContext(context: Context): Context {
            val language = AppPreferences(context).appLanguage
            val config = Configuration(context.resources.configuration)
            config.setLocale(Locale.forLanguageTag(language.code))
            return context.createConfigurationContext(config)
        }
    }
}
