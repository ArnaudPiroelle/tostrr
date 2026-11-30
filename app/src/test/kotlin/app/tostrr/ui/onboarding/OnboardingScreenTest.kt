package app.tostrr.ui.onboarding

import android.Manifest
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.tostrr.testing.TestGraph
import app.tostrr.ui.theme.TostrrTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class OnboardingScreenTest {
    @get:Rule val compose = createComposeRule()

    private val graph = TestGraph().apply {
        liveUpdates.promotionAllowed.value = false
        liveUpdates.systemAllows = false
    }

    @Before fun setUp() {
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun show() = compose.setContent { TostrrTheme { OnboardingScreen(viewModel = graph.onboardingViewModel()) } }

    @Test fun `the notifications step shows an example and asks with the footer's button`() {
        show()

        compose.onNodeWithContentDescription("Étape 1 sur 2").assertIsDisplayed()
        compose.onNodeWithText("Ne manquez aucune étape").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Glovis Lighthouse est à quai à Zeebrugge").assertIsDisplayed()
        compose.onNodeWithText("Activer les notifications").assertIsDisplayed()
    }

    @Test fun `later shows the Live Updates step, whose button opens the system setting`() {
        show()

        compose.onNodeWithText("Plus tard").performClick()
        compose.onNodeWithText("Suivez-la d'un coup d'œil").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Prochaine étape : Documents envoyés").assertIsDisplayed()
        compose.onNodeWithText("Autoriser les Live Updates").performClick()

        val opened = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, opened.action)
    }

    @Test fun `skipping both steps ends it for good`() {
        show()

        compose.onNodeWithText("Plus tard").performClick()
        compose.onNodeWithText("Plus tard").performClick()

        assertTrue(graph.onboarding.done.value)
    }
}
