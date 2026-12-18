package com.example.data.coach.nlu

import com.example.data.coach.CoachMood
import com.example.data.coach.nlu.CoachIntent.*
import com.example.data.model.ActivityKind
import com.example.data.nutrition.MealSlot
import com.example.data.repository.TrendWindow
import kotlin.math.roundToInt

class IntentRouter {
    fun route(input: String, names: UserNames = UserNames(), pending: Pending? = null): IntentMatch {
        val text = TextNormalizer.normalize(input)
        pending?.let { continuePending(text, names, it) }?.let { return it }
        val asksAboutRecords = readQuestion.containsMatchIn(text)
        val ranked = rules.asSequence().filter { it.pattern.containsMatchIn(text) }
            .filterNot { asksAboutRecords && it.intent.requiresConfirmation }
            .groupBy { it.intent }.mapNotNull { (_, matches) -> matches.maxByOrNull { it.weight } }
            .sortedByDescending { it.weight }
        val best = ranked.firstOrNull() ?: return IntentMatch(UNKNOWN, confidence = 0.0)
        val second = ranked.getOrNull(1)
        val ambiguous = best.weight < ACT || (second != null && second.weight >= ACT && best.weight - second.weight < 0.035)
        if (ambiguous) return IntentMatch(best.intent, confidence = minOf(best.weight, 0.72),
            alternatives = listOf(best.intent, second?.intent ?: HELP).distinct())
        val requestedQuest = if (best.intent == COMPLETE_QUEST) questQuery(text) else ""
        val quests = matchingQuests(requestedQuest, names)
        return fullMatch(best.intent, slots(best.intent, text).copy(quest = quests.singleOrNull()), best.weight, quests)
    }

    private fun slots(intent: CoachIntent, text: String): IntentSlots = when (intent) {
        MEAL_SUGGEST -> IntentSlots(mealSlot = when {
            Regex("\\b(?:breakfast|morning meal)\\b").containsMatchIn(text) -> MealSlot.BREAKFAST
            Regex("\\blunch\\b").containsMatchIn(text) -> MealSlot.LUNCH
            Regex("\\b(?:dinner|supper)\\b").containsMatchIn(text) -> MealSlot.DINNER
            Regex("\\b(?:snack|snacks|bite)\\b").containsMatchIn(text) -> MealSlot.SNACK
            else -> null
        })
        WEIGHT_TREND -> IntentSlots(window = when {
            Regex("\\b(?:3 months|90 days|quarter)\\b").containsMatchIn(text) -> TrendWindow.QUARTER
            Regex("\\b(?:month|30 days)\\b").containsMatchIn(text) -> TrendWindow.MONTH
            Regex("\\b(?:week|7 days)\\b").containsMatchIn(text) -> TrendWindow.WEEK
            else -> null
        })
        MISSED, MOOD_TREND -> IntentSlots(days = lookback(text), sinceMonday = "since monday" in text)
        NUTRITION_STATUS -> IntentSlots(metric = when {
            Regex("\\bprotein\\b").containsMatchIn(text) -> NutritionMetric.PROTEIN
            Regex("\\b(?:kcal|calories?)\\b").containsMatchIn(text) -> NutritionMetric.CALORIES
            Regex("\\b(?:water|hydration|drink)\\b").containsMatchIn(text) -> NutritionMetric.WATER
            Regex("\\b(?:sleep|slept|rest)\\b").containsMatchIn(text) -> NutritionMetric.SLEEP
            else -> null
        })
        LOG_WATER -> IntentSlots(date = date(text), ml = water(text))
        LOG_MOOD -> IntentSlots(date = date(text), mood = mood(text))
        LOG_SLEEP, LOG_WORKOUT -> IntentSlots(date = date(text), minutes = minutes(text))
        LOG_FOOD -> IntentSlots(date = date(text), food = foodName(text), protein = protein(text), kcal = calories(text))
        LOG_ACTIVITY -> IntentSlots(date = date(text), activity = activity(text), minutes = minutes(text))
        ADD_TASK -> IntentSlots(date = date(text), title = taskLead.replaceFirst(text, "").trim().takeIf(String::isNotEmpty))
        COMPLETE_QUEST -> IntentSlots(date = date(text))
        else -> IntentSlots()
    }

