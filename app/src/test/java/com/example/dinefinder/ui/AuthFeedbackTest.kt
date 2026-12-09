package com.example.dinefinder.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [28])
class AuthFeedbackTest {
    @get:Rule val compose = createComposeRule()

    @Test fun delayedLoginFailureIsVisibleAndPendingRequestDisablesActions() {
        val busy = mutableStateOf(false)
        val message = mutableStateOf<String?>(null)
        compose.setContent {
            WelcomeScreen(busy.value, message.value,
                onAuthenticate = { _, _, _ -> busy.value = true }, onGuest = {})
        }
        compose.onNodeWithText("Email address").performTextInput("person@example.test")
        compose.onNodeWithText("Password").performTextInput("test-password")
        compose.onNodeWithText("Continue").performScrollTo().performClick()
        compose.onNodeWithText("Continue as guest").assertIsNotEnabled()
        compose.runOnIdle {
            message.value = "The email or password is incorrect."
            busy.value = false
        }
        compose.onNodeWithText("The email or password is incorrect.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test fun createAccountSendsSignupInsteadOfSignin() {
        var signup = false
        compose.setContent {
            WelcomeScreen(false, null,
                onAuthenticate = { _, _, create -> signup = create }, onGuest = {})
        }
        compose.onNodeWithText("New here? Create an account").performScrollTo().performClick()
        compose.onNodeWithText("Email address").performTextInput("person@example.test")
        compose.onNodeWithText("Password").performTextInput("test-password")
        compose.onNodeWithText("Create account").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(signup) }
    }

    @Test fun credentialsUseDarkTextOnLightFieldsInDarkMode() {
        compose.setContent {
            com.example.dinefinder.ui.theme.DineFinderTheme(darkTheme = true) {
                WelcomeScreen(false, null, onAuthenticate = { _, _, _ -> }, onGuest = {})
            }
        }

        val fields = compose.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("person@example.test")
        fields[1].performTextInput("test-password")

        for (index in 0..1) {
            val layouts = mutableListOf<TextLayoutResult>()
            fields[index].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(DineInk, layouts.single().layoutInput.style.color)
        }
    }
}
