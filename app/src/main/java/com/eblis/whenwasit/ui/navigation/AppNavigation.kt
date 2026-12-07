package com.eblis.whenwasit.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.ui.detail.DetailRoute
import com.eblis.whenwasit.ui.edit.EditRoute
import com.eblis.whenwasit.ui.info.HelpRoute
import com.eblis.whenwasit.ui.info.LicensesRoute
import com.eblis.whenwasit.ui.main.HomeRoute
import com.eblis.whenwasit.ui.settings.SettingsRoute as SettingsScreenRoute

/**
 * All screens of the app in one activity.
 *
 * @param openPerson opens a person's details; the activity may show an interstitial ad first
 */
@Composable
fun AppNavigation(backStack: NavBackStack<NavKey>, openPerson: (Person) -> Unit, onExit: () -> Unit) {
    val back: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else onExit() }

    NavDisplay(
        backStack = backStack,
        onBack = back,
        entryDecorators = listOf(
            // each screen keeps its own saved state and ViewModels while it's on the back stack
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<Home> {
                HomeRoute(
                    onOpenPerson = openPerson,
                    onAddPerson = { backStack.add(Edit()) },
                    onOpenSettings = { backStack.add(SettingsRoute) },
                )
            }
            entry<Detail> { route ->
                DetailRoute(
                    recordId = route.recordId,
                    onBack = back,
                    onEdit = { backStack.add(Edit(route.recordId)) },
                    onClose = { backStack.remove(route) },
                )
            }
            entry<Edit> { route -> EditRoute(recordId = route.recordId, onClose = { backStack.remove(route) }) }
            entry<SettingsRoute> {
                SettingsScreenRoute(onBack = back, onOpenHelp = { backStack.add(Help) }, onOpenLicenses = { backStack.add(Licenses) })
            }
            entry<Help> { HelpRoute(onBack = back) }
            entry<Licenses> { LicensesRoute(onBack = back) }
        },
    )
}
