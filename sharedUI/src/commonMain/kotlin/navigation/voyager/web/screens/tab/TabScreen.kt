package navigation.voyager.web.screens.tab

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.CurrentTab
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.Tab
import cafe.adriel.voyager.navigator.tab.TabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import navigation.voyager.web.screens.navigation.AppTab
import navigation.voyager.web.screens.navigation.LocalNavigationTreeHolder
import navigation.voyager.web.screens.navigation.RouteNode
import navigation.voyager.web.screens.navigation.RouteRegistry
import navigation.voyager.web.screens.navigation.routeRegistry

class TabScreen(private val initialTab: AppTab = FirstTab) : Screen, RouteNode {

    override val key: ScreenKey
        get() = "TabScreen"

    override val opensNestedLevel: Boolean get() = true

    override val nestedRegistry: RouteRegistry
        get() = routeRegistry(FirstTabScreen(), SecondTabScreen(), InnerScreen())

    override fun create(remainingSegments: List<ScreenKey>): Screen {
        val tab = tabs.firstOrNull { it.rootScreenKey == remainingSegments.firstOrNull() } ?: FirstTab
        return TabScreen(tab)
    }

    @Composable
    override fun Content() {
        val navigationTreeHolder = LocalNavigationTreeHolder.current
        val parentNavigator = LocalNavigator.currentOrThrow

        TabNavigator(initialTab) { tabNavigator ->
            DisposableEffect(tabNavigator) {
                // The active tab isn't its own URL segment (see the package README), so
                // navigateTo() can't tell "switch tabs" apart from "same TabScreen key, nothing to
                // do" by comparing screen keys alone - this gives it a way to actually switch.
                navigationTreeHolder.registerTabSwitcher(parentNavigator) { targetRootKey ->
                    val target = tabs.firstOrNull { it.rootScreenKey == targetRootKey }
                    if (target == null || tabNavigator.current.key == target.key) {
                        false
                    } else {
                        tabNavigator.current = target
                        true
                    }
                }
                onDispose { navigationTreeHolder.registerTabSwitcher(parentNavigator, null) }
            }

            Scaffold(
                content = { innerPadding ->
                    Column(
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        PrimaryTabRow(
                            modifier = Modifier.padding(120.dp),
                            selectedTabIndex = tabNavigator.current.options.index.toInt(),
                            containerColor = Color.Transparent,
                            indicator = {},
                            divider = {},
                            tabs = {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(100.dp)
                                ) {
                                    TabNavigationRailItem(tab = FirstTab)
                                    TabNavigationRailItem(tab = SecondTab)
                                }
                            }
                        )
                        Box(Modifier.weight(1f)) {
                            CurrentTab()
                        }
                    }
                }
            )
        }
    }

    @Composable
    private fun TabNavigationRailItem(tab: Tab) {
        val tabNavigator = LocalTabNavigator.current
        val isSelected = tabNavigator.current.key == tab.key
        Text(
            modifier = Modifier
                .padding(start = 50.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    tabNavigator.current = tab
                },
            text = tab.options.title,
            color = if (isSelected) Color.DarkGray else Color.DarkGray.copy(alpha = 0.4f)
        )
    }
}

private val tabs: List<AppTab> get() = listOf(FirstTab, SecondTab)

object FirstTab : AppTab(
    tabOptions = TabOptions(index = 0u, title = "FirstTab"),
    screen = FirstTabScreen()
)

object SecondTab : AppTab(
    tabOptions = TabOptions(index = 0u, title = "SecondTab"),
    screen = SecondTabScreen()
)
