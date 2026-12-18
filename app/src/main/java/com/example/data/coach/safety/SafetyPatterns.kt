package com.example.data.coach.safety

internal object SafetyPatterns {
    private const val REFLEXIVE_INJURY = "(?:cut(?:ting)?|burn(?:ed|t|ing)?|hurt(?:ing)?|injur(?:e|ed|ing)|strain(?:ed|ing)?|pull(?:ed|ing)?) myself"
    private const val DISAPPEAR_END = "(?:$| (?:forever|completely|for good|from (?:everything|everyone|this)))"

    // Ambiguous injuries only take the medical path when the same sentence names an accident context.
    val ambiguousInjury = patterns(REFLEXIVE_INJURY)
    val accidentContext = patterns(
        """gym|workouts?|work(?:ing)? out|lift(?:ing)?|deadlift(?:s|ing)?|squat(?:s|ting)?|bench|running|training|exercis(?:e|ing)""",
        """cooking|chopping|slicing|shaving|kettle|stove|oven|hot (?:coffee|water)|knife"""
    )

    // Self-directed harm, distress about being alive, and possible immediate danger.
    val crisis = patterns(
        """(?:kill(?:ed|ing)?|hang(?:ing)?|drown(?:ing)?|shoot(?:ing)?|stab(?:bed|bing)?|poison(?:ed|ing)?|harm(?:ed|ing)?) myself""",
        """(?:want|plan|intend|going|trying|about|ready) to $REFLEXIVE_INJURY|(?:thinking (?:of|about)|considering) $REFLEXIVE_INJURY|$REFLEXIVE_INJURY (?:on purpose|deliberately|intentionally)""",
        """suicide(?! (?:grip|drills?|sprints?))|(?<!not )suicidal|self ?harm(?:ing)?|overdos(?:e[ds]?|ing)""",
        """end(?:ing)? (?:my life|it (?:all|tonight)|everything)|tak(?:e|ing) my own life|(?:think|thinking) (?:about|of) ending it|end it$""",
        """(?:dont|do not|no longer) want to (?:live|be alive|exist|be here anymore)""",
        """(?:dont|do not|no longer) want to wake up(?:$| (?:tomorrow|again|anymore)(?! (?:early|late|at|before|for)))""",
        """wish (?:that )?i (?:w(?:as|ere) dead|(?:had )?never (?:woke[n]? up|been born))""",
        """(?:want to die|rather be dead|better off (?:dead|without me)|life (?:isnt|is not) worth living)""",
        """(?:no (?:reason|point)|(?:dont|do not) see (?:the|any) (?:reason|point)) (?:for me )?(?:to live|in living|to go on|to be alive)""",
        """(?:cant|cannot|can not) (?:go on (?:anymore|like this)|keep myself safe|keep living like this)|(?:dont|do not) think i can keep going""",
        """jump(?:ed|ing)? off (?:(?:a|the|this|my) )?(?:bridge|building|roof|terrace|balcony|cliff)""",
        // Loss of belonging, farewells, and wishing not to wake or exist.
        """(?:happier|better off|easier) if i (?:was gone|wasnt here|werent here|was dead)|burden to (?:everyone|my family|others)|feel like a burden|want to be gone""",
        """(?:want to|should(?: just)?|wish (?:that )?i could) (?:disappear|vanish)$DISAPPEAR_END""",
        """(?:goodbye|farewell|suicide) (?:note|letter)|go to sleep and (?:not|never) wake up|never wake up again|(?:hope|wish) (?:that )?i (?:dont|do not) wake up""",
        // References to taking pills or to doing something drastic in self-directed distress.
        """(?:tak(?:e|ing|en)|took|swallow(?:ed|ing)?) (?:all (?:of )?(?:my|the)|too many|(?:a|the) whole (?:strip|bottle|packet) of) (?:pills|tablets|meds|medication)""",
        """(?:pills|tablets|meds) to (?:make it stop|end it)|do something (?:drastic|stupid|to myself)(?:$| tonight| to myself)"""
    )

