package navigation.voyager.web.screens.navigation

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.lifecycle.DisposableEffectIgnoringConfiguration
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.CurrentScreen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.NavigatorContent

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

    Navigator(
        screens = listOf(screen),
        content = { navigator ->
            // Ignoring-configuration variant matches how Voyager's own internal disposal effects
            // are written (see NavigatorDisposableEffect) - deregistration always runs unconditionally
            // on a genuine dispose, no "did the host screen really leave" heuristic needed: Compose
            // only calls onDispose here when this Navigator truly leaves composition (confirmed via
            // Voyager's tab switching, which gives each tab a distinct keyed SaveableStateProvider
            // slot rather than reusing/blipping the same composition), and [addNestedNavigator]'s
            // parent-chain walk on the next mount self-heals the list regardless of ordering.
            DisposableEffectIgnoringConfiguration(navigator) {
                navigationTreeHolder.addNestedNavigator(navigator)
                onDispose {
                    navigationTreeHolder.removeNestedNavigator(navigator)
                }
            }
            content(navigator)
        },
    )
}
