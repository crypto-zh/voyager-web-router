package navigation.voyager.web.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * Stand-in for a real token store. [isLoggedIn] is the cheap, synchronous "do we have a token at
 * all" check; [checkSession] is the expensive, async one a production app would run against the
 * backend (validate/refresh the token, and only then trust [isLoggedIn]) - that's the call
 * SplashScreen waits on before letting a gated deep link through.
 */
object AuthRepository {

    var isLoggedIn by mutableStateOf(false)
        private set

    suspend fun checkSession(): Boolean {
        delay(1200)
        return isLoggedIn
    }

    fun login() {
        isLoggedIn = true
    }

    fun logout() {
        isLoggedIn = false
    }
}
