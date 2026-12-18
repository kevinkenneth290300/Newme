# Ask New Me

Open **Ask New Me** from Today. The coach works on the device's current day,
even when Today is showing a different date. It does not need a connection.
The conversation stays in memory while the app is open. **Clear chat** removes
the conversation, not any entries you confirmed. Read aloud uses an installed
offline voice when voice is enabled. There is no microphone or dictation.

## Questions and changes

The coach can read today's quests and meal plan, workouts, recent missed
commitments, weight trends, streak and XP, nutrition totals, and recent mood.
Meal ideas use your saved preferences and remaining targets. If you have not
confirmed a diet, the coach says that it is assuming vegetarian. If a calorie
total omits entries with no calorie value, it says the total is partial.

The coach can prepare a water, mood, sleep, food, workout, or activity log,
complete a quest, or add a one-time quest. A new task starts today; other
changes are limited to today or yesterday. It asks for missing amounts or
an exact quest title instead of guessing. For instance, "Record my completed
workout" asks for the duration before it offers **Confirm**.

**Cancel** saves nothing. **Undo** is available for 30 seconds after a coach
change. It does not overwrite a newer edit or erase earned XP, and there is no
redo. A new request after Undo follows the same reward rule as the app screen:
water, sleep, mood, quests, and workouts cannot award XP twice for the same
ledger key. A genuinely new food or activity row has its own ID and can earn
its own XP. Backup, restore, and reset block coach changes while in progress.

## Privacy and safety

The coach reads an allowlisted set of records and preferences. It cannot see
your cycle, journal, reflection text, reminders, backups, or unconfirmed
profile details. It does not create records to answer questions. It is not a
doctor and does not diagnose or advise on medicine.

The safety check runs before routing or any tool. When it flags a phrase, the
coach shows a fixed support reply instead of coaching or offering a write.
After a crisis or restriction cue, it keeps a gentler tone and hides weight
and calorie values for the rest of the session. **Need support?** is always
available and shows the help script without sending a message.

The check is an English-only keyword net, not clinical detection. It can miss
serious distress, restriction, and medical concerns. On the final untouched
30-row safety measurement, it caught 3 of 10 crisis, 0 of 4 restriction, and
0 of 4 medical cases; all 12 ordinary phrases remained ordinary. Green
regression tests do not mean the coach can reliably recognize a crisis.

## How it works

`SafetyGate` runs first, then `TextNormalizer` and `IntentRouter`. A confident
read goes to `CoachReads`, which returns typed facts or an explicit unknown.
`ResponseComposer` formats those facts using `CoachTemplates`. A confident
write produces a `ProposedAction`; only `CoachViewModel.confirm()` sends it to
`CoachActions` and the shared `UiWriteQueue`. `CoachContextBuilder` also exposes
a compact read-only snapshot for future consumers.

| Group | Intents |
| --- | --- |
| Read | `TODAY_PLAN`, `WORKOUT_TODAY`, `MEAL_SUGGEST`, `WEIGHT_TREND`, `MISSED`, `STREAK_XP`, `NUTRITION_STATUS`, `MOOD_TREND` |
| Confirmed write | `LOG_WATER`, `LOG_MOOD`, `LOG_SLEEP`, `LOG_FOOD`, `COMPLETE_QUEST`, `LOG_WORKOUT`, `LOG_ACTIVITY`, `ADD_TASK` |
| Conversation | `HELP`, `SMALLTALK`, `UNDO`, `LOW_MOTIVATION`, `UNKNOWN` |

Reply numbers are values or counts from tool results, or the named small-step
duration in `ComposerConstants`. Confirmations show values the user supplied.
The safety scripts alone contain the fixed support numbers. An unknown stays
unknown; chat does not fill in calories, a workout duration, or a date from a
factory default.

## Extending and testing

Add an intent and its typed slots in [CoachIntent.kt](../app/src/main/java/com/example/data/coach/nlu/CoachIntent.kt).
Add general routing signals and original training examples, then map a read
to a typed tool result or a write to an explicit proposal in
[RuleBrain.kt](../app/src/main/java/com/example/data/coach/RuleBrain.kt).
Keep confirmation and reward behavior in the existing repository paths. Keep
the held-out exam separate from training and report the first score before
adjusting general rules. Add numeric provenance and soft-mode coverage for
new result types; do not extend the coach's access to private data.

| Tests | What they verify |
| --- | --- |
| `SafetyGateTest`, `SafetyExamTest`, `SafetyExamRoundTwoTest` | Phrase regression, priority, false alarms, and fixed scripts |
| `IntentRouterTest`, `IntentRouterExamTest` | Normalization, fuzzy names, pending answers, training and held-out accuracy |
| `CoachContextTest`, `CoachReadsTest` | Read-only snapshots, JSON goldens, private-data exclusion, and historical misses |
| `ResponseComposerTest`, `RuleBrainTest` | Number provenance, tone, soft mode, and no tools on safety replies |
| `CoachActionsTest`, `CoachViewModelTest` | Confirmation, maintenance, undo, deadlines, and XP preservation |
| `CoachScreenTest`, `CoachScenariosTest`, `PrivacyContractTest` | UI flows, full conversations against Room, and offline app permissions |

See [STATUS.md](STATUS.md) for measured release checks and open device gates.