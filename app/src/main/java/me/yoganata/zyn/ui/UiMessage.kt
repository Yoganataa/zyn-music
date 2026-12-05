package me.yoganata.zyn.ui

import androidx.annotation.StringRes

/**
 * Status message translated in the UI layer, not in the ViewModel.
 *
 * The ViewModel stores only the resource ID and its arguments so messages follow
 * the language selected by the user (Indonesian/English) without depending on
 * the Application locale.
 */
data class UiMessage(
    @StringRes val resId: Int,
    val args: List<Any> = emptyList()
)
