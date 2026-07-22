package navigation.voyager.web.screens.navigation

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.tab.Tab
import cafe.adriel.voyager.navigator.tab.TabOptions

/**
 * Base class for tabs (see `FirstTab`/`SecondTab` in `TabScreen.kt`). Instead of rendering
 * [screen] directly, wraps it in [AppNavigator] so every tab gets its own nested `Navigator` and
 * stack (e.g. push/pop within the tab without leaving it), which is automatically registered as
 * another level in [NavigationTreeHolder] and kept in sync with the URL.
 *
 * @param tabOptions Voyager `Tab` metadata (index, title, icon).
 * @param screen root screen shown when this tab is first selected.
 */
abstract class AppTab(
    private val tabOptions: TabOptions,
    private val screen: Screen
): Tab {

    override val options: TabOptions
        @Composable
        get() = tabOptions

    /** [screen]'s key, used by `TabScreen.create(...)` to resolve a URL segment back to a tab. */
    val rootScreenKey: ScreenKey get() = screen.key

    @Composable
    override fun Content() {
        AppNavigator(screen)
    }
}