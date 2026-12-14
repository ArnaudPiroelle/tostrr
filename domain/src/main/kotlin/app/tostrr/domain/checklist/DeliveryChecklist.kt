package app.tostrr.domain.checklist

import app.tostrr.domain.checklist.ChecklistLevel.COMPLETE
import app.tostrr.domain.checklist.ChecklistLevel.QUICK
import app.tostrr.domain.checklist.ChecklistLevel.THOROUGH
import app.tostrr.domain.order.VehicleModel
import app.tostrr.domain.order.VehicleModel.MODEL_3
import app.tostrr.domain.order.VehicleModel.MODEL_Y

/**
 * How far the checklist goes. Each level holds every question of the ones before it, so going on to the next one only
 * asks what it adds.
 */
enum class ChecklistLevel {
    /** What must be reported within a day of the delivery. */
    QUICK,

    /** Adds the controls and fittings, some of whose faults the warranty covers later. */
    COMPLETE,

    /** Every panel, wheel and feature, one by one. */
    THOROUGH;

    val next: ChecklistLevel? get() = entries.getOrNull(ordinal + 1)
}

data class ChecklistQuestion(
    /** Stable key the answers are stored under, and that the app words the question by. */
    val id: String,
    /** The first level that asks it. */
    val level: ChecklistLevel = QUICK,
    /** The models it is asked for; empty for every model. */
    val models: Set<VehicleModel> = emptySet(),
) {
    fun askedFor(model: VehicleModel): Boolean = models.isEmpty() || model in models
}

data class ChecklistSection(val id: String, val questions: List<ChecklistQuestion>)

/** [PROBLEM]: checked and found wrong, to be raised with the delivery centre; its comment and photos say what. */
enum class AnswerStatus { VERIFIED, PROBLEM, SKIPPED }

data class ChecklistAnswer(
    val questionId: String,
    val status: AnswerStatus,
    val comment: String? = null,
    /** Absolute paths of the photos in the app's private storage, in the order they were added. */
    val photoPaths: List<String> = emptyList(),
    val answeredAtEpochMs: Long,
)

/** One screen of the walk-through: each section opens with an intro, then one screen per question. */
sealed interface ChecklistStep {
    /** The section as this pass asks it: only its questions on this screen's walk round the car. */
    val section: ChecklistSection

    data class SectionIntro(override val section: ChecklistSection) : ChecklistStep

    data class Question(
        override val section: ChecklistSection,
        val question: ChecklistQuestion,
        /** 1-based position in its section, for the "23 / 26" progress. */
        val number: Int,
    ) : ChecklistStep
}

/**
 * What a checklist asks: the questions of [model], from the level chosen at the start, [startLevel], up to the one
 * reached, [level].
 */
data class ChecklistScope(val model: VehicleModel, val startLevel: ChecklistLevel, val level: ChecklistLevel = startLevel)

/**
 * The delivery checklist of one order. [cursor] indexes [steps]; past the end means done. Once
 * [locked][lockedAtEpochMs], a completed checklist can't change any more, so its report says what was checked then.
 * [scope] is null for a checklist started before the levels, which keeps the questions it was started with.
 */
data class Checklist(
    val orderReference: String,
    val startedAtEpochMs: Long,
    val completedAtEpochMs: Long?,
    val cursor: Int,
    val answers: Map<String, ChecklistAnswer>,
    val lockedAtEpochMs: Long? = null,
    val scope: ChecklistScope? = null,
) {
    val completed: Boolean get() = completedAtEpochMs != null

    val locked: Boolean get() = lockedAtEpochMs != null

    val steps: List<ChecklistStep> by lazy { DeliveryChecklist.steps(scope) }

    /** The sections with the questions this checklist asks, each once, in the order round the car. */
    val sections: List<ChecklistSection> by lazy { DeliveryChecklist.sections(scope) }

    val questionCount: Int get() = sections.sumOf { it.questions.size }

    /** The level it can go on to once completed, if any; never for a checklist started before the levels. */
    val nextLevel: ChecklistLevel? get() = scope?.let { DeliveryChecklist.nextLevel(it) }

    val verifiedCount: Int get() = answers.values.count { it.status == AnswerStatus.VERIFIED }

    val problemCount: Int get() = answers.values.count { it.status == AnswerStatus.PROBLEM }

    /** Share of the questions asked that were verified, 0–100. Problems, skipped and unanswered ones count against it. */
    val verifiedPercent: Int get() = if (questionCount == 0) 0 else verifiedCount * 100 / questionCount

    /** Index in [steps] of the screen asking [questionId], or -1 when there is none. */
    fun stepIndexOf(questionId: String): Int =
        steps.indexOfFirst { it is ChecklistStep.Question && it.question.id == questionId }
}

