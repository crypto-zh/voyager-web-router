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

class InnerScreen: Screen, RouteNode {

    override val key: ScreenKey
        get() = "InnerScreen"

    override fun create(remainingSegments: List<ScreenKey>): Screen = InnerScreen()

    override val requiresAuth: Boolean get() = true

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column {
                Text("InnerScreen Content")
                Button(
                    onClick = {
                        navigator.pop()
                    }
                ) {
                    Text(
                        text = "Back"
                    )
                }
            }
        }
    }
}