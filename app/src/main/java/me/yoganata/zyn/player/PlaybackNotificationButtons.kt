package me.yoganata.zyn.player

import android.content.Context
import android.os.Bundle
import androidx.media3.session.CommandButton
import androidx.media3.session.SessionCommand
import me.yoganata.zyn.R

/**
 * Builds the notification buttons: previous, play/pause (added by Media3 in the
 * middle), next, favorite, and repeat. Previous and next use custom commands
 * because the app queue, not the session timeline, decides what plays next.
 * Icons come from Media3 so no extra drawables are packaged.
 */
object PlaybackNotificationButtons {

    fun build(
        context: Context,
        favorite: Boolean,
        repeat: RepeatOption
    ): List<CommandButton> = listOf(
        button(
            icon = CommandButton.ICON_PREVIOUS,
            action = PlaybackService.ACTION_PREVIOUS,
            label = context.getString(R.string.content_previous)
        ),
        button(
            icon = CommandButton.ICON_NEXT,
            action = PlaybackService.ACTION_NEXT,
            label = context.getString(R.string.content_next)
        ),
        button(
            icon = if (favorite) {
                CommandButton.ICON_HEART_FILLED
            } else {
                CommandButton.ICON_HEART_UNFILLED
            },
            action = PlaybackService.ACTION_TOGGLE_FAVORITE,
            label = context.getString(
                if (favorite) {
                    R.string.notification_favorite_remove
                } else {
                    R.string.notification_favorite_add
                }
            )
        ),
        button(
            icon = when (repeat) {
                RepeatOption.OFF -> CommandButton.ICON_REPEAT_OFF
                RepeatOption.ALL -> CommandButton.ICON_REPEAT_ALL
                RepeatOption.ONE -> CommandButton.ICON_REPEAT_ONE
            },
            action = PlaybackService.ACTION_CYCLE_REPEAT,
            label = context.getString(
                when (repeat) {
                    RepeatOption.OFF -> R.string.notification_repeat_off
                    RepeatOption.ALL -> R.string.notification_repeat_all
                    RepeatOption.ONE -> R.string.notification_repeat_one
                }
            )
        )
    )

    private fun button(icon: Int, action: String, label: String): CommandButton =
        CommandButton.Builder(icon)
            .setSessionCommand(SessionCommand(action, Bundle.EMPTY))
            .setDisplayName(label)
            .build()
}
