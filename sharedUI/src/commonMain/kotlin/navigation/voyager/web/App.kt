package navigation.voyager.web

import androidx.compose.runtime.*
import cafe.adriel.voyager.navigator.CurrentScreen
import cafe.adriel.voyager.navigator.Navigator
import navigation.voyager.web.screens.FirstScreen
import navigation.voyager.web.screens.LoginScreen
import navigation.voyager.web.screens.SecondScreen
import navigation.voyager.web.screens.SplashScreen
import navigation.voyager.web.screens.navigation.LocalNavigationTreeHolder
import navigation.voyager.web.screens.navigation.NavigationTreeHolder
import navigation.voyager.web.screens.navigation.NavigationTreeHolderObserver
import navigation.voyager.web.screens.navigation.WebHistoryController
import navigation.voyager.web.screens.navigation.parseRoute
import navigation.voyager.web.screens.navigation.routeRegistry
import navigation.voyager.web.screens.tab.TabScreen

private val rootRegistry = routeRegistry(FirstScreen(), SecondScreen(), TabScreen(), LoginScreen())

@Composable
fun App() {
    val initialPath = remember { WebHistoryController.currentPath() }
    val parsedRoute = remember(initialPath) { parseRoute(initialPath, rootRegistry, FirstScreen()) }

    // A gated deep link must not mount its target screen before the session check resolves -
    // only SplashScreen goes in the root Navigator, the actual target is resumed from there via
    // NavigationTreeHolder.resolveAuthGate(). Public routes keep today's behavior: they mount
    // straight away, no Splash flash.
    val startGated = parsedRoute.requiresAuth

    Navigator(
        screens = if (startGated) listOf(SplashScreen()) else parsedRoute.screensPerLevel.first()
    ) { navigator ->
        val navigationTreeHolder = remember(navigator) {
            NavigationTreeHolder(
                rootNavigator = navigator,
                rootRegistry = rootRegistry,
                fallbackRoute = FirstScreen(),
                initialPath = initialPath,
                startGated = startGated,
                loginPath = "/${LoginScreen().key}",
            )
        }
        CompositionLocalProvider(
            LocalNavigationTreeHolder provides navigationTreeHolder
        ) {
            NavigationTreeHolderObserver()
            CurrentScreen()
        }
    }
}
