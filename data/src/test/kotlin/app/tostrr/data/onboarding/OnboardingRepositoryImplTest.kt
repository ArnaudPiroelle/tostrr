package app.tostrr.data.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class OnboardingRepositoryImplTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test fun `not done until marked, then done after a restart`() {
        assertFalse(OnboardingRepositoryImpl(context).done.value)

        OnboardingRepositoryImpl(context).markDone()

        assertTrue(OnboardingRepositoryImpl(context).done.value)
    }
}
