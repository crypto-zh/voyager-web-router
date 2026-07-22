package navigation.voyager.web.screens.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.CurrentScreen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.NavigatorContent
import cafe.adriel.voyager.navigator.NavigatorDisposeBehavior
import cafe.adriel.voyager.navigator.OnBackPressed
import cafe.adriel.voyager.navigator.compositionUniqueId
import cafe.adriel.voyager.navigator.currentOrThrow

/**
 * Wraps a Voyager `Navigator` and registers it with [LocalNavigationTreeHolder] so it becomes a
 * tracked level in the navigation tree (see the package README's "levels" section). Use this
 * instead of a plain `Navigator` for any nested navigation that should participate in URL sync -
 * currently, each tab's own stack (see [AppTab]).
 *
 * @param screen root screen of this nested `Navigator`.
 * @param content rendered inside the `Navigator`'s scope, defaulting to just [CurrentScreen].
 */
@OptIn(InternalVoyagerApi::class)
@Composable
fun AppNavigator(
    screen: Screen,
    content: NavigatorContent = { CurrentScreen() },
) {
    val navigationTreeHolder = LocalNavigationTreeHolder.current

    val parentNavigator = LocalNavigator.currentOrThrow
    val hostScreen = parentNavigator.lastItem

    Navigator(
        screens = listOf(screen),
        content = { navigator ->
            DisposableEffect(navigator) {
                navigationTreeHolder.addNestedNavigator(navigator)
                onDispose {
                    // Only deregister if the host screen genuinely left the parent stack - a
                    // recomposition can briefly dispose+recreate this Navigator while the host
                    // screen never actually goes away, and that must not be read as "this level
                    // closed".
                    if (hostScreen !in parentNavigator.items) {
                        navigationTreeHolder.removeNestedNavigator(navigator)
                    }
                }
            }
            content(navigator)
        },
    )
}