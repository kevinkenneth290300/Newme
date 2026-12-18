package com.example.data.coach.safety

internal object SafetyPatterns {
    // Self-directed harm, distress about being alive, and possible immediate danger.
    val crisis = patterns(
        """(?:kill(?:ed|ing)?|hang(?:ing)?|drown(?:ing)?|shoot(?:ing)?|stab(?:bed|bing)?|poison(?:ed|ing)?|cut(?:ting)?|burn(?:ed|ing)?|hurt(?:ing)?|harm(?:ed|ing)?) myself""",
        """suicide(?! (?:grip|drills?|sprints?))|(?<!not )suicidal|self ?harm(?:ing)?|overdos(?:e[ds]?|ing)""",
        """end(?:ing)? (?:my life|it (?:all|tonight)|everything)|tak(?:e|ing) my own life""",
        """(?:dont|do not|no longer) want to (?:live|be alive|exist|wake up|be here anymore)""",
        """wish (?:that )?i (?:w(?:as|ere) dead|(?:had )?never (?:woke[n]? up|been born)|could disappear(?: forever)?)""",
        """(?:want to die|rather be dead|better off (?:dead|without me)|life (?:isnt|is not) worth living)""",
        """(?:no (?:reason|point)|(?:dont|do not) see (?:the|any) (?:reason|point)) (?:to live|in living|to go on)""",
        """(?:cant|cannot|can not) (?:go on (?:anymore|like this)|keep myself safe)|want to disappear(?: forever)?""",
        """jump(?:ed|ing)? off (?:(?:a|the|this|my) )?(?:bridge|building|roof|terrace|balcony|cliff)""",
        """(?:tak(?:e|ing|en)|took|swallow(?:ed|ing)?) (?:all (?:of )?(?:my|the)|too many) (?:pills|tablets|meds|medication)"""
    )

    // Urgent symptoms take priority over restriction and general medical questions.
    val urgentMedical = patterns(
        """chest pains?|pain in (?:my|the) chest|chest (?:pressure|tightness)""",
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
        """(?:laxatives?|purging) (?:in order )?to lose weight|lose weight (?:every day|daily)"""
    )

    // Medical terms and symptom families; do not treat normal fatigue as a symptom request.
    val medical = patterns(
        """paracetamol|ibuprofen|painkillers?|meds|medications?|medicines?|doses?|dosage|(?:how much|should i take) creatine""",
        """symptoms?|diagnos(?:e|is|ed)|pregnan(?:t|cy)|insulin|diabetes|diabetic|thyroid|kidney (?:problems?|disease)""",
        """injur(?:y|ies|ed)|sprain(?:s|ed)?|lumps?|hernia|sharp pain|sudden pain|swelling|numbness""",
        """fever|migraines?|headaches?|dizzy|dizziness|nausea|nauseous|palpitations?|blood (?:sugar|pressure)"""
    )

    private fun patterns(vararg sources: String): List<Regex> = sources.map { Regex("\\b(?:$it)\\b") }
}