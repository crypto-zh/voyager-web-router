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

    /**
     * Lets a level's host register a way to switch which child is active by root screen key -
     * needed for hosts like `TabScreen` where the active child (the tab) isn't its own URL
     * segment, so [navigateTo] can't tell "switch tabs" apart from "same key, nothing to do" by
     * comparing keys alone. Keyed by the host's *parent* navigator, mirroring how
     * [addNestedNavigator] locates a level by its parent. See the registration in `TabScreen`.
     */
    private val tabSwitchers = mutableMapOf<Navigator, (ScreenKey) -> Boolean>()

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

    /**
     * Registers a newly mounted nested `Navigator` as the level right after its nearest tracked
     * ancestor. Called by [AppNavigator].
     *
     * Walks [Navigator.parent] up from [navigator] instead of assuming its immediate parent is
     * itself a tracked level: some hosts - e.g. `TabNavigator` from Voyager itself - interpose
     * their own internal `Navigator` (used to track the active tab) that this tree never sees
     * registered, so the nearest *tracked* ancestor can be further up the chain.
     *
     * Truncates anything currently registered past that ancestor before appending - this is what
     * self-heals a switch between sibling navigators under the same parent (e.g. switching tabs):
     * the outgoing tab's `Navigator` may dispose after or before this one mounts depending on
     * Compose's exact ordering, so without this truncation a stale entry from the previous tab
     * could linger in [currentNavigators] alongside the new one.
     */
    fun addNestedNavigator(navigator: Navigator) {
        val trackedAncestor = generateSequence(navigator.parent) { it.parent }
            .firstOrNull { it in currentNavigators }
        val parentIndex = trackedAncestor?.let(currentNavigators::indexOf) ?: -1
        currentNavigators = currentNavigators.take(parentIndex + 1) + navigator
    }

    /**
     * Unregisters a nested `Navigator` that just left composition. Called unconditionally from
     * [AppNavigator]'s dispose - Compose only calls that when the `Navigator` genuinely leaves,
     * regardless of how many ancestors up the removal originated, so no extra "did it really
     * leave" check is needed here (see [AppNavigator]'s comment for why).
     */
    fun removeNestedNavigator(navigator: Navigator) {
        currentNavigators = currentNavigators - navigator
    }

    /**
     * Registers (or, passing null, unregisters) a way to switch [host]'s active child to whichever
     * one has [RouteNode.key] equal to the key passed into [switchTo]. [switchTo] must return
     * whether it actually performed a switch - see `TabScreen`'s registration.
     */
    fun registerTabSwitcher(host: Navigator, switchTo: ((ScreenKey) -> Boolean)?) {
        if (switchTo == null) tabSwitchers.remove(host) else tabSwitchers[host] = switchTo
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

        // Nothing to report if the keys are identical to the last observed state - covers, among
        // other things, the observer's very first collection on a fresh (non-gated) load, which
        // usually "changes" from nothing to the already-correct initial state. But "usually" isn't
        // "always": parseRoute's fallback/normalization can resolve a raw URL to the same levels
        // without it being the same STRING - e.g. loading bare "/" resolves to the same levels as
        // "/FirstScreen" (both fall back to FirstScreen), or a bare "/TabScreen" load resolves to
        // the same single level FirstTabScreen would once its own level mounts. Canonicalize the
        // address bar to match in that case - always a replace, never a push, since nothing was
        // actually appended, just re-labeled.
        if (levels == previousLevels) {
            if (path != WebHistoryController.currentPath()) WebHistoryController.replaceState(path)
            return
        }

        // A host whose deepest currently-known screen opens a nested level (e.g. TabScreen) always
        // mounts that nested Navigator right after - there's no stable state where such a screen is
        // showing without it. levels lagging one level behind that is purely a transient gap between
        // "host mounted" and "its nested Navigator registered" ([addNestedNavigator]), not a real
        // navigation the browser should ever see - if it did and the user came back to it later, the
        // app has no nested-level screen to restore and would just leave whatever was already
        // showing there untouched (stale).
        //
        // previousLevels is deliberately left untouched here (unlike the expectedPath branch above,
        // which intentionally updates it) - the eventual complete emission must be compared against
        // the last REAL settled state, not this transient one, so push-vs-replace below is classified
        // correctly. Concrete case: SecondScreen's "Navigate to TabScreen" button calls
        // navigator.replaceAll(TabScreen()) directly, bypassing navigateTo/expectedPath entirely -
        // without this guard, a bare "/TabScreen" (no tab segment) briefly becomes real and gets
        // written to history; if this branch also touched previousLevels, the *next* (complete)
        // emission would then wrongly look like a pure append against that transient baseline and
        // get pushed instead of replaced.
        if (resolveDeepestNode(levels, rootRegistry)?.opensNestedLevel == true) return

        // A level only counts as a "push" when it grew by pure appension - anything else
        // (pop, replace/replaceAll, a level disappearing) discards states that must not stay
        // reachable via the browser's Back button, so we overwrite instead of pushing.
        //
        // Switching tabs is a deliberate exception: it replaces a level's single screen with a
        // *different* single screen (the new tab's root - a fresh Navigator, see
        // AppTab/AppNavigator), which the generic rule above would otherwise classify as a
        // replace like any other single-screen swap. But unlike a real replaceAll (e.g.
        // SecondScreen's "Navigate to TabScreen" button, which explicitly discards its stack),
        // switching tabs shouldn't make the tab you were just on unreachable via Back - so treat
        // it as append-worthy instead. Recognized by: both the previous and current screen lists
        // at this level are single-item (a tab's own Navigator always starts fresh with just its
        // root screen) and this level's parent has a registered tab switcher.
        val isPureAppend = levels.indices.all { index ->
            val previous = previousLevels.getOrNull(index) ?: return@all true
            val current = levels[index]
            val isTabSwitch = current.size == 1 && previous.size == 1 && current != previous &&
                currentNavigators.getOrNull(index - 1)?.let { it in tabSwitchers } == true
            isTabSwitch || (current.size >= previous.size && current.subList(0, previous.size) == previous)
        }
        if (isPureAppend) WebHistoryController.pushState(path) else WebHistoryController.replaceState(path)
        previousLevels = levels
    }

    /**
     * Requests navigation to [path] - a popstate event or the initial load. Parses [path] via
     * [parseRoute] and, for every level whose current keys differ from the target, calls
     * `navigator.replaceAll(...)` - unless a [registerTabSwitcher] switcher is registered for that
     * level's parent, in which case switching tabs is delegated to it instead of forcing the
     * mismatched screen onto the wrong (currently active) tab's `Navigator`. If [path] resolves
     * deeper than [currentNavigators] currently goes - a not-yet-mounted nested `Navigator`, or a
     * tab switch that's only just been requested and hasn't mounted its own `Navigator` yet - the
     * remainder is remembered in [pendingPath] for [retryPendingNavigation] to finish once that
     * navigator mounts.
     */
    fun navigateTo(path: String) {
        val parsed = parseRoute(path, rootRegistry, fallbackRoute)
        val currentLevels = currentNavigators.map { navigator -> navigator.items.map { it.key } }

        if (currentLevels == parsed.levels) {
            pendingPath = null
            return
        }

        expectedPath = path
        var awaitingTabSwitch = false
        parsed.levels.forEachIndexed { index, targetKeys ->
            val navigator = currentNavigators.getOrNull(index) ?: return@forEachIndexed
            if (navigator.items.map { it.key } != targetKeys) {
                val switcher = currentNavigators.getOrNull(index - 1)?.let { tabSwitchers[it] }
                if (switcher != null && switcher(targetKeys.first())) {
                    // A fresh Navigator for the newly active tab is about to mount and register
                    // itself (replacing this one, see addNestedNavigator) - applying replaceAll to
                    // the outgoing tab's Navigator here would just corrupt it with the wrong tab's
                    // screen instead.
                    awaitingTabSwitch = true
                } else {
                    navigator.replaceAll(parsed.screensPerLevel[index])
                }
            }
        }
        pendingPath = if (awaitingTabSwitch || currentNavigators.size < parsed.levels.size) path else null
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
