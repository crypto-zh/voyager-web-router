package navigation.voyager.web.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import navigation.voyager.web.auth.AuthRepository
import navigation.voyager.web.screens.navigation.LocalNavigationTreeHolder

/**
 * Root-level content shown instead of the deep-linked target while [AuthRepository.checkSession]
 * is in flight for a route that [navigation.voyager.web.screens.navigation.RouteNode.requiresAuth].
 *
 * Deliberately not a [navigation.voyager.web.screens.navigation.RouteNode]: it's never itself a
 * URL a user would land on or refresh into, only a transient gate - see
 * [navigation.voyager.web.screens.navigation.NavigationTreeHolder.resolveAuthGate].
 */
class SplashScreen : Screen {

    @Composable
    override fun Content() {
        val navigationTreeHolder = LocalNavigationTreeHolder.current

        LaunchedEffect(Unit) {
            val authorized = AuthRepository.checkSession()
            navigationTreeHolder.resolveAuthGate(authorized)
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
            Text(text = "Checking session...")
        }
    }
}
