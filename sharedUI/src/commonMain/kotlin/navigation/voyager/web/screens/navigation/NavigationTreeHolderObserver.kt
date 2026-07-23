package navigation.voyager.web.screens.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow

/**
 * Turns on the whole URL-sync mechanism for [LocalNavigationTreeHolder]. Mount once, near the
 * root of the composition (see `App.kt`). Does two things:
 *
 * 1. Runs a single, long-lived `snapshotFlow` over
 *    `navigationTreeHolder.currentNavigators.map { it.items.map { it.key } }` for the lifetime of
 *    the composition. Because that lambda reads [NavigationTreeHolder.currentNavigators] itself
 *    (a Compose `State`) as well as each navigator's `.items`, Compose's snapshot system
 *    automatically re-tracks dependencies - including navigators that only appear on a later
 *    run - on every re-invocation, so this one flow reacts correctly to both a nested `Navigator`
 *    mounting/unmounting and any tracked navigator's stack changing, with no manual bookkeeping of
 *    "one flow per navigator" and no `LaunchedEffect` restart tied to the navigator list changing
 *    (a restart-based design previously let a stale collector's write race a newer one's).
 * 2. Subscribes to [WebHistoryController.addPopStateListener] (browser Back/Forward) for the
 *    lifetime of the composition, forwarding the resulting path to
 *    [NavigationTreeHolder.navigateTo].
 */
@Composable
fun NavigationTreeHolderObserver() {
    val navigationTreeHolder = LocalNavigationTreeHolder.current

    LaunchedEffect(Unit) {
        snapshotFlow {
            navigationTreeHolder.currentNavigators.map { navigator -> navigator.items.map { it.key } }
        }.collect {
            navigationTreeHolder.retryPendingNavigation()
            // retryPendingNavigation can synchronously mutate a navigator (via navigateTo ->
            // replaceAll), so the levels captured above may already be stale - re-read rather than
            // trust the pre-retry snapshot.
            val freshLevels = navigationTreeHolder.currentNavigators.map { navigator -> navigator.items.map { it.key } }
            navigationTreeHolder.onNavigatorsChanged(freshLevels)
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