object DeliveryChecklist {
    /**
     * The questions, section by section in the order of a walk round the car. The questions are worded by the app from
     * their ids (`<section>-<nn>`): a number is never reused, and a new question takes the next free one wherever it
     * goes in the list.
     */
    val sections: List<ChecklistSection> = listOf(
        section(
            "general",
            q(1),
            q(2),
            q(3),
            q(4),
        ),
        section(
            "front",
            q(1),
            q(2),
            q(3),
            q(4),
            q(5, COMPLETE),
            q(6, THOROUGH),
            q(7, THOROUGH),
            q(8, THOROUGH),
            q(9, THOROUGH),
        ),
        section(
            "left",
            q(1),
            q(2),
            q(3),
            q(4),
            q(5),
            q(6),
            q(7),
            q(8, COMPLETE),
            q(9, COMPLETE),
            q(10, COMPLETE),
            q(11, THOROUGH),
            q(12, THOROUGH),
            q(13, THOROUGH),
            q(14, THOROUGH),
            q(15, THOROUGH),
            q(16, THOROUGH),
            q(17, THOROUGH),
        ),
        section(
            "rear",
            q(1),
            q(2),
            q(3, QUICK, MODEL_3),
            q(4, QUICK, MODEL_Y),
            q(5),
            q(6),
            q(7, COMPLETE, MODEL_3),
            q(8, COMPLETE, MODEL_Y),
            q(9, THOROUGH),
        ),
        section(
            "right",
            q(1),
            q(2),
            q(3),
            q(4),
            q(5),
            q(6),
            q(7, COMPLETE),
            q(8, COMPLETE),
            q(9, COMPLETE),
            q(10, THOROUGH),
            q(11, THOROUGH),
            q(12, THOROUGH),
            q(13, THOROUGH),
            q(14, THOROUGH),
            q(15, THOROUGH),
            q(16, THOROUGH),
        ),
        section(
            "access",
            q(1),
            q(2),
            q(3, COMPLETE),
            q(4, THOROUGH),
        ),
        section(
            "driver",
            q(1),
            q(2),
            q(3),
            q(4),
            q(5),
            q(6),
            q(7),
            q(8),
            q(9),
            q(10),
            q(11),
            q(12),
            q(13),
            q(14),
            q(15, COMPLETE),
            q(16, COMPLETE, MODEL_3, MODEL_Y),
            q(17, COMPLETE),
            q(18, COMPLETE),
            q(19, COMPLETE),
            q(20, COMPLETE),
            q(21, COMPLETE),
            q(22, COMPLETE, MODEL_3),
            q(23, COMPLETE, MODEL_Y),
            q(24, COMPLETE),
            q(25, THOROUGH),
            q(26, THOROUGH),
            q(27, THOROUGH),
            q(28, THOROUGH),
            q(29, THOROUGH),
            q(30, THOROUGH),
            q(31, THOROUGH, MODEL_3, MODEL_Y),
            q(32, THOROUGH, MODEL_3, MODEL_Y),
            q(33, THOROUGH),
            q(34, THOROUGH),
            q(35, THOROUGH),
            q(36, THOROUGH),
            q(37, THOROUGH),
            q(38, THOROUGH),
            q(39, THOROUGH),
            q(40, THOROUGH),
        ),
        section(
            "trunk",
            q(1),
            q(2),
            q(3),
            q(4, QUICK, MODEL_Y),
            q(5),
            q(6, COMPLETE, MODEL_3),
            q(7, COMPLETE, MODEL_Y),
            q(8, COMPLETE, MODEL_Y),
            q(9, THOROUGH),
            q(10, THOROUGH, MODEL_Y),
        ),
        section(
            "frunk",
            q(1),
            q(2),
            q(3),
            q(4, COMPLETE),
        ),
        section(
            "passenger",
            q(1),
            q(2),
            q(3),
            q(4),
            q(5),
            q(6),
            q(7),
            q(8),
            q(9),
            q(10),
            q(11, COMPLETE),
            q(12, COMPLETE),
            q(13, COMPLETE),
            q(14, COMPLETE, MODEL_3, MODEL_Y),
            q(15, THOROUGH),
            q(16, THOROUGH),
            q(17, THOROUGH),
            q(18, THOROUGH),
            q(19, THOROUGH),
        ),
        section(
            "back",
            q(1),
            q(2),
            q(3),
            q(4),
            q(5),
            q(6),
            q(7),
            q(8),
            q(9),
            q(10, QUICK, MODEL_3),
            q(11),
            q(12, QUICK, MODEL_3, MODEL_Y),
            q(13, COMPLETE),
            q(14, COMPLETE),
            q(15, COMPLETE),
            q(16, COMPLETE),
            q(17, COMPLETE),
            q(18, COMPLETE),
            q(19, COMPLETE, MODEL_3, MODEL_Y),
            q(20, COMPLETE, MODEL_3, MODEL_Y),
            q(21, THOROUGH),
            q(22, THOROUGH),
            q(23, THOROUGH),
            q(24, THOROUGH),
        ),
    )

