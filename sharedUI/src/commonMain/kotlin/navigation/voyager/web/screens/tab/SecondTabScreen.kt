package navigation.voyager.web.screens.tab

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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

class SecondTabScreen: Screen, RouteNode {

    override val key: ScreenKey
        get() = "SecondTabScreen"

    override fun create(remainingSegments: List<ScreenKey>): Screen = SecondTabScreen()

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column {
                Text("SecondTab Screen Content")
                Button(
                    onClick = {
                        navigator.push(InnerScreen())
                    }
                ) {
                    Text(
                        text = "Navigate to InnerScreen"
                    )
                }
            }
        }
    }
}