    private fun fullMatch(intent: CoachIntent, slots: IntentSlots, confidence: Double, choices: List<String> = emptyList()): IntentMatch {
        val missing = when (intent) {
            LOG_WATER -> MissingSlot.WATER.takeIf { slots.ml == null }
            LOG_MOOD -> MissingSlot.MOOD.takeIf { slots.mood == null }
            LOG_SLEEP, LOG_WORKOUT -> MissingSlot.MINUTES.takeIf { slots.minutes == null }
            LOG_FOOD -> when { slots.food == null -> MissingSlot.FOOD; slots.protein == null -> MissingSlot.PROTEIN; else -> null }
            COMPLETE_QUEST -> MissingSlot.QUEST.takeIf { slots.quest == null }
            LOG_ACTIVITY -> when { slots.activity == null -> MissingSlot.ACTIVITY; slots.minutes == null -> MissingSlot.MINUTES; else -> null }
            ADD_TASK -> MissingSlot.TITLE.takeIf { slots.title == null }
            else -> null
        }
        return IntentMatch(intent, slots, confidence, pending = missing?.let { Pending(intent, it, slots, choices) })
    }

    private fun continuePending(text: String, names: UserNames, pending: Pending): IntentMatch? {
        if (text.isBlank()) return null
        val slots = pending.slots
        var choices = emptyList<String>()
        val filled = when (pending.missingSlot) {
            MissingSlot.WATER -> slots.copy(ml = water(text) ?: numberOnly(text) ?: return null)
                .takeIf { waterAnswer.matches(text) } ?: return null
            MissingSlot.MINUTES -> slots.copy(minutes = minutes(text) ?: numberOnly(text) ?: return null)
                .takeIf { durationAnswer.matches(text) } ?: return null
            MissingSlot.MOOD -> slots.copy(mood = CoachMood.parse(text) ?: return null)
            MissingSlot.PROTEIN -> slots.copy(protein = protein(text) ?: shortProtein.find(text)?.groupValues?.get(1)?.let(::integer) ?: return null)
                .takeIf { proteinAnswer.matches(text) } ?: return null
            MissingSlot.ACTIVITY -> slots.copy(activity = activity(text)?.takeIf { text.split(' ').size <= 3 } ?: return null)
            MissingSlot.QUEST -> {
                choices = matchingQuests(text, UserNames(pending.questOptions.ifEmpty { names.quests }))
                if (choices.isEmpty()) return null
                slots.copy(quest = choices.singleOrNull())
            }
            MissingSlot.FOOD, MissingSlot.TITLE -> {
                if (rules.any { it.weight >= ACT && it.pattern.containsMatchIn(text) } || text.length > 80 || newSentence.containsMatchIn(text)) return null
                if (pending.missingSlot == MissingSlot.FOOD) slots.copy(food = foodName(text), protein = protein(text) ?: slots.protein,
                    kcal = calories(text) ?: slots.kcal) else slots.copy(title = text)
            }
        }
        return fullMatch(pending.intent, filled, 0.96, choices)
    }

