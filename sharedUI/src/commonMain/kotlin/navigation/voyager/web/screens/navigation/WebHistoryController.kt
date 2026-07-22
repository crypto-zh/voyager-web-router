package navigation.voyager.web.screens.navigation

/**
 * The only place in this package that touches real browser APIs (`window.location`, the History
 * API). Everything else - [parseRoute], [NavigationTreeHolder] - works with plain path strings
 * and Voyager screens, oblivious to the platform underneath.
 */
expect object WebHistoryController {

    /** The path the page was loaded/navigated with, e.g. `window.location.pathname`. */
    fun currentPath(): String

    /** Adds a new entry to browser history for [path] without reloading the page. */
    fun pushState(path: String)

    /** Overwrites the current history entry with [path] without reloading the page. */
    fun replaceState(path: String)

    /**
     * Subscribes to the browser's `popstate` event (Back/Forward buttons), invoking [listener]
     * with the path the browser just navigated to. Returns a function that removes the
     * subscription.
     */
    fun addPopStateListener(listener: (path: String) -> Unit): () -> Unit
}