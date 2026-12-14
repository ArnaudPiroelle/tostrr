package app.tostrr.domain.checklist

import app.tostrr.domain.checklist.ChecklistLevel.COMPLETE
import app.tostrr.domain.checklist.ChecklistLevel.QUICK
import app.tostrr.domain.checklist.ChecklistLevel.THOROUGH
import app.tostrr.domain.order.VehicleModel
import app.tostrr.domain.order.VehicleModel.MODEL_3
import app.tostrr.domain.order.VehicleModel.MODEL_S
import app.tostrr.domain.order.VehicleModel.MODEL_Y
import app.tostrr.domain.order.VehicleModel.UNKNOWN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeliveryChecklistTest {
    private fun ids(steps: List<ChecklistStep>) = steps.filterIsInstance<ChecklistStep.Question>().map { it.question.id }

    @Test fun `question ids are unique, old and new`() {
        val ids = (DeliveryChecklist.sections + DeliveryChecklist.legacySections).flatMap { s -> s.questions.map { it.id } }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun `each id is its section's name and a two-digit number`() {
        DeliveryChecklist.sections.forEach { section ->
            section.questions.forEach { assertTrue(it.id, it.id.matches(Regex("${section.id}-\\d{2}"))) }
        }
    }

    @Test fun `question counts per model and level`() {
        fun counts(model: VehicleModel) = ChecklistLevel.entries.map { DeliveryChecklist.questionCount(model, it) }
        assertEquals(listOf(71, 103, 149), counts(MODEL_3))
        assertEquals(listOf(71, 104, 151), counts(MODEL_Y))
        assertEquals(listOf(68, 93, 137), counts(MODEL_S))
    }

    @Test fun `a model the questions don't name only gets those of every model`() {
        val asked = DeliveryChecklist.sections(ChecklistScope(UNKNOWN, THOROUGH)).flatMap { it.questions }
        assertTrue(asked.all { it.models.isEmpty() })
        assertEquals(DeliveryChecklist.questionCount(UNKNOWN, THOROUGH), asked.size)
    }

    @Test fun `a model's own questions are asked only for it`() {
        val model3 = ids(DeliveryChecklist.steps(ChecklistScope(MODEL_3, THOROUGH)))
        val modelY = ids(DeliveryChecklist.steps(ChecklistScope(MODEL_Y, THOROUGH)))
        assertTrue("rear-03" in model3 && "rear-03" !in modelY)
        assertTrue("rear-04" in modelY && "rear-04" !in model3)
    }

    @Test fun `each level asks every question of the one before`() {
        listOf(MODEL_3, MODEL_Y, UNKNOWN).forEach { model ->
            val quick = ids(DeliveryChecklist.steps(ChecklistScope(model, QUICK))).toSet()
            val complete = ids(DeliveryChecklist.steps(ChecklistScope(model, COMPLETE))).toSet()
            val thorough = ids(DeliveryChecklist.steps(ChecklistScope(model, THOROUGH))).toSet()
            assertTrue(complete.containsAll(quick))
            assertTrue(thorough.containsAll(complete))
        }
    }

    @Test fun `a level started at once is one walk round the car`() {
        val steps = DeliveryChecklist.steps(ChecklistScope(MODEL_Y, COMPLETE))
        val intros = steps.filterIsInstance<ChecklistStep.SectionIntro>().map { it.section.id }
        assertEquals(DeliveryChecklist.sections.map { it.id }, intros)
        val front = steps.filterIsInstance<ChecklistStep.Question>().filter { it.section.id == "front" }
        assertEquals(listOf("front-01", "front-02", "front-03", "front-04", "front-05"), front.map { it.question.id })
        assertEquals(5, front.last().number)
    }

    @Test fun `a level added later only appends its own questions, in a second walk`() {
        val quick = DeliveryChecklist.steps(ChecklistScope(MODEL_Y, QUICK))
        val extended = DeliveryChecklist.steps(ChecklistScope(MODEL_Y, QUICK, COMPLETE))
        assertEquals(quick, extended.take(quick.size))
        val added = extended.drop(quick.size)
        assertTrue(added.first() is ChecklistStep.SectionIntro)
        assertTrue(ids(added).all { DeliveryChecklist.question(it)!!.level == COMPLETE })
        assertEquals(DeliveryChecklist.addedQuestionCount(MODEL_Y, COMPLETE), ids(added).size)
        // Each pass numbers its section's questions from 1, out of those it asks.
        val frontAdded = added.filterIsInstance<ChecklistStep.Question>().filter { it.section.id == "front" }
        assertEquals(listOf(1), frontAdded.map { it.number })
        assertEquals(1, frontAdded.single().section.questions.size)
    }

    @Test fun `the next level is offered until the last`() {
        val checklist = Checklist("RN1", 0, 1, 0, emptyMap(), scope = ChecklistScope(MODEL_3, QUICK))
        assertEquals(COMPLETE, checklist.nextLevel)
        assertEquals(THOROUGH, checklist.copy(scope = ChecklistScope(MODEL_3, QUICK, COMPLETE)).nextLevel)
        assertNull(checklist.copy(scope = ChecklistScope(MODEL_3, THOROUGH)).nextLevel)
        assertNull(checklist.copy(scope = null).nextLevel)
    }

    @Test fun `a checklist from before the levels keeps its 81 questions`() {
        val checklist = Checklist("RN1", 0, null, 0, emptyMap())
        assertEquals(81, checklist.questionCount)
        assertEquals(81 + 5, checklist.steps.size)
        assertEquals(30, checklist.stepIndexOf("interior-03"))
        assertEquals(-1, checklist.stepIndexOf("front-01"))
    }

    @Test fun `score counts only verified answers out of the questions asked`() {
        val scope = ChecklistScope(MODEL_Y, QUICK)
        val asked = DeliveryChecklist.sections(scope).flatMap { it.questions }
        val answers = asked.take(30).mapIndexed { i, q ->
            q.id to ChecklistAnswer(q.id, if (i < 22) AnswerStatus.VERIFIED else AnswerStatus.SKIPPED, answeredAtEpochMs = 0)
        }.toMap()
        val checklist = Checklist("RN1", 0, 1, 0, answers, scope = scope)
        assertEquals(71, checklist.questionCount)
        assertEquals(22, checklist.verifiedCount)
        assertEquals(30, checklist.verifiedPercent)
    }

    @Test fun `problems are counted apart and against the score`() {
        val scope = ChecklistScope(MODEL_3, QUICK)
        val answers = DeliveryChecklist.sections(scope).flatMap { it.questions }.take(10).mapIndexed { i, q ->
            q.id to ChecklistAnswer(q.id, if (i < 3) AnswerStatus.PROBLEM else AnswerStatus.VERIFIED, answeredAtEpochMs = 0)
        }.toMap()
        val checklist = Checklist("RN1", 0, 1, 0, answers, scope = scope)
        assertEquals(3, checklist.problemCount)
        assertEquals(7, checklist.verifiedCount)
        assertEquals(9, checklist.verifiedPercent)
    }
}
