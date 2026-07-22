package navigation.voyager.web.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import navigation.voyager.web.auth.AuthRepository
import navigation.voyager.web.screens.navigation.LocalNavigationTreeHolder
import navigation.voyager.web.screens.navigation.RouteNode

/**
 * Landing spot for a route that [navigation.voyager.web.screens.navigation.RouteNode.requiresAuth]
 * once [SplashScreen] finds no valid session. A real [RouteNode] (unlike [SplashScreen]) since
 * `/Login` is a legitimate URL to land on or refresh into on its own.
 */
class LoginScreen : Screen, RouteNode {

    override val key: ScreenKey
        get() = "Login"

    override fun create(remainingSegments: List<ScreenKey>): Screen = LoginScreen()

    @Composable
    override fun Content() {
        val navigationTreeHolder = LocalNavigationTreeHolder.current

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "This page requires an account")
            Button(
                onClick = {
                    AuthRepository.login()
                    navigationTreeHolder.completeLogin()
                }
            ) {
                Text(text = "Log in")
            }
        }
    }
}
