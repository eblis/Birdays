package com.eblis.whenwasit.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Screens of the app. Serializable so the back stack survives process death. */
@Serializable
sealed interface Route : NavKey

@Serializable
data object Home : Route

@Serializable
data class Detail(val recordId: Long) : Route

/** Adds a person when [recordId] is 0, otherwise edits it. */
@Serializable
data class Edit(val recordId: Long = 0) : Route

@Serializable
data object SettingsRoute : Route

@Serializable
data object Help : Route

@Serializable
data object Licenses : Route
