package navigation.voyager.web.screens.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.combine

/**
 * Turns on the whole URL-sync mechanism for [LocalNavigationTreeHolder]. Mount once, near the
 * root of the composition (see `App.kt`). Does two things:
 *
 * 1. Whenever [NavigationTreeHolder.currentNavigators] changes (a nested `Navigator`
 *    mounts/unmounts), retries any navigation that was waiting on that level
 *    ([NavigationTreeHolder.retryPendingNavigation]), then subscribes to every navigator's
 *    screen-key stack via `snapshotFlow`/`combine` and forwards any change to
 *    [NavigationTreeHolder.onNavigatorsChanged].
 * 2. Subscribes to [WebHistoryController.addPopStateListener] (browser Back/Forward) for the
 *    lifetime of the composition, forwarding the resulting path to
 *    [NavigationTreeHolder.navigateTo].
 */
@Composable
fun NavigationTreeHolderObserver() {
    val navigationTreeHolder = LocalNavigationTreeHolder.current

    LaunchedEffect(navigationTreeHolder.currentNavigators) {
        navigationTreeHolder.retryPendingNavigation()

        val perNavigatorFlows = navigationTreeHolder.currentNavigators.map { navigator ->
            snapshotFlow { navigator.items.map { it.key } }
        }

        combine(perNavigatorFlows) { it.toList() }
            .collect { levels ->
                navigationTreeHolder.onNavigatorsChanged(levels)
            }
    }

    DisposableEffect(Unit) {
        val removePopStateListener = WebHistoryController.addPopStateListener { path ->
            navigationTreeHolder.navigateTo(path)
        }
        onDispose {
            removePopStateListener()
        }
    }
}