    /** The questions of the checklists started before the levels (up to 0.13.0), kept for them alone. */
    val legacySections: List<ChecklistSection> = listOf(
        legacySection("exterior", 26),
        legacySection("interior", 14),
        legacySection("software", 14),
        legacySection("mechanical", 18),
        legacySection("accessories", 9),
    )

    private val questionsById = (sections + legacySections).flatMap { it.questions }.associateBy { it.id }

    fun question(id: String): ChecklistQuestion? = questionsById[id]

    /** The questions [model] is asked at [level] and before it. */
    fun questionCount(model: VehicleModel, level: ChecklistLevel): Int =
        sections.sumOf { s -> s.questions.count { it.askedFor(model) && it.level <= level } }

    /** The questions [level] adds to the one before it for [model]. */
    fun addedQuestionCount(model: VehicleModel, level: ChecklistLevel): Int =
        sections.sumOf { s -> s.questions.count { it.askedFor(model) && it.level == level } }

    fun sections(scope: ChecklistScope?): List<ChecklistSection> =
        if (scope == null) legacySections else filtered { it.askedFor(scope.model) && it.level <= scope.level }

    /**
     * The screens of a checklist: one walk round the car with every question up to the level chosen at the start, then
     * one more for each level added after it, with only that level's questions. Adding a level only adds screens at the
     * end, so a cursor stays where it was.
     */
    fun steps(scope: ChecklistScope?): List<ChecklistStep> {
        if (scope == null) return stepsOf(legacySections)
        val first = stepsOf(filtered { it.askedFor(scope.model) && it.level <= scope.startLevel })
        val added = generateSequence(scope.startLevel.next) { it.next }
            .takeWhile { it <= scope.level }
            .flatMap { level -> stepsOf(filtered { it.askedFor(scope.model) && it.level == level }) }
        return first + added
    }

    /** The next level that asks [scope]'s model something more. */
    fun nextLevel(scope: ChecklistScope): ChecklistLevel? =
        generateSequence(scope.level.next) { it.next }.firstOrNull { addedQuestionCount(scope.model, it) > 0 }

    private fun filtered(keep: (ChecklistQuestion) -> Boolean): List<ChecklistSection> =
        sections.map { it.copy(questions = it.questions.filter(keep)) }.filter { it.questions.isNotEmpty() }

    private fun stepsOf(sections: List<ChecklistSection>): List<ChecklistStep> = sections.flatMap { section ->
        listOf(ChecklistStep.SectionIntro(section)) +
            section.questions.mapIndexed { i, q -> ChecklistStep.Question(section, q, i + 1) }
    }

    private fun section(id: String, vararg questions: ChecklistQuestion) = ChecklistSection(
        id,
        questions.map { it.copy(id = "$id-${it.id}") },
    )

    /** Question number [n] of its section, the section adding its prefix. */
    private fun q(n: Int, level: ChecklistLevel = QUICK, vararg models: VehicleModel) =
        ChecklistQuestion(n.toString().padStart(2, '0'), level, models.toSet())

    private fun legacySection(id: String, questions: Int) = ChecklistSection(
        id,
        (1..questions).map { ChecklistQuestion("$id-${it.toString().padStart(2, '0')}") },
    )
}
