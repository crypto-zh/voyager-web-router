package navigation.voyager.web.screens.navigation

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey

/**
 * A resolved path: the screen keys and the actual [Screen] instances for every navigator level,
 * outer (root) first.
 *
 * [requiresAuth] is true if any node resolved along the way (at any level) declared
 * [RouteNode.requiresAuth] - a screen buried three levels deep can gate the whole route just as
 * well as the root one.
 */
data class ParsedRoute(
    val levels: List<List<ScreenKey>>,
    val screensPerLevel: List<List<Screen>>,
    val requiresAuth: Boolean,
)

/**
 * Walks [path] through [rootRegistry], descending into a node's [RouteNode.nestedRegistry]
 * whenever it opens a nested level. Recurses to whatever depth the route tree actually has -
 * there's no fixed number of levels. Falls back to [fallback] for an empty or unrecognized path,
 * since a bad or stale URL must never crash the app.
 */
fun parseRoute(path: String, rootRegistry: RouteRegistry, fallback: RouteNode): ParsedRoute {
    val levels = mutableListOf<List<ScreenKey>>()
    val screensPerLevel = mutableListOf<List<Screen>>()

    var registry = rootRegistry
    var remaining = path.split("/").filter { it.isNotBlank() }
    var levelKeys = mutableListOf<ScreenKey>()
    var levelScreens = mutableListOf<Screen>()
    var requiresAuth = false

    while (remaining.isNotEmpty()) {
        val node = registry.resolve(remaining.first()) ?: break
        val childSegments = remaining.drop(1)

        levelKeys += node.key
        levelScreens += node.create(childSegments)
        requiresAuth = requiresAuth || node.requiresAuth
        remaining = childSegments

        if (node.opensNestedLevel) {
            levels += levelKeys
            screensPerLevel += levelScreens
            levelKeys = mutableListOf()
            levelScreens = mutableListOf()
            registry = node.nestedRegistry
        }
    }

    if (levelKeys.isNotEmpty()) {
        levels += levelKeys
        screensPerLevel += levelScreens
    }

    if (levels.isEmpty()) {
        levels += listOf(fallback.key)
        screensPerLevel += listOf(fallback.create(emptyList()))
    }

    return ParsedRoute(levels, screensPerLevel, requiresAuth)
}

/**
 * Inverse of [parseRoute]: flattens screen keys from every level back into a single path, e.g.
 * `[[TabScreen], [SecondTabScreen, InnerScreen]]` -> `/TabScreen/SecondTabScreen/InnerScreen`.
 * Used whenever navigation happens app-side (a button click) and the address bar needs updating.
 */
fun buildPath(levels: List<List<ScreenKey>>): String =
    "/" + levels.flatten().joinToString("/")

/**
 * Walks [levels] - screen keys already grouped by level, e.g. from tracked navigators rather than
 * a URL string - through [rootRegistry] the same way [parseRoute] walks a path, descending into a
 * node's [RouteNode.nestedRegistry] whenever it opens a nested level. Returns the deepest node
 * resolved this way, or null if any key along the way doesn't resolve.
 *
 * Used to tell whether [levels] is structurally complete: if the deepest node's
 * [RouteNode.opensNestedLevel] is true, a nested `Navigator` for it hasn't mounted (and
 * contributed its own level) yet - see [NavigationTreeHolder.onNavigatorsChanged].
 */
fun resolveDeepestNode(levels: List<List<ScreenKey>>, rootRegistry: RouteRegistry): RouteNode? {
    var registry = rootRegistry
    var node: RouteNode? = null
    for (levelKeys in levels) {
        for (key in levelKeys) {
            node = registry.resolve(key) ?: return null
        }
        node?.let { if (it.opensNestedLevel) registry = it.nestedRegistry }
    }
    return node
}
