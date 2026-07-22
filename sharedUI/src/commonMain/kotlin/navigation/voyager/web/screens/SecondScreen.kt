package navigation.voyager.web.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import navigation.voyager.web.screens.navigation.RouteNode
import navigation.voyager.web.screens.tab.TabScreen

class SecondScreen: Screen, RouteNode {

    override val key: ScreenKey
        get() = "SecondScreen"

    override fun create(remainingSegments: List<ScreenKey>): Screen = SecondScreen()

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Second Screen"
            )
            Button(
                onClick = {
                    navigator.pop()
                }
            ) {
                Text(
                    text = "Navigate Back"
                )
            }
            Button(
                onClick = {
                    navigator.replaceAll(TabScreen())
                }
            ) {
                Text(
                    text = "Navigate to TabScreen (current stack will be replaced)"
                )
            }
        }
    }
}