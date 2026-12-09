package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data object AiChat : AppRoute

    @Serializable
    data object VideoMaker : AppRoute

    @Serializable
    data object VideoEditor : AppRoute

    @Serializable
    data object TypographyReel : AppRoute

    @Serializable
    data object InstagramConnect : AppRoute

    @Serializable
    data object AppBuilder : AppRoute
}
