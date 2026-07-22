package navigation.voyager.web.screens.navigation

import kotlinx.browser.window
import org.w3c.dom.events.Event

actual object WebHistoryController {

    actual fun currentPath(): String = window.location.pathname

    actual fun pushState(path: String) {
        window.history.pushState(null, "", path)
    }

    actual fun replaceState(path: String) {
        window.history.replaceState(null, "", path)
    }

    actual fun addPopStateListener(listener: (path: String) -> Unit): () -> Unit {
        val jsListener: (Event) -> Unit = { listener(window.location.pathname) }
        window.addEventListener("popstate", jsListener)
        return { window.removeEventListener("popstate", jsListener) }
    }
}