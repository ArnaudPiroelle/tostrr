package app.tostrr.domain.checklist.usecase

import app.tostrr.domain.checklist.ChecklistLevel
import app.tostrr.domain.checklist.ChecklistRepository
import org.koin.core.annotation.Factory

/** Takes a completed checklist on to [level], asking only the questions it adds. */
@Factory
class ExtendChecklistUseCase(private val repository: ChecklistRepository) {
    suspend operator fun invoke(ref: String, level: ChecklistLevel) = repository.extend(ref, level)
}
