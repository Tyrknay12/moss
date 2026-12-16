package dev.tyrknay.moss

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.tyrknay.moss.core.model.AuthMode
import dev.tyrknay.moss.core.ui.theme.MossTheme
import dev.tyrknay.moss.feature.auth.AuthContent
import dev.tyrknay.moss.feature.auth.AuthError
import dev.tyrknay.moss.feature.auth.AuthUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuthContentTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `connect is disabled until the form is valid`() {
        compose.setContent {
            MossTheme {
                AuthContent(
                    state = AuthUiState(),
                    onServerUrlChange = {},
                    onUsernameChange = {},
                    onSecretChange = {},
                    onAuthModeChange = {},
                    onToggleSecretVisible = {},
                    onSubmit = {},
                )
            }
        }
        compose.onNodeWithText("Moss").assertExists()
        compose.onNodeWithText("Connect").assertIsNotEnabled()
    }

    @Test
    fun `filled form submits and error is shown`() {
        var submitted = false
        compose.setContent {
            MossTheme {
                AuthContent(
                    state = AuthUiState(
                        serverUrl = "http://192.168.1.10:4533",
                        username = "demo",
                        secret = "secret",
                        error = AuthError.WRONG_CREDENTIALS,
                    ),
                    onServerUrlChange = {},
                    onUsernameChange = {},
                    onSecretChange = {},
                    onAuthModeChange = {},
                    onToggleSecretVisible = {},
                    onSubmit = { submitted = true },
                )
            }
        }
        compose.onNodeWithText("Wrong username or password.").assertExists()
        compose.onNodeWithText("Connect").assertIsEnabled().assertHasClickAction().performScrollTo().assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertTrue(submitted)
    }

    @Test
    fun `api key mode hides the username field`() {
        compose.setContent {
            MossTheme {
                AuthContent(
                    state = AuthUiState(authMode = AuthMode.API_KEY),
                    onServerUrlChange = {},
                    onUsernameChange = {},
                    onSecretChange = {},
                    onAuthModeChange = {},
                    onToggleSecretVisible = {},
                    onSubmit = {},
                )
            }
        }
        compose.onNodeWithText("Username").assertDoesNotExist()
        compose.onNode(hasSetTextAction() and hasText("API key")).assertExists()
    }

    @Test
    fun `password can be revealed`() {
        var toggled = false
        compose.setContent {
            MossTheme {
                AuthContent(
                    state = AuthUiState(serverUrl = "http://10.0.0.2:4533"),
                    onServerUrlChange = {},
                    onUsernameChange = {},
                    onSecretChange = {},
                    onAuthModeChange = {},
                    onToggleSecretVisible = { toggled = true },
                    onSubmit = {},
                )
            }
        }
        compose.onNodeWithContentDescription("Show password").assertHasClickAction().performScrollTo().assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertTrue(toggled)
    }
}
