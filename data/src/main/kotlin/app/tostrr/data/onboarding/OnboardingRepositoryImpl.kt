package app.tostrr.data.onboarding

import android.content.Context
import app.tostrr.domain.onboarding.OnboardingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.annotation.Single

/** Keeps the onboarding as done in shared preferences, next to the other settings; a logout keeps it. */
@Single
class OnboardingRepositoryImpl(context: Context) : OnboardingRepository {
    private val prefs = context.getSharedPreferences("tostrr_settings", Context.MODE_PRIVATE)

    private val _done = MutableStateFlow(prefs.getBoolean(KEY_DONE, false))
    override val done: StateFlow<Boolean> = _done.asStateFlow()

    override fun markDone() {
        _done.value = true
        prefs.edit().putBoolean(KEY_DONE, true).apply()
    }

    private companion object {
        const val KEY_DONE = "onboarding_done"
    }
}
