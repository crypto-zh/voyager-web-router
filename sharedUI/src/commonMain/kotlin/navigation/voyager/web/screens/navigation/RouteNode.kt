package navigation.voyager.web.screens.navigation

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey

/**
 * Lets a [Screen] describe how a URL segment turns back into it, and - if it hosts its own
 * nested Navigator - what registry resolves the segments belonging to that deeper level.
 * Implemented by the screen itself so routing knowledge lives next to the screen it describes,
 * not in a central table keyed by string comparisons.
 */
interface RouteNode {

    /**
     * URL segment identifying this node, e.g. `"SecondScreen"`. Doubles as the Voyager
     * [ScreenKey] used to compare navigator stacks in [NavigationTreeHolder].
     */
    val key: ScreenKey

    /**
     * Builds the concrete [Screen] instance for this node. Most screens ignore
     * [remainingSegments] and just return a new instance of themselves; a few - like `TabScreen`
     * - inspect them to decide which nested screen to construct (e.g. which tab to open).
     */
    fun create(remainingSegments: List<ScreenKey>): Screen

    /**
     * True if this screen hosts its own nested Voyager `Navigator`. When [parseRoute] resolves a
     * node with this set, it closes the current level, opens a new one, and continues resolving
     * the remaining path segments against [nestedRegistry].
     */
    val opensNestedLevel: Boolean get() = false

    /**
     * Nodes valid *inside* this screen's nested level (only consulted when [opensNestedLevel] is
     * true). An empty list is the correct default for any screen without a nested Navigator.
     */
    val nestedRegistry: RouteRegistry get() = emptyList()

    /**
     * Whether reaching this node requires an authorized session. Checked by [parseRoute] while
     * walking the path; if any node along the way is gated, the whole route is - see
     * [ParsedRoute.requiresAuth].
     */
    val requiresAuth: Boolean get() = false
}

/**
 * Screens valid at a single navigation level, looked up by [RouteNode.key]. A plain list is
 * enough: registries here are a handful of entries, so there's no real cost to a linear scan in
 * [resolve] versus wrapping it in a dedicated lookup type.
 */
typealias RouteRegistry = List<RouteNode>

/**
 * Builds a [RouteRegistry], failing fast if two nodes share a [RouteNode.key] - such a collision
 * would otherwise resolve silently to whichever node [resolve] happens to find first, silently
 * shadowing the other.
 */
fun routeRegistry(vararg nodes: RouteNode): RouteRegistry {
    val duplicateKeys = nodes.groupBy { it.key }.filterValues { it.size > 1 }.keys
    require(duplicateKeys.isEmpty()) { "Duplicate ScreenKey(s) in route registry: $duplicateKeys" }
    return nodes.toList()
}

/** Finds the node registered under [key], or null if the segment is unknown at this level. */
fun RouteRegistry.resolve(key: ScreenKey): RouteNode? = firstOrNull { it.key == key }