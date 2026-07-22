import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import navigation.voyager.web.App

@OptIn(ExperimentalComposeUiApi::class)
fun main() = ComposeViewport { App() }