    companion object {
        const val ACT = 0.75
        const val CLARIFY = 0.50
        private const val NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?"
        private const val WATER_UNIT = "ml|millilit(?:re|er)s?|l|lit(?:re|er)s?|glasses|glass"
        private const val TIME_UNIT = "h|hrs?|hours?|m|mins?|minutes?"
        private const val GRAMS = "g|grams?"
        private val waterQuantity = Regex("\\b($NUMBER)\\s*($WATER_UNIT)\\b")
        private val duration = Regex("\\b($NUMBER)\\s*($TIME_UNIT)\\b")
        private val proteinGrams = Regex("\\b($NUMBER)\\s*(?:$GRAMS)\\s*(?:of )?protein\\b|\\bprotein\\s*($NUMBER)\\s*(?:$GRAMS)\\b")
        private val kcal = Regex("\\b($NUMBER)\\s*(?:kcal|calories?|cals?)\\b")
        private val waterAnswer = Regex("($NUMBER)(?:\\s*(?:$WATER_UNIT)(?: of water)?)?")
        private val durationAnswer = Regex("$NUMBER(?:\\s*(?:$TIME_UNIT)(?: (?:and )?$NUMBER\\s*(?:$TIME_UNIT))?)?")
        private val proteinAnswer = Regex("(?:protein )?$NUMBER(?:\\s*(?:$GRAMS)(?: of)?(?: protein)?)?")
        private val shortProtein = Regex("^($NUMBER)(?:\\s*(?:$GRAMS))?$")
        private val readQuestion = Regex("^(?:what|which|how|did i|have i|am i|is|are|has my)\\b")
        private val newSentence = Regex("^(?:i|you|we|they|what|how|when|where|why|can|could|will|would|do|did|is|are)\\b")
        private val taskLead = Regex("^(?:(?:please |could you |can you )?)(?:add|create|make|put down) (?:a |1 time )?(?:task|quest|to do|checklist item)\\b(?: (?:called|named|to))?\\s*")
        private val questLead = Regex("^(?:i )?(?:mark(?:ed)?|complete(?:d)?|tick(?:ed)? off|check(?:ed)? off|done(?: with)?|finish(?:ed)?) (?:my |the )?(?:quest |task )?")
        private val tailDate = Regex("\\b(?:for )?(?:today|yesterday)$")
        private val foodLead = Regex("^(?:i )?(?:have )?(?:log|record|add|ate|eaten|had|consumed|tracked) (?:my |some )?(?:(?:meal|food|breakfast|lunch|dinner|snack)\\b\\s*)?")

        private data class Rule(val intent: CoachIntent, val weight: Double, val pattern: Regex)
        private fun rule(intent: CoachIntent, weight: Double, pattern: String) = Rule(intent, weight, Regex(pattern))
        private val rules = listOf(
            rule(UNDO, 0.99, """\b(?:undo|revert|take back|roll back|cancel (?:that|my last) (?:entry|log|change))\b"""),
            rule(ADD_TASK, 0.98, taskLead.pattern),
            rule(LOW_MOTIVATION, 0.98, """\b(?:unmotivated|demotivated|no motivation|low motivation|cannot be bothered|do not feel like (?:doing|starting)|lost my drive|hard to get started)\b"""),
            rule(LOG_MOOD, 0.96, """\b(?:(?:log|record|set|save|mark) (?:my )?mood|(?:feel(?:ing)?|felt|am|mood (?:is|as)) (?:very |really |a bit )?(?:tired|stressed|okay|good|great))\b|^(?:tired|stressed|okay|good|great)$"""),
            rule(LOG_WATER, 0.97, """\b(?:drank|drink|sipped|had|log|add|record|save)\b.*\b(?:water|hydration|litres?|liters?)\b|^water\s+\d"""),
            rule(LOG_SLEEP, 0.97, """\b(?:slept|(?:log|record|save) (?:my )?sleep|(?:got|had) (?:only |about )?\d+(?:\.\d+)?\s*(?:h|hrs?|hours?|minutes?) of sleep|\d+\s*(?:h|hrs?|hours?|minutes?) (?:of )?sleep)\b"""),
            rule(LOG_WORKOUT, 0.98, """\b(?:worked out|trained(?: (?:legs|arms|back|upper body|lower body))?|(?:finished|did|completed|log|record|save) (?:my |a |the )?(?:completed |finished )?(?:workout|gym|strength session)|gym session (?:done|finished))\b"""),
            rule(LOG_ACTIVITY, 0.96, """\b(?:walked|jogged|ran|cycled|swam|danced|went (?:for (?:a |my )?)?(?:run|walk|ride|walking|running|cycling|swimming)|(?:did|log|record|save) (?:my |some |a )?(?:activity|walk(?:ing)?|run(?:ning)?|yoga|cycling|swimming|dance|dancing))\b"""),
            rule(COMPLETE_QUEST, 0.91, questLead.pattern),
            rule(LOG_FOOD, 0.89, """^(?:i )?(?:have )?(?:ate|eaten|consumed)\b|\b(?:log|record|add|save) (?:my )?(?:meal|food|breakfast|lunch|dinner|snack)\b|\b(?:log|record|ate|had)\b.*\b(?:protein|kcal|eggs?|shake|dal|roti|curd|oats)\b"""),
            rule(HELP, 0.95, """^help$|\b(?:what can you do|what do you handle|how do i use|show (?:your |me the )?commands|what can i ask|guide me|supported commands|help me use)\b"""),
            rule(SMALLTALK, 0.94, """^(?:hi|hey|hello|namaste|good (?:morning|afternoon|evening)|thanks|thank you|cheers)(?: (?:there|a lot|so much|mate|friend|new me|coach))?$"""),
            rule(WORKOUT_TODAY, 0.91, """\b(?:rest day|(?:gym|workout|training|exercise) (?:plan|schedule|today|on the calendar|is planned)|(?:which|what) (?:is )?(?:my |the )?(?:lift|workout|gym session|training)|do i train|(?:strength|training) (?:is )?(?:scheduled|session today)|is (?:gym|strength) (?:on|scheduled))\b"""),
            rule(MEAL_SUGGEST, 0.91, """\b(?:(?:recommend|suggest|idea|ideas|recipe|recipes|pick)\b.*\b(?:meal|lunch|breakfast|dinner|supper|snack|food|eat|cook|protein|tiffin)|(?:meal|lunch|breakfast|dinner|supper|snack|tiffin) (?:idea|ideas|recipe|recipes|suggestion)|(?:what|which) (?:can|should|could) i (?:eat|cook|have)|(?:easy|simple|quick) to cook|recipe for a snack)\b"""),
            rule(WEIGHT_TREND, 0.91, """\b(?:weigh ins?|scale readings?|weight (?:trend|history|progress|graph|going|changing|from my logs)|weight is changing|(?:lost|gained|losing|gaining) (?:any |in )?weight|(?:recorded|current) weight|days of weight|how (?:is|has) (?:my |the )?weight)\b"""),
            rule(MISSED, 0.93, """\b(?:missed|miss this|overdue|skipped|did not (?:do|finish|complete)|have not (?:done|finished|completed)|what did i forget|past commitments left)\b"""),
            rule(STREAK_XP, 0.91, """\b(?:streaks?|xp|experience points|my (?:rank|level)|(?:which|what) level|level am i|days in a row)\b"""),
            rule(MOOD_TREND, 0.91, """\b(?:mood (?:trend|trends|pattern|history|records?|log|lately|this|last|over)|how (?:has my mood|have i been feeling)|moods? (?:since|for the|this|last))\b"""),
            rule(NUTRITION_STATUS, 0.90, """\b(?:nutrition status|(?:protein|water|calories|kcal|sleep|hydration) (?:today|left|remaining|total|logged|target|status)|(?:how much|how many|did i hit|did i drink|have i had|did i get|what is my total).*\b(?:protein|water|calories|kcal|sleep)|did i sleep enough)\b"""),
            rule(TODAY_PLAN, 0.88, """\b(?:today(?:s| is)? (?:plan|agenda|schedule|checklist|tasks|quests)|(?:today|daily) agenda|plan for today|what is (?:my |the )?(?:plan|agenda)|what(?: is| all)? (?:left|due|next|do i need to do)(?: for today| today)?|(?:tasks|quests|commitments) (?:are )?(?:due|left|lined up)|(?:remaining|pending) (?:tasks|quests|commitments)|(?:task|quest) list|show me (?:my |the )?(?:tasks|quests))\b"""),
            rule(NUTRITION_STATUS, 0.64, """\b(?:water|protein|hydration|calories)\b"""),
            rule(LOG_WATER, 0.62, """\b(?:water|hydration)\b"""),
            rule(MEAL_SUGGEST, 0.59, """\b(?:hungry|dinner|lunch|recipe|protein)\b"""),
            rule(WORKOUT_TODAY, 0.61, """\b(?:gym|workout|training)\b"""),
            rule(TODAY_PLAN, 0.55, """\b(?:plan|schedule|tasks)\b""")
        )

        private fun date(text: String): DateSlot? = when {
            Regex("\\b(?:tomorrow|last (?:week|month|year)|(?:2|[3-9]|[1-9]\\d+) days ago)\\b").containsMatchIn(text) -> DateSlot.UNSUPPORTED
            "yesterday" in text.split(' ') -> DateSlot.YESTERDAY
            "today" in text.split(' ') -> DateSlot.TODAY
            else -> null
        }

        private fun lookback(text: String): Int? {
            Regex("""\b(\d+) days\b""").find(text)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
            return when {
                Regex("\\b(?:this|last|past) week\\b").containsMatchIn(text) -> 7
                Regex("\\b(?:this|last|past) month\\b").containsMatchIn(text) -> 30
                else -> null
            }
        }

        private fun mood(text: String): CoachMood? = text.split(' ').asReversed().firstNotNullOfOrNull(CoachMood::parse)

        private fun activity(text: String): ActivityKind? = listOf(
            ActivityKind.WALKING to "walk(?:ed|ing)?", ActivityKind.RUNNING to "run(?:ning)?|ran|jog(?:ged|ging)?",
            ActivityKind.CYCLING to "cycl(?:e|ed|ing)|bik(?:e|ed|ing)|ride", ActivityKind.SWIMMING to "swim(?:ming)?|swam",
            ActivityKind.DANCING to "danc(?:e|ed|ing)", ActivityKind.YOGA to "yoga", ActivityKind.SPORTS to "sports?"
        ).firstOrNull { (_, pattern) -> Regex("\\b(?:$pattern)\\b").containsMatchIn(text) }?.first

        private fun water(text: String): Int? = waterQuantity.find(text)?.let { match ->
            val units = when (match.groupValues[2]) { "glass", "glasses" -> 250; "l", "litre", "litres", "liter", "liters" -> 1000; else -> 1 }
            amount(match.groupValues[1])?.times(units)?.roundToInt()
        }

        private fun minutes(text: String): Int? = duration.findAll(text).mapNotNull { match ->
            val units = if (match.groupValues[2].startsWith('h')) 60 else 1
            amount(match.groupValues[1])?.times(units)
        }.toList().takeIf { it.isNotEmpty() }?.sum()?.roundToInt()

        private fun protein(text: String): Int? = proteinGrams.find(text)?.groupValues?.drop(1)?.firstOrNull(String::isNotEmpty)?.let(::integer)
        private fun calories(text: String): Int? = kcal.find(text)?.groupValues?.get(1)?.let(::integer)
        private fun amount(text: String): Double? = text.replace(",", "").toDoubleOrNull()?.takeIf(Double::isFinite)
        private fun integer(text: String): Int? = amount(text)?.takeIf { it >= 0 && it <= Int.MAX_VALUE && it % 1 == 0.0 }?.toInt()
        private fun numberOnly(text: String): Int? = text.takeIf { Regex(NUMBER).matches(it) }?.let(::integer)

        private fun foodName(text: String): String? = foodLead.replaceFirst(text, "").let { kcal.replace(proteinGrams.replace(it, " "), " ") }
            .let { tailDate.replace(it.trim(), "") }.replace(Regex("\\b(?:with|and)\\s*$"), "")
            .replace(Regex("\\s+"), " ").trim().takeIf { it.any(Char::isLetter) }

        private fun questQuery(text: String): String = questLead.replaceFirst(tailDate.replace(text, "").trim(), "")
            .replace(Regex(" (?:as )?(?:done|complete|finished)$"), "").trim()

        private fun matchingQuests(query: String, names: UserNames): List<String> {
            val cleaned = canonicalQuest(query)
            if (cleaned.isEmpty()) return emptyList()
            val matches = names.quests.distinct().mapNotNull { title ->
                val candidate = canonicalQuest(title)
                val score = when {
                    cleaned == candidate -> 1.0
                    cleaned.length >= 4 && " $cleaned " in " $candidate " -> 0.9
                    else -> 1.0 - editDistance(cleaned, candidate).toDouble() / maxOf(cleaned.length, candidate.length)
                }
                if (score >= 0.82) title to score else null
            }.sortedWith(compareByDescending<Pair<String, Double>> { it.second }.thenBy { it.first })
            val best = matches.firstOrNull()?.second ?: return emptyList()
            return matches.filter { best - it.second <= 0.025 }.take(2).map { it.first }
        }

        private fun canonicalQuest(text: String) = TextNormalizer.normalize(text).split(' ').joinToString(" ") { word ->
            if (word.length >= 7 && word.endsWith("ing")) word.dropLast(3) else word
        }

        private fun editDistance(first: String, second: String): Int {
            var previous = IntArray(second.length + 1) { it }
            for ((firstIndex, firstChar) in first.withIndex()) {
                val current = IntArray(second.length + 1)
                current[0] = firstIndex + 1
                for ((secondIndex, secondChar) in second.withIndex()) {
                    current[secondIndex + 1] = minOf(current[secondIndex] + 1, previous[secondIndex + 1] + 1,
                        previous[secondIndex] + if (firstChar == secondChar) 0 else 1)
                }
                previous = current
            }
            return previous.last()
        }
    }
}