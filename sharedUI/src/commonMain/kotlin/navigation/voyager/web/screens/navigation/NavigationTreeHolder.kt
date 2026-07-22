package navigation.voyager.web.screens.navigation

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.Navigator

/** Provides the single app-wide [NavigationTreeHolder] down the composition tree. */
val LocalNavigationTreeHolder = compositionLocalOf<NavigationTreeHolder> { error("NavigationTreeHolder not provided") }

/**
 * Singleton for the current navigation tree.
 *
 * Nesting is sequential (root -> nested -> nested-nested), so the registration order of
 * [currentNavigators] already matches the root-to-leaf order of the tree.
 *
 * @param rootNavigator the top-level Voyager `Navigator`, created once in `App.kt` and always
 * [currentNavigators]`[0]`.
 * @param rootRegistry the [RouteRegistry] used to resolve the outermost path segment; nested
 * segments are resolved through each matched node's own [RouteNode.nestedRegistry].
 * @param fallbackRoute node used by [parseRoute] when a path doesn't resolve to anything (bad or
 * stale URL), so navigation never throws.
 * @param initialPath the path the app was loaded/reloaded with.
 * @param startGated true if [initialPath] requires an authorized session
 * ([ParsedRoute.requiresAuth]) and the caller mounted [rootNavigator] with a Splash screen instead
 * of the real target - see [resolveAuthGate].
 * @param loginPath path to redirect to when [startGated] and the session turns out invalid.
 */
class NavigationTreeHolder(
    rootNavigator: Navigator,
    private val rootRegistry: RouteRegistry,
    private val fallbackRoute: RouteNode,
    initialPath: String,
    startGated: Boolean,
    private val loginPath: String,
) {

    /**
     * Flat, root-first list of every currently mounted `Navigator` (see "levels" in the package
     * README). Grows/shrinks via [addNestedNavigator]/[removeNestedNavigator] as nested
     * `Navigator`s mount/unmount.
     */
    var currentNavigators by mutableStateOf(listOf(rootNavigator))
        private set

    /** Snapshot of each level's screen keys as of the last [onNavigatorsChanged] call. */
    private var previousLevels: List<List<ScreenKey>> = listOf(rootNavigator.items.map { it.key })

    /**
     * Path a [navigateTo] call is still working towards because a deeper level (e.g. a tab's
     * nested navigator) hadn't mounted yet. Retried from [NavigationTreeHolderObserver] whenever
     * [currentNavigators] changes.
     */
    private var pendingPath: String? = null

    /**
     * Path we're currently reconciling towards because of an incoming popstate or the initial
     * load. While set, app-driven stack changes must not be reported back to the browser as a new
     * push - see [onNavigatorsChanged].
     */
    private var expectedPath: String? = null

    /**
     * Deep link the user actually asked for while it's gated behind Splash, or while parked on
     * Login waiting for the user to authenticate. Resumed by [resolveAuthGate]/[completeLogin].
     */
    private var authRedirectTarget: String? = if (startGated) initialPath else null

    init {
        if (startGated) {
            // Root is already showing SplashScreen (App.kt), not the parsed target - mark the
            // target path as "reconciling" so the Splash composing in doesn't get misread as an
            // app-driven navigation and pushed to the browser as "/SplashScreen".
            expectedPath = initialPath
        } else {
            navigateTo(initialPath)
        }
    }

    /** Registers a newly mounted nested `Navigator` as the next level. Called by [AppNavigator]. */
    fun addNestedNavigator(navigator: Navigator) {
        currentNavigators = currentNavigators + navigator
    }

    /** Unregisters a nested `Navigator` whose host screen actually left the parent stack. Called by [AppNavigator]. */
    fun removeNestedNavigator(navigator: Navigator) {
        currentNavigators = currentNavigators - navigator
    }

    /**
     * Called whenever any tracked navigator's stack changes (push/pop/replaceAll, whether
     * app-driven or from [navigateTo] reconciling). Decides whether that change needs to be
     * reflected in the browser's address bar/history, and if so how.
     */
    fun onNavigatorsChanged(levels: List<List<ScreenKey>>) {
        val path = buildPath(levels)

        val pending = expectedPath
        if (pending != null) {
            if (path == pending) expectedPath = null
            previousLevels = levels
            return
        }

        // A level only counts as a "push" when it grew by pure appension - anything else
        // (pop, replace/replaceAll, a level disappearing) discards states that must not stay
        // reachable via the browser's Back button, so we overwrite instead of pushing.
        val isPureAppend = levels.indices.all { index ->
            val previous = previousLevels.getOrNull(index) ?: return@all true
            val current = levels[index]
            current.size >= previous.size && current.subList(0, previous.size) == previous
        }
        if (isPureAppend) WebHistoryController.pushState(path) else WebHistoryController.replaceState(path)
        previousLevels = levels
    }

    /**
     * Requests navigation to [path] - a popstate event or the initial load. Parses [path] via
     * [parseRoute] and, for every level whose current keys differ from the target, calls
     * `navigator.replaceAll(...)`. If [path] resolves deeper than [currentNavigators] currently
     * goes (a not-yet-mounted nested `Navigator`), the remainder is remembered in [pendingPath]
     * for [retryPendingNavigation] to finish once that navigator mounts.
     */
    fun navigateTo(path: String) {
        val parsed = parseRoute(path, rootRegistry, fallbackRoute)
        val currentLevels = currentNavigators.map { navigator -> navigator.items.map { it.key } }

        if (currentLevels == parsed.levels) {
            pendingPath = null
            return
        }
        pendingPath = if (currentNavigators.size < parsed.levels.size) path else null

        expectedPath = path
        parsed.levels.forEachIndexed { index, targetKeys ->
            val navigator = currentNavigators.getOrNull(index) ?: return@forEachIndexed
            if (navigator.items.map { it.key } != targetKeys) {
                navigator.replaceAll(parsed.screensPerLevel[index])
            }
        }
    }

    /**
     * Re-attempts a navigation that was waiting on a deeper level to mount ([pendingPath]).
     * A no-op if nothing is pending. Called by [NavigationTreeHolderObserver] whenever
     * [currentNavigators] changes.
     */
    fun retryPendingNavigation() {
        val path = pendingPath ?: return
        navigateTo(path)
    }

    /**
     * Called by [navigation.voyager.web.screens.SplashScreen] once the async session check
     * resolves. Authorized: resumes to the originally requested [authRedirectTarget], reusing the
     * same navigateTo()/pendingPath machinery that already handles deep links into not-yet-mounted
     * nested navigators. Not authorized: redirects to Login, keeping authRedirectTarget around so
     * completeLogin() can send the user back where they meant to go.
     */
    fun resolveAuthGate(authorized: Boolean) {
        val target = authRedirectTarget ?: return
        if (authorized) {
            authRedirectTarget = null
            navigateTo(target)
        } else {
            navigateTo(loginPath)
            // Splash never touched the address bar (it matched expectedPath), but this redirect
            // genuinely diverges from it, so update it explicitly - a refresh on Login shouldn't
            // silently drop the user back into the gate for a URL they never actually saw.
            WebHistoryController.replaceState(loginPath)
        }
    }

    /**
     * Called by [navigation.voyager.web.screens.LoginScreen] once the user has authenticated. Resumes to whatever deep link
     * triggered the auth gate ([authRedirectTarget]), or `"/"` if the user landed on Login
     * directly rather than being redirected there.
     */
    fun completeLogin() {
        val target = authRedirectTarget ?: "/"
        authRedirectTarget = null
        navigateTo(target)
        WebHistoryController.replaceState(target)
    }
}
