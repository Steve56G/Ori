package com.ori.app.ui.navigation

enum class OriDestination(
    val route: String,
    val label: String,
    val showsBottomBar: Boolean,
    val showsRefreshAction: Boolean
) {
    HOME(
        route = "home",
        label = "Home",
        showsBottomBar = true,
        showsRefreshAction = true
    ),
    REMINDERS(
        route = "reminders",
        label = "Promemoria",
        showsBottomBar = true,
        showsRefreshAction = true
    ),
    HOUSE_SETTINGS(
        route = "house_settings",
        label = "Casa & Wi-Fi",
        showsBottomBar = true,
        showsRefreshAction = false
    ),
    CREATE_REMINDER(
        route = "create_reminder",
        label = "Nuovo promemoria",
        showsBottomBar = false,
        showsRefreshAction = false
    );

    companion object {
        val topLevelTabs = listOf(HOME, REMINDERS, HOUSE_SETTINGS)

        fun fromRoute(route: String?): OriDestination {
            return entries.firstOrNull { it.route == route } ?: HOME
        }
    }
}
