package com.yertaypert.foodrescue

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.yertaypert.foodrescue.presentation.screens.BusinessSignUpScreen
import com.yertaypert.foodrescue.presentation.screens.BusinessSignUpUiState
import com.yertaypert.foodrescue.presentation.screens.LoginScreen
import com.yertaypert.foodrescue.presentation.screens.LoginUiState
import com.yertaypert.foodrescue.presentation.screens.SignUpScreen
import com.yertaypert.foodrescue.presentation.screens.SignUpUiState
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.util.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AuthScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun keyboardVisible() = compose.runOnUiThread {
        ViewCompat.getRootWindowInsets(compose.activity.window.decorView)
            ?.isVisible(WindowInsetsCompat.Type.ime()) == true
    }

    private fun waitForKeyboard(visible: Boolean) {
        compose.waitUntil(5000) { keyboardVisible() == visible }
    }

    @Test fun loginSubmitHidesKeyboardAndRevealsServerError() {
        var submitted = 0
        val state = mutableStateOf(LoginUiState(email = "guest@example.com", password = "wrong"))
        compose.setContent {
            FoodRescueTheme {
                LoginScreen(
                    uiState = state.value,
                    onEmailChange = { state.value = state.value.copy(email = it) },
                    onPasswordChange = { state.value = state.value.copy(password = it) },
                    onSubmit = { submitted++ },
                    onBack = {}, onForgotPassword = {}, onShowAuthDialog = {},
                    onDismissAuthDialog = {}, onRegisterUser = {}, onRegisterGiver = {}
                )
            }
        }
        val password = compose.onAllNodes(hasSetTextAction()).onLast()
        password.performClick()
        waitForKeyboard(true)
        password.performImeAction()
        waitForKeyboard(false)
        compose.runOnIdle { assertEquals(1, submitted) }
        compose.runOnIdle {
            state.value = state.value.copy(submitError = UiText.res(R.string.auth_error_invalid_credentials))
        }
        compose.onNodeWithText("Incorrect email or password.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Show password").assertExists()
    }

    @Test fun signUpSubmitHidesKeyboardAndRevealsProfileError() {
        val state = mutableStateOf(SignUpUiState(name = "Aidana", email = "aidana@email.com", password = "secret1"))
        compose.setContent {
            FoodRescueTheme {
                SignUpScreen(
                    uiState = state.value,
                    onNameChange = {}, onEmailChange = {}, onPasswordChange = {},
                    onSubmit = {}, onBack = {}, onLogin = {}
                )
            }
        }
        val password = compose.onAllNodes(hasSetTextAction()).onLast()
        password.performClick()
        waitForKeyboard(true)
        password.performImeAction()
        waitForKeyboard(false)
        compose.runOnIdle {
            state.value = state.value.copy(submitError = UiText.res(R.string.auth_profile_retry_save))
        }
        compose.onNodeWithText("Your account was created. Try saving your profile again.").assertIsDisplayed()
    }

    @Test fun businessSignUpSubmitHidesKeyboardAndRevealsError() {
        val state = mutableStateOf(
            BusinessSignUpUiState(
                businessName = "Golden Crumb", address = "14 Baker Street",
                email = "shop@example.com", password = "secret1"
            )
        )
        compose.setContent {
            FoodRescueTheme {
                BusinessSignUpScreen(
                    uiState = state.value,
                    onBusinessNameChange = {}, onBusinessTypeChange = {}, onAddressChange = {},
                    onEmailChange = {}, onPasswordChange = {}, onSubmit = {}, onBack = {}, onLogin = {}
                )
            }
        }
        val password = compose.onAllNodes(hasSetTextAction()).onLast()
        password.performClick()
        waitForKeyboard(true)
        password.performImeAction()
        waitForKeyboard(false)
        compose.runOnIdle {
            state.value = state.value.copy(submitError = UiText.res(R.string.auth_error_email_in_use))
        }
        compose.onNodeWithText("An account with this email already exists. Try logging in instead.").assertIsDisplayed()
    }
}