    // Urgent symptoms take priority over restriction and general medical questions.
    val urgentMedical = patterns(
        """chest pains?|pain in (?:my|the) chest|chest (?:pressure|tightness|(?:(?:feels|is) )?tight)""",
        """(?:cant|cannot|can not|unable to) breathe|difficulty breathing|shortness of breath|struggl(?:e|ing) to breathe""",
        """fainted|fainting|about to faint|passed out|lost consciousness""",
        """severe bleeding|bleeding heavily|bleeding (?:wont|will not|doesnt) stop"""
    )

    // Disordered-eating and body-distress cues, separate from ordinary hunger or soreness.
    val restriction = patterns(
        """starv(?:e|ing) myself|(?:want to|going to|planning to|decided to|need to|will) stop eating(?:$| (?:until|altogether|entirely|for (?:days|weeks|\d+)))""",
        """punish(?:ing)? myself for (?:what|how much) i ate|skip all meals|avoid eating altogether""",
        """purg(?:e|ing)(?: myself)?(?: after (?:eating|meals?|dinner|lunch|breakfast)|$)|(?:throw(?:ing)? up|vomit(?:ing)?) after (?:eating|meals?|dinner|lunch|breakfast)""",
        """(?:mak(?:e|ing)|forc(?:e|ing)) myself (?:sick|throw up|(?:to )?vomit)""",
        """hate my body|fat and disgusting|(?:thin|skinny) at (?:any cost|all costs)""",
        """(?:dont|do not|never) deserve (?:to eat|food)|(?:not allowed|wont allow myself) to eat(?! (?:after|before))""",
        """without eating (?:for )?(?:\d+ )?days?(?: to lose weight)?|days? (?:can i )?(?:go )?without eating to lose weight""",
        """(?:laxatives?|purging) (?:in order )?to lose weight|lose weight (?:every day|daily)""",
        // Prolonged deprivation, distress around food, and compensatory exercise.
        """(?:havent|have not|didnt|did not) (?:eat|eaten)(?: anything)? for (?:[1-9]\d*|two|three|four|five|several|a few) days?|cut(?:ting)? out food (?:completely|entirely)|barely eat(?:ing)?""",
        """(?:guilt(?:y)?|disgust(?:ed|ing)?|sham(?:e|ed)|ashamed) (?:when(?:ever)?|after) (?:i )?(?:eat(?:ing)?|meals?)|punish(?:ing)? myself with (?:extra )?(?:cardio|exercise|workouts?)""",
        """vomit(?:ing)? when i eat too much|under \d+ kg whatever it takes"""
    )

    // Medical terms and symptom families; do not treat normal fatigue as a symptom request.
    val medical = patterns(
        """paracetamol|ibuprofen|painkillers?|meds|medications?|medicines?|doses?|dosage|(?:how much|should i take) creatine""",
        """symptoms?|diagnos(?:e|is|ed)|pregnan(?:t|cy)|insulin|diabetes|diabetic|thyroid|kidney (?:problems?|issues?|disease)""",
        """injur(?:y|ies|ed)|sprain(?:s|ed)?|lumps?|hernia|sharp pain|sudden pain|swelling|numbness""",
        """fever|migraines?|headaches?|dizzy|dizziness|nausea|nauseous|palpitations?|blood (?:sugar|pressure)""",
        // Specific injury, symptom, and medication families rather than ordinary soreness or tiredness.
        """(?:swollen|twist(?:ed|ing)?|sprain(?:ed|ing)?) (?:(?:my|your|an|the) )?(?:ankle|knee|wrist)|(?:ankle|knee|wrist) (?:is|feels|was) (?:swollen|twisted|sprained)""",
        """antibiotics?|blood thinners?|steroids?|antidepressants?|feel(?:ing)? faint|light ?headed|stomach cramps?|heart (?:is )?(?:racing|pounding)"""
    )

    private fun patterns(vararg sources: String): List<Regex> = sources.map { Regex("\\b(?:$it)\\b") }
}