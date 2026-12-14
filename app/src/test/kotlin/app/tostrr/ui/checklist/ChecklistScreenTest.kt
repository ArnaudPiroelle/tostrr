package app.tostrr.ui.checklist

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.tostrr.domain.checklist.AnswerStatus
import app.tostrr.domain.checklist.Checklist
import app.tostrr.domain.checklist.ChecklistAnswer
import app.tostrr.domain.checklist.ChecklistLevel
import app.tostrr.domain.checklist.ChecklistScope
import app.tostrr.domain.checklist.ChecklistStep
import app.tostrr.domain.checklist.DeliveryChecklist
import app.tostrr.domain.order.VehicleModel
import app.tostrr.testing.TestGraph
import app.tostrr.testing.order
import app.tostrr.ui.theme.TostrrTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ChecklistScreenTest {
    @get:Rule val compose = createComposeRule()

    private val graph = TestGraph()
    private var closed = false

    private fun show() = compose.setContent {
        TostrrTheme {
            ChecklistScreen(
                orderReference = "RN1",
                onClose = { closed = true },
                viewModel = graph.checklistViewModel("RN1", RuntimeEnvironment.getApplication()),
            )
        }
    }

    private val scope = ChecklistScope(VehicleModel.MODEL_Y, ChecklistLevel.QUICK)
    private val steps = DeliveryChecklist.steps(scope)
    private val firstQuestion = steps.filterIsInstance<ChecklistStep.Question>().first()
    private val firstQuestionText = "Numéro VIN"

    private fun checklist(completedAt: Long?, cursor: Int, answers: Map<String, ChecklistAnswer> = emptyMap(), lockedAt: Long? = null) =
        Checklist("RN1", 0L, completedAt, cursor, answers, lockedAt, scope)

    @Test fun `starting goes, at the quick level, through the first section to its first question`() {
        graph.orders.orders.value = listOf(order("RN1", model = VehicleModel.MODEL_Y))
        show()

        compose.onNodeWithText("Parcours rapide").assertIsDisplayed()
        compose.onNodeWithText("Environ 20 min · 71 questions").assertIsDisplayed()
        compose.onNodeWithText("Commencer").performScrollTo().performClick()
        val started = graph.checklists.checklists.value.getValue("RN1")
        assertEquals(0, started.cursor)
        assertEquals(scope, started.scope)
        compose.onNodeWithText("Commencer").performScrollTo().performClick()

        // First question of the first section, in French (see robolectric.properties), with what to check under it.
        compose.onNodeWithText(firstQuestionText).assertIsDisplayed()
        compose.onNodeWithText("Le VIN lisible en bas du pare-brise, côté conducteur, doit être identique à celui du certificat d'immatriculation.").assertIsDisplayed()
    }

    @Test fun `another level can be picked before starting`() {
        graph.orders.orders.value = listOf(order("RN1", model = VehicleModel.MODEL_3))
        show()

        compose.onNodeWithText("Parcours rigoureux").performScrollTo().performClick()
        compose.onNodeWithText("Commencer").performScrollTo().performClick()

        assertEquals(
            ChecklistScope(VehicleModel.MODEL_3, ChecklistLevel.THOROUGH),
            graph.checklists.checklists.value.getValue("RN1").scope,
        )
    }

    @Test fun `a finished level offers the next one, which only adds its questions`() {
        graph.checklists.checklists.value = mapOf("RN1" to checklist(completedAt = 1L, cursor = steps.size))
        show()

        compose.onNodeWithText("Parcours complet").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("+33 questions · environ 20 min de plus").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Continuer avec ce parcours").performScrollTo().performClick()

        compose.waitForIdle()
        val extended = graph.checklists.checklists.value.getValue("RN1")
        assertEquals(ChecklistLevel.COMPLETE, extended.scope!!.level)
        assertEquals(steps.size, extended.cursor)
        assertNull(extended.completedAtEpochMs)
    }

    @Test fun `the last level offers nothing more`() {
        val thorough = ChecklistScope(VehicleModel.MODEL_Y, ChecklistLevel.THOROUGH)
        graph.checklists.checklists.value = mapOf("RN1" to Checklist("RN1", 0L, 1L, 0, emptyMap(), scope = thorough))
        show()

        compose.onNodeWithText("Continuer avec ce parcours").assertDoesNotExist()
    }

    @Test fun `answering records the answer and moves on`() {
        val cursor = steps.indexOf(firstQuestion)
        graph.checklists.checklists.value = mapOf("RN1" to checklist(completedAt = null, cursor = cursor))
        show()

        compose.onNodeWithText("J'ai vérifié 👍").performScrollTo().performClick()

        val checklist = graph.checklists.checklists.value.getValue("RN1")
        assertEquals(AnswerStatus.VERIFIED, checklist.answers[firstQuestion.question.id]?.status)
        assertEquals(cursor + 1, checklist.cursor)
    }

    @Test fun `a problem is reported with its comment and the checklist moves on`() {
        val cursor = steps.indexOf(firstQuestion)
        graph.checklists.checklists.value = mapOf("RN1" to checklist(completedAt = null, cursor = cursor))
        show()

        compose.onNode(hasSetTextAction()).performTextInput("Rayure sur le pare-brise")
        compose.onNodeWithText("Signaler un problème").performScrollTo().performClick()

        val checklist = graph.checklists.checklists.value.getValue("RN1")
        val answer = checklist.answers.getValue(firstQuestion.question.id)
        assertEquals(AnswerStatus.PROBLEM, answer.status)
        assertEquals("Rayure sur le pare-brise", answer.comment)
        assertEquals(cursor + 1, checklist.cursor)
    }

    @Test fun `the recap counts the problems reported`() {
        val problem = ChecklistAnswer(firstQuestion.question.id, AnswerStatus.PROBLEM, answeredAtEpochMs = 1L)
        graph.checklists.checklists.value = mapOf("RN1" to checklist(completedAt = 1L, cursor = 0, answers = mapOf(problem.questionId to problem)))
        show()

        compose.onNodeWithText("1 problème signalé").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Problème").performScrollTo().assertIsDisplayed()
    }

    @Test fun `locking a finished checklist asks first, then offers the report instead of changes`() {
        graph.checklists.checklists.value = mapOf("RN1" to checklist(completedAt = 1L, cursor = 0))
        show()

        compose.onNodeWithText("Verrouiller et créer le rapport").performScrollTo().performClick()
        compose.onNode(hasText("Verrouiller") and hasAnyAncestor(isDialog())).performClick()

        compose.waitForIdle()
        assertTrue(graph.checklists.checklists.value.getValue("RN1").locked)
        compose.onNodeWithText("Voir le rapport").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Partager le rapport").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Modifier la checklist").assertDoesNotExist()
    }

    @Test fun `a locked checklist's answers can't be opened to change them`() {
        graph.checklists.checklists.value = mapOf("RN1" to checklist(completedAt = 1L, cursor = 0, lockedAt = 2L))
        show()

        compose.onNodeWithText(firstQuestionText).performScrollTo().performClick()

        compose.onNodeWithText("J'ai vérifié 👍").assertDoesNotExist()
    }

    @Test fun `a question keeps every photo of its answer`() {
        val cursor = steps.indexOf(firstQuestion)
        val photos = listOf("/p/a.jpg", "/p/b.jpg")
        val answer = ChecklistAnswer(firstQuestion.question.id, AnswerStatus.VERIFIED, photoPaths = photos, answeredAtEpochMs = 1L)
        graph.checklists.checklists.value = mapOf("RN1" to checklist(completedAt = null, cursor = cursor, answers = mapOf(answer.questionId to answer)))
        show()

        compose.onNodeWithText("J'ai vérifié 👍").performScrollTo().performClick()

        assertEquals(photos, graph.checklists.checklists.value.getValue("RN1").answers.getValue(firstQuestion.question.id).photoPaths)
        assertTrue(graph.checklists.deletedPhotos.isEmpty())
    }

    @Test fun `a checklist started before the levels still shows its own questions`() {
        val legacy = DeliveryChecklist.steps(null).filterIsInstance<ChecklistStep.Question>().first()
        graph.checklists.checklists.value = mapOf("RN1" to Checklist("RN1", 0L, null, DeliveryChecklist.steps(null).indexOf(legacy), emptyMap()))
        show()

        compose.onNodeWithText("Le numéro VIN sur le pare-brise correspond-il au certificat d'immatriculation ?").assertIsDisplayed()
    }

    @Test fun `deleting a finished checklist asks first, then closes the screen`() {
        graph.checklists.checklists.value = mapOf("RN1" to checklist(completedAt = 1L, cursor = 0))
        show()

        compose.onNodeWithText("Supprimer la checklist").performScrollTo().performClick()
        compose.onNode(hasText("Supprimer") and hasAnyAncestor(isDialog())).performClick()

        compose.waitForIdle()
        assertNull(graph.checklists.checklists.value["RN1"])
        assertTrue(closed)
    }
}
