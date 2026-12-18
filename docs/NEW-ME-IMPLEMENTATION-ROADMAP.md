# NEW ME — Implementation Roadmap

> **STATUS (17 Dec 2026): Release A is built and tagged `v2.1` on branch `release-a` (checked against the code: Room schema 8, 90 passing tests recorded; its phone checklist is not run yet). Releases B and C have copy-paste prompts: `NEW-ME-RELEASE-B-PROMPTS.md` and `NEW-ME-RELEASE-C-PROMPTS.md`.**
> Decisions recorded 13 Dec 2026 (§2). Corrections made on 17 Dec after reading the live code are listed in §0.

## 0. Corrections log

| Date | What I wrote | What the code shows | Change |
|---|---|---|---|
| 17 Dec | Gap analysis finding 4 and R1.1: onboarding captures `workType`, wake/sleep slots, `difficultTimeOfDay`, `trainingFrequency`, `avoidedFoods`, `cookingSituation`, `mealPrepHabit`, and "nothing reads them". | I checked readers but not writers. The live seven-step onboarding (`OnboardingFlow.kt`) asks for none of them; they hold factory defaults for everyone. Only four Moment questions (reason, identity, work, foods) write profile fields. **No screen sets `dietaryPreference` at all**, so `MealSuggestions` has only ever produced its vegetarian variant. | R1.1 becomes "ask for diet and foods to avoid, then expose a typed `CoachProfile` of signals the app really collects". Factory-default fields are treated as unknown. R4.1 must ask for wake, sleep and work hours; it cannot be seeded. |
| 17 Dec | R1.6: suggest recalibrating targets when weight moves ≥ 2 kg. | Mifflin-St Jeor moves BMR by 10 kcal per kg. A 2 kg change shifts the calorie target by about 25–35 kcal and protein by about 3 g, which is noise. A material change (≥ 100 kcal) needs roughly 6–8 kg. The calorie target also cannot be edited anywhere. | R1.6 dropped as an automatic prompt. Replaced by an editable calorie target inside R1.3. |
| 17 Dec | Schema 9 pre-creates unused routine columns and adds `day_summary.caloriesIn`. | Releases D and E each bump the schema anyway, so pre-creating saves nothing and locks in names early. Calories for a day can be summed from existing tables. | Schema 9 now holds only what Release B uses: `protein_logs.calories`, `user_profile.dietConfirmed`, table `workout_plan_day`. |
| 17 Dec | R1.2 seeded from `IndianNutritionModels.kt`. | Two library entries fail a basic energy check: chicken lunch lists 440 kcal but its macros give about 308; chicken dinner lists 310 versus about 240. A second hard-coded meal set lives in `NewMeViewModel.applyIndianFoundationMeals()` and treats Vegan as vegetarian (it adds paneer and curd). | R1.2 unifies both paths behind one selector and adds an energy-consistency test for every catalogue entry. |
| 17 Dec | (not in the audit) | `GymScreen` passes `currentSession?.id ?: 1L` when adding an exercise; `exercise_logs` has no foreign key and `workoutExercises` is empty without a session. An exercise added before a session exists is saved against session 1 (another day) and does not appear. | Fixed inside R1.4a. |

| | |
|---|---|
| **Based on** | Audit of `836b6bb` (v2.0, Room schema 7), 13 Dec 2026 |
| **Companion** | `NEW-ME-FEATURE-GAP-ANALYSIS.md` (evidence for every claim here) |
| **Estimate basis** | One developer using GitHub Copilot, including tests; ±50 %; excludes waiting for devices. Order-of-magnitude, not a promise. |

**Complexity key:** `S` ≈ 0.5–1 day · `M` ≈ 1.5–3 days · `L` ≈ 3–6 days · `XL` ≈ 6–10 days.

> **REUSE FIRST. VERIFY SECOND. IMPROVE THIRD. DEVELOP ONLY WHAT IS MISSING.**

---

## 1. Principles

1. **Reuse first.** Every task names what it reuses. New code lives in new packages (`data/coach/`, `ui/coach/`, `CoachViewModel`); existing screens are extended, not replaced.
2. **Local-first by default.** The default build keeps **no `INTERNET` permission**. Anything that touches a network is opt-in, ships in a separate build variant, and sends the least data possible.
3. **Deterministic before generative.** Rules, templates and SQL come first. A language model, if you choose one, may only *phrase* results or route unclear requests.
4. **Grounded answers.** The coach states only what a tool returned; otherwise it says "I don't have that yet". It never invents personal history.
5. **The model never touches the database.** Reads go through a filtered `CoachContext`; writes go through validated `CoachTools` that reuse the existing reward ledger (XP once per event, undo never removes XP).
6. **Additive data changes only.** Released schemas are immutable; each new version has an additive migration, exported JSON and a migration test. Backups pick up new tables automatically (`BackupStore.kt:175,315`).
7. **Small shippable releases.** Each release ends with the full test suite and a two-phone smoke test.
8. **Protect private data.** Cycle data and journals are excluded from coach context, Alexa and any cloud request unless you switch them on, per feature. Weight and mood are excluded from Alexa by default (D6); the on-device coach uses them because your example questions need them.

---

## 2. Decisions

### 2.1 Recorded (your answers, 13 Dec 2026)

| ID | Your decision | Effect on this roadmap |
|---|---|---|
| D1 | **B** — offline default build; optional connected build | The installed app stays offline (no `INTERNET`). The connected variant (R6.3) is built only if you later approve a network feature. A minimal "no `INTERNET` in the default build" test is pulled forward into Release A (R0.5). |
| D2 | **B** — rules first; investigate on-device AI later | R2 is the coach. All of R5 is **deferred**: the device spike (R5.2) happens only after Release C has been in use, and needs D7. No model and no cloud key for now. |
| D3 | **Tier 0 now; investigate Tier 1b later** | R6.0 starts now (no code; step-by-step guide in `NEW-ME-ALEXA-TIER0-GUIDE.md`). R6.1–R6.8 are deferred until after Release C. Tier 1b already includes Tier 1a's voice logging (shared plumbing). Tier 2 (R6.7) and R6.9 are not planned. |
| D5 | **Balanced tone; at most 3 nudges per day; quiet hours 22:00–07:00** | Matches today's defaults (Balanced tone and 22:00–07:00 quiet hours already exist). The 3-per-day cap is built in R4.8; until then the app sends no coach-originated nudges. The weekly review stays "first app open after Sunday 18:00" unless you change it. |
| D6 | **Exclude cycle data, journal and personal weight/mood information from Alexa by default** | Enforced by a "forbidden fields" test (R6.5) and by leaving `LogMood` and any weight intent out of the default Alexa model (R6.6). None of these categories appears in an Alexa snapshot, speech, log or reason code unless you switch it on per item. |
| D9 | **Defer the visual redesign until core functionality is stable** | Earlier Phase 3 packages C–F (poster art, medal badges, Today/Moments/Progress redesign, Plan/Gym redesign, clean-up) are parked. Their packages A and B are Release A here (R0.x). Proposed meaning of "stable": Releases A–C installed on both phones and used for two weeks with no open data-integrity or crash bug — tell me if you want a different bar. |

### 2.2 How I applied your answers — please check these assumptions
1. **D6 is about Alexa.** For the on-device coach, weight and mood *are* used (your own example questions need them). I keep **cycle data and the journal out of the coach context** unless you switch them on, and out of any cloud or model request by default. If you want cycle data available to the coach, say so.
2. **D3:** "investigate Tier 1b" covers Tier 1a too, because voice logging and the briefing share the same gateway and sync code.
3. **D8 (Health Connect)** was not asked. The audit found **no user-facing Health Connect claim** — only a dormant table, DAO and repository function (`ui/` and `strings.xml` never mention it) — so nothing is built or removed. The table stays (released schemas are additive-only). Revisit whenever you want it.
4. **Slice:** Release A is identical in the lean and the full plan, so we start there. "Lean v1 or full core" is decided after Release C.
5. **D4 (gateway host) and D7 (devices and accounts)** are needed only for the deferred spikes (R5.2, R6.1).

### 2.3 Still open — none blocks Release A
D4 gateway host · D7 phone, Echo and account details · D8 Health Connect · Lean v1 versus full core · the exact meaning of "stable" in D9.

### 2.4 Options as originally offered (for the record)

**D1 · Privacy contract.** Your README promises "private, offline … no accounts, analytics, synchronization, automatic upload".
- (a) Stay offline forever — no Alexa skill, no cloud model. (Alexa routines that use no New Me data are still possible.)
- (b) **Recommended:** the app you install stays offline (no `INTERNET` permission). An optional **connected variant** — same application ID and signing key, so it upgrades in place — adds network features you switch on one by one. The operating system then *enforces* the promise on the default build.
- (c) One build with `INTERNET` always present and on/off switches — rejected: the guarantee is only a promise.
- *Consequence of (b):* adds R6.3 (the variant) and an automated manifest test (R7.1).

**D2 · AI engine.** (a) Rules only (R2). (b) **Recommended:** rules first; after the one-day device spike (R5.2) decide whether to add *one* on-device model on the phones that support it. (c) Also allow your own paid cloud key in the connected variant (never a free tier; cycle data and journal excluded).

**D3 · Alexa depth.**
- **Tier 0 — recommended now:** native Alexa Routines only (lights, fixed-text announcements, an "I'm leaving" phrase). No code; nothing from New Me leaves the phone.
- Tier 1a: a private skill for **voice logging only** ("I finished my workout"); no plan data stored in the cloud.
- Tier 1b: also a morning briefing and today's schedule from a small snapshot (24–48 hour TTL, only items you mark "share with Alexa").
- Tier 2: also a short accountability dialogue.
- Decide 1a/1b/2 after the R6.1 spike. Amazon has withdrawn free managed hosting, so every tier above 0 needs a backend you own.

**D4 · Where the gateway lives** (Tier 1 and above only). (a) **Recommended:** your own AWS Lambda + DynamoDB in an account with a payment method on file and budget alarms — the free tier covers this scale and Lambda needs no certificate or signature code. (b) A home PC or Raspberry Pi behind a Cloudflare named tunnel — needs a domain, PC uptime and your own request verification. *Alexa-hosted skills can no longer be created (since 8 Dec 2026).*

**D5 · Coaching defaults.** Balanced tone (exists); nudge budget of 3 per day; quiet hours 22:00–07:00 (exists); weekly review offered on the first app open after Sunday 18:00. Confirm or change.

**D6 · Sensitive data.** Cycle data excluded from the coach, Alexa and any cloud by default; journal excluded from the cloud by default; weight, mood and journal never spoken by Alexa by default. Confirm.

**D7 · Devices and accounts.** Your phone and your friend's (make, model, Android version, RAM), your Echo model(s), the Amazon account and region (amazon.in?), whether you share a household, and whether an always-on PC exists. These decide R5.2, R6.1 and your friend's access path.

**D8 · Health Connect.** Build it (read steps, sleep and weight on-device; no cloud) or remove the unfinished scaffold.

**D9 · Visual redesign (earlier Phase 3 packages C–F).** Run alongside, defer until Release C ships, or drop. Recommended: packages A and B now (they are R0 here), then alternate, and never edit Today or Moments in both streams at once.

---

## 3. Target architecture (minimal)

```
Chat UI · voice in (new)          ui/coach/ + CoachViewModel (new; NewMeViewModel stays untouched)
        │
        ▼
CoachService (new, data/coach/)
  1 IntentRouter      rules first; optional model later (CoachBrain interface)
  2 CoachContext      read-only, filtered, size-bounded snapshot of today + recent history + memory
  3 CoachTools        typed, validated read/write wrappers; idempotency key per call
  4 ResponseComposer  tone-aware templates; every figure comes from tool results
  5 Guardrails        grounding check + safety rules (no diagnosis, no extreme restriction, supportive redirect)
        │
        ▼
Existing repositories (unchanged APIs): NewMeRepository · RoutinesRepository · GamificationRepository
DailyProgressRepository · DaySummaryRepository · ReminderRepository · MomentsRepository · NutritionCalculator
        │
        ▼
Room (schema 7 → additive 8…11): + coach_memory · journal_entry · coach_message · commitment_event ·
weekly_review · user_schedule · plan_block · workout_plan_day  (see §5)
```

**CoachBrain** (one interface): `RuleBrain` (default, offline), at most one optional on-device provider (`MlKitNanoBrain` or `LiteRtGemmaBrain`, whichever your phones support) and an optional `CloudKeyBrain` (connected variant only). Everything above works with `RuleBrain` alone.

**Optional connected variant (Alexa and a cloud key only):** a second build flavour with the same application ID and signing key. It adds `INTERNET` and a sync client: the phone *pulls* queued voice commands and *pushes* a small snapshot to a gateway you own (Lambda + DynamoDB, or a home PC behind a tunnel) that the private Alexa custom skill reads. The phone stays the source of truth; the default build cannot do any of this.

### What is reused versus new

| Need | Reused as it is | New |
|---|---|---|
| Daily state and history | `DailyProgressRepository.records`, `day_summary` (+ SQL triggers) | windowed queries; `commitment_event` |
| "Done once" rewards | `GamificationRepository.reward` (ledger key per event) | tool wrappers only |
| Recurrence | `RoutineSchedule.isDue/next` (pure) | `ONCE`, interval, `endDate` |
| Reminders | `ReminderRepository`, `ReminderScheduler` (quiet hours, exact/approx) | notification actions; nudge budget |
| Popups | `MomentRules`, `MomentsRepository`, `MomentHost` | "Why?" and weekly-review Moments |
| Tone and content | `CompanionTone` (Balanced default), 128 messages, 101 reflections, `VoiceCompanion` | data-driven templates |
| Targets | `NutritionCalculator` | recalibration *suggestion* |
| Reasons and fallbacks | the nine obstacles in `FallingOffDialog` | reason codes; per-item smaller alternatives |
| Backup | `BackupStore` (dynamic table list, migration-aware restore) | nothing |
| Write safety | `UiWriteQueue` (serialised writes, backup barrier) | reused by tools |

---

## 4. Roadmap in your priority order

Priority order requested: **fix critical issues → improve existing functionality → conversation → memory → scheduling and accountability → Alexa → integration and security testing.** Phases keep that order; §6 regroups them into shippable releases.

### R0 · Fix existing critical issues  *(≈ 8–12 days)*

These are already specified as packages A and B of the earlier Phase 3 plan; they are **prerequisites** because accountability analytics are meaningless while history can be rewritten.

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R0.1 | **Prove the baseline:** clean tree, full test suite (expect 72 test cases from 71 `@Test` methods — one runs on two SDKs), lint, debug APK; write `docs/STATUS.md` with real numbers and a "not verified" list | Existing tests | M | 1.5–3 | — | Full suite green on a clean tree; counts recorded |
| R0.2 | Versioned installation of summary triggers (today a single trigger name decides, `SummaryTracking.kt:7`) | `SummaryTracking` | S | 0.5 | R0.1 | Upgrade test: every trigger exists exactly once |
| R0.3 | Offer the comeback Moment once per absence (`MomentRules.kt:30` only checks today's logs) | `MomentRules` | S | 0.5 | R0.1 | Test: a skipped comeback is not re-offered next day |
| R0.4 | **History-safe quests** (schema 8): `ONCE` recurrence, `endDate`, archive instead of delete (`isActive = false` marks "archived", `endDate` preserves history, restore creates a new row), schedule edits apply from tomorrow, "Add quest" on Today, friendly empty first run. Prompts A4a (data and domain) and A4b (screens) | `RoutineSchedule`, `RoutinesRepository` | L | 4–6 | R0.1 | Editing or archiving never changes any past day; a one-time task takes ≤ 3 taps; migration test keeps every row |
| R0.5 | Remove AI Studio leftovers (`.env.example`, `metadata.json` capability flag, `public/assets/aistudio`, unused version-catalog entries and commented-out dependency lines, `googleServices.missing.passthrough`); document "API keys never go in the APK"; **add a unit test that fails if the merged manifest requests `INTERNET`** (pulled forward from R7.1 under D1) | — | S | 0.5–1 | — | No references remain; build unchanged; README rule added; the manifest test passes on the default build |
| R0.6 | Make the UI honest: replace the "Track progressive overload" promise and the "Active Split Selector" comment in `GymScreen.kt` (the logic arrives in R1.4a and R1.4b). Health Connect needs no work: no user-facing claim exists and the dormant table and DAO stay (§2.2) | `GymScreen` | S | 0.5 | — | No UI promise without logic behind it |
| R0.7 | Delete proven-dead code: all of `OnboardingScreen.kt` (1,395 lines, only the legacy screen), `LegacySystemDetails` and its private helpers, `FirstMorningWelcomeDialog`, `EnvironmentMaintenanceSection.kt` — roughly 2,000 lines in all | compiler proves it | S | 0.5–1 | R0.1 | Suite still green with the same test count |

### R1 · Improve existing functionality the coach will rely on  *(≈ 11–18 days)*

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R1.1 | **Ask for diet and foods to avoid, then `CoachProfile`:** a "Meal preferences" dialog (diet, foods to avoid, daily suggestions on/off), the same choice inside onboarding step 5, and one typed, read-only `CoachProfile` over the signals the live app really collects. Factory-default fields (wake/sleep slots, `difficultTimeOfDay`, `trainingFrequency`, `cookingSituation`, `mealPrepHabit`) are *not* exposed; they are unknown until R4.1 asks | `UserProfileEntity`, `NewMeRepository.saveProfile`, `PlanScreen` | M | 1–2 | schema 9 | Nobody gets meal ideas for a diet they never chose without being told; parsing tests; backup keeps the choice |
| R1.2 | **Target-aware meal suggestions:** replace both fixed meal sets (`MealSuggestions.forDate` ≈ 1,270 kcal and `applyIndianFoundationMeals`) with one rule-based selector over a small bundled catalogue using remaining calories/protein, diet, avoided foods and rotation; a "Swap" action | `MealSuggestions`, `MealPlanEntity`, `NutritionCalculator` | L | 3–5 | R1.1 | Vegans never get dairy or eggs, vegetarians never get meat or eggs-only items, eggetarians never get meat; avoided words excluded; day total within ±10 % of target; no repeat within 3 days; every catalogue entry passes an energy-consistency test; manual editing unchanged |
| R1.3 | **Calories in quick logs** (schema 9: nullable `calories` on `protein_logs`), a consumed-versus-target view that says "at least" when items have no calories, and an **editable calorie target** | `protein_logs`, `DailyProgressRules`, `EditProfileDialog` | M | 2–3 | schema 9 | Consumed and remaining kcal visible; migration test; invalid target input shows an error instead of silently saving a default |
| R1.4a | **Weekly workout plan (lite):** weekday → workout title or REST, versioned by an effective date so edits never change past weeks; "today's workout"; rest-day state; weekly progress against `weeklyWorkoutsTarget`; **fix: exercises added before a session exists no longer attach to session 1** | `workout_sessions`, `weeklyWorkoutsTarget`, `GymScreen` | M | 2–3 | R1.1, schema 9 | "What is my workout?" has a data answer; rest days honoured in Gym; exercise bug test; discipline-score and streak treatment of rest days is a Release D decision |
| R1.4b | *(Deferred)* **Structured sets and progression:** reps/weight/effort per set, last-versus-now, simple progression rule | `exercise_logs` | L | 4–6 | R1.4a | Real "progressive overload" behind the UI promise |
| R1.5 | Windowed trends (7/30/90 days, moving average, weekly rate, ETA to target weight) | `MeasurementTrends` | S | 0.5–1 | — | Pure-Kotlin unit tests |
| R1.6 | ~~Automatic recalibration suggestion at ≥ 2 kg~~ **Dropped** (see §0): the effect is noise. The editable calorie target in R1.3 covers the real gap. Revisit only if you see targets drift after a large change | — | — | — | — | — |
| R1.7 | Interval recurrence ("every N days"); opt-in **Personal care** and **Learning** starter packs | `RoutineSchedule`, starter packs | M | 2–3 | R0.4 | `isDue` tests for intervals; packs never auto-applied |
| R1.8 | Routine time of day and duration (schema 11: nullable `preferredMinute`, `durationMin`) | `routine_templates` | S | 1 | schema 11 | Migration test; fields optional in the editor |

### R2 · Conversational capability (deterministic first)  *(≈ 19–29 days)*

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R2.1 | **`CoachContext` builder:** today's quests (done/missed), 7-day summary, streak/XP, goal progress, meals/protein/water/sleep/calories versus targets, workout of the day, weight trend, mood trend, recovery state, profile signals; **cycle and journal excluded by default**; compact JSON ≤ ≈ 1.5 K tokens | `DailyProgressRepository.records`, `day_summary`, `CompanionContext` | M | 2–3 | R1.1, R1.5 | Golden-file tests with a fixed clock; no cycle fields; size bound enforced |
| R2.2 | **`CoachTools`:** reads (`getTodayPlan`, `getWorkout`, `suggestMeal`, `getWeightTrend`, `getMissed`, `getStreak`) and writes (`logWater`, `logMood`, `logSleep`, `logMeal/protein`, `completeRoutine`, `completeTask`, `logWorkout/activity`, `addTask`); every write validated, idempotent, XP via the ledger | `NewMeRepository`, `RoutinesRepository`, `GamificationRepository`, `UiWriteQueue` | L | 4–6 | R2.1, R0.4 | Each tool tested; a duplicate call has one effect; invalid input rejected; XP once |
| R2.3 | **`IntentRouter`:** normaliser (en-IN spellings, "500 ml", "half an hour", "yesterday"), ~20 intents (the brief's 7 examples plus log water/meal/sleep/mood, complete routine, add task, progress, tomorrow, "motivate me", help), slot extraction with fuzzy match to the user's *own* routine/exercise names, confidence thresholds, clarifying questions | `CompanionEngine.parseMoodState` | L | 4–6 | R2.2 | ≥ 150-utterance table test; ≥ 90 % correct on a held-out set; low-confidence writes ask first |
| R2.4 | **`ResponseComposer`:** tone-aware templates (Balanced default), every figure inserted from tool results, "I don't have that yet" fallback | `CompanionTone`, `CompanionContentRepository` | M | 2–3 | R2.2 | Property test: no number in a reply is absent from the tool results |
| R2.5 | **Coach UI:** sheet reachable from Today; suggestion chips; plan/trend cards instead of paragraphs; "undo last action"; accessibility | UI kit (`QuestCard`, `OptionTile`, `EmptyState`) | L | 3–5 | R2.3, R2.4 | Compose tests at 2× font; no new tab needed |
| R2.6 | **Voice input, on-device only:** use the system's on-device recogniser where `isOnDeviceRecognitionAvailable` and `checkRecognitionSupport` pass for en-IN (offline model download handled by the system); **if unavailable, hide the microphone** — the default recogniser may stream audio to remote servers, which would break the offline contract; spoken replies through the existing `VoiceCompanion` | `VoiceCompanion` | M | 1.5–3 | R2.5 | Works on both phones in en-IN or is cleanly absent; permission denial handled; never uses the network recogniser |
| R2.7 | **Safety layer (deterministic, before any router or model):** keyword pre-filter for crisis wording → fixed supportive script, drops the "firm" tone, offers Tele-MANAS 14416 / 1-800-891-4416 and 112; "soft mode" (no numbers, no weight talk, suggest a professional) on rapid loss, very low logged intake or restriction/binge wording; no diagnosis, medication or supplement advice; firm only about commitments, never body or appearance; "AI, not a clinician" disclosure; "unmotivated" is handled as small steps, not a crisis | `NutritionCalculator` floors | M | 2–3 | R2.3 | Scripted safety conversations pass; soft mode overrides tone |

### R3 · Contextual memory  *(≈ 9–13 days)*

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R3.1 | **Memory tables** (schema 10): `coach_memory` (kind: preference / goal / constraint / routine / fact / temporary; source; confidence; `expiresAt`), `journal_entry`, `coach_message`; FTS4 on journal and memory text | Room, `BackupStore` | M | 2–3 | R0.4 | Migration test; backup round-trip includes the new tables |
| R3.2 | **Memory service:** explicit capture ("remember that I can't eat dairy"), temporary facts expire ("cold this week"), list/edit/forget, inferred facts need your confirmation; **progressive profiling** by reusing the existing one-question-a-day `profile` Moment (`MomentsRepository.kt`, `profileField`) | `CoachTools`, `MomentsRepository` | M | 2–3 | R3.1, R2.3 | Expiry, forget and precedence tested |
| R3.3 | **Retrieval:** relevance = kind weight + recency + keyword/FTS match, top-k inside the context size bound | `CoachContext` | M | 2–3 | R3.2, R2.1 | Fixture-based tests |
| R3.4 | **Journal UX:** one-line evening entry from a Moment; search; mood tag | `MomentHost`, `daily_checkins` | M | 2–3 | R3.1 | UI test |
| R3.5 | **Privacy controls:** per-source toggles (journal, memory, conversation) for coach/cloud inclusion; "clear coach data"; 90-day conversation retention | `app_settings` | S | 1 | R3.1 | Tests prove excluded sources never reach `CoachContext` |

### R4 · Intelligent scheduling and accountability  *(≈ 26–42 days)*

**Accountability engine (R4.4–R4.9, ≈ 14–24 days):**

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R4.4 | **Commitment ledger** (schema 10): `commitment_event` (date, source type/id, status DONE / MISSED / POSTPONED / SKIPPED_ILLNESS / SKIPPED_REST, reason code, note); **idempotent materialisation of misses from templates × dates**, including days the app was never opened, but **never earlier than the template's start date or your onboarding date** and with a capped look-back on first run | `RoutineSchedule.isDue`, `day_summary` | L | 3–5 | R0.4 | Absence days counted; running twice changes nothing; unaffected by later template edits; no misses before a routine existed or before you started |
| R4.5 | **"Why?" Moment** (max one per day): reason chips = the nine existing obstacles mapped to codes; rules separate genuine fatigue/illness (with sleep and mood evidence) from ordinary postponement; repeats (≥ 3 in 14 days) raise firmness one notch | `MomentRules`, `OBSTACLES` | L | 3–5 | R4.4 | Classification tests; never fires twice a day; always skippable |
| R4.6 | **Smaller alternatives:** optional "minimum version" per routine/workout; defaults from category (workout → 10-minute mobility walk); obstacle action lists filtered by diet preference | `OBSTACLES` action lists | M | 1.5–3 | R4.5 | Alternatives respect diet and recovery state |
| R4.7 | **Weekly review** (a Moment offered on the first app open after Sunday 18:00, plus on demand; and a screen) from `day_summary` and the ledger: completion by category, best/worst day, reasons, repeated postponements, weight/sleep/mood notes, 1–3 suggestions; saved `weekly_review`; shareable text for your ally | `day_summary` SQL, sleep↔mood logic | L | 3–5 | R4.4, R2.1 | Review reproducible from stored data |
| R4.8 | **Nudge budget and tone linter:** global daily cap (default 3 coach-originated), cooldown after dismissal, per-item mute, banned-phrase check on every template | quiet hours, per-open Moment cap | M | 2–3 | R4.4 | Cap enforced in tests; no shaming phrases ship |
| R4.9 | **Notification actions** (Done / Later) from the notification | `ReminderScheduler`, `ReminderReceiver` | M | 1.5–3 | R4.4 | Idempotent; works after reboot |

**Scheduling (R4.1–R4.3, ≈ 12–18 days):**

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R4.1 | **Availability model** (schema 11 `user_schedule`): work days/hours, wake/sleep, meal windows, workout window. **Needs explicit questions**: the app collects none of these today (corrected 17 Dec, §0) | R1.1 | M | 2–3 | R1.1 | Editor with sensible blank defaults; nothing is assumed |
| R4.2 | **Daily planner:** deterministic generator → `plan_block` rows (planned / done / moved / dropped, user-edited flag) from routines (time/duration), workout or rest day, meal windows, learning block, outstanding tasks; deload after ≥ 2 misses; regenerate without overwriting your edits | R1.4a, R1.8, R4.1 | XL | 7–10 | R4.1, R1.4a, R1.8 | Property tests (no overlaps, inside availability); golden plans for 10 scenarios |
| R4.3 | **Manual reschedule** (move / skip / postpone) from Today and from chat; writes ledger events | R4.2, R4.4 | L | 3–5 | R4.2, R4.4 | Every change reflected in the ledger |

### R5 · Optional language-model layer — **DEFERRED by D2 (investigate on-device AI later)**  *(≈ 9–12 days; +3–5 with a cloud key)*

R2 already delivers a working coach. R5 only adds paraphrase tolerance, warmer wording and narrative summaries. **Everything here is opt-in and falls back to `RuleBrain`.**

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R5.1 | **`CoachBrain` interface:** what R2 does becomes `RuleBrain`, the default; provider choice in Settings | R2.x | S | 1 | R2.5 | App behaves identically with the interface in place |
| R5.2 | **One-day device spike per phone:** ML Kit `checkStatus()` (Gemini Nano), RAM, first-run tokens/s of Gemma 4 E2B through LiteRT-LM (model file imported from storage, no in-app download), battery notes; go/no-go per phone | — | S | 1 | R5.1 | One-page result per phone: supported? latency? battery? |
| R5.3 | **FACTS packet, grounded prompt, validator:** code builds the packet from `CoachContext` (values, ranges, "no data" markers); a model may only (a) classify an unclear utterance into the fixed intent list with a confidence, or (b) rephrase a template reply; every number or date in the output must appear in FACTS or the template is used; temperature ≤ 0.3; tool calls validated and confirmed before any write | R2.1, R2.4, R2.7 | L | 3–5 | R5.1 | Property tests; 100-conversation golden set; zero ungrounded figures |
| R5.4 | **One on-device provider**, chosen by R5.2 (`MlKitNanoBrain` *or* `LiteRtGemmaBrain`); foreground-only; narrative weekly review generated when the app opens; engine unloaded when idle | R4.7 | M | 2–3 | R5.2, R5.3 | Works on phones that passed the spike; others silently keep `RuleBrain` |
| R5.5 | *(Optional)* **Your own paid cloud key**, connected build only: key sealed by an Android Keystore key, per-request screen showing exactly which facts are sent, cycle and journal excluded by default, spend cap, "never a free tier" warning | decision D1(b) | L | 3–5 | R5.3, R7.1 | Default build still has no `INTERNET`; connected build sends only what the screen showed |
| R5.6 | **Evaluation:** ≥ 100 scripted conversations including safety; a local, deletable "didn't understand" log decides whether embeddings or a fine-tuned router are ever needed | R7.4 | M | 1.5–2 | R5.3 | Report with accuracy and fallback rates |

Not planned unless you ask: Firebase AI Logic, a home-PC model server, a vector database, Assistant/Gemini app hooks (not realistic for a sideloaded app).

### R6 · Alexa integration — **Tier 0 now; Tier 1b to be investigated later (D3)**  *(Tier 0 ≈ 1–2 days · spike ≈ 1–2 · Tier 1 ≈ 13–21 · Tier 2 + 2–3 · optional + 5–8)*

Alexa is an *additional voice interface*; New Me stays the source of truth. Platform limits that shape every task (details in the gap analysis §10): no continuous listening, no skill-started conversation, 8-second responses, microphone open only a few seconds, and a backend you own (Alexa-hosted creation closed on 8 Dec 2026). **R6.0 starts now. R6.1–R6.8 are deferred until after Release C and need D4 and D7. R6.7 and R6.9 are not planned.**

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R6.0 | **Tier 0 — native Alexa Routines, no code:** lights on a schedule or phrase ("I'm leaving", bedtime), fixed-text announcements ("Time for your New Me check-in"); also test two unknowns using any existing public skill: can a routine's *Custom* action open a skill, and does your Alexa app offer location triggers in India? | Alexa app; bulb vendor's own skill | S | 1–2 | — | Bulbs and announcements work; both experiments recorded; **no New Me data involved** |
| R6.1 | **Platform spike:** throwaway "hello" custom skill in development stage on your Echo (en-IN): routine Custom action → skill, mic behaviour afterwards, Reminders permission and recurrence in en-IN, developer-console sign-in with your amazon.in account, your friend's access path (household / own dev copy / beta) | — | S–M | 1–2 | R6.0, D3 ≥ Tier 1, D4 | One-page go/no-go per use case |
| R6.2 | **Gateway design and threat model:** pick the host (D4); list exactly which fields leave the phone per tier; allow-lists for skill IDs and `userId`s; TTLs; "never log slot values" rule; budget alarms; write `docs/ALEXA.md` | R7.1 | S–M | 1.5–2 | R6.1 | Reviewed data-flow diagram; no weight, mood, journal or cycle in any payload |
| R6.3 | **Connected build variant:** a second flavour with `INTERNET` and WorkManager; the default flavour unchanged; same application ID and signing; Settings page "Voice assistant" off by default with a plain-language disclosure | `app/build.gradle.kts` | M | 2–3 | R7.1 | Merged-manifest test proves the default has no `INTERNET`; in-place upgrade keeps all data (R7.3) |
| R6.4 | **Gateway service:** Lambda (Alexa Skills Kit SDK) + DynamoDB; Alexa handler plus a small phone API (`PUT /snapshot`, `GET /commands`, `POST /ack`) with a per-phone token; TTLs (snapshot 24–48 h, commands 7 days); signature checks via the Lambda trigger and skill-ID restriction; budget alarm | — | L | 3–5 | R6.2 | Contract tests; forged and replayed requests rejected; alarm configured |
| R6.5 | **Phone sync client:** WorkManager (default every 30–60 min, never below 15) + on app open + "Sync now"; builds the snapshot from `CoachContext` limited to items marked **"share with Alexa"** (routines on, tasks off by default; never weight, mood, journal, cycle); pulls commands and applies them through `CoachTools` with idempotency keys; the phone wins conflicts; failures shown in Settings | `CoachContext`, `CoachTools`, `UiWriteQueue` | L | 3–5 | R6.3, R6.4, R2.2, R3.5 | A retried command has one effect; an offline phone catches up; a "forbidden fields" test passes |
| R6.6 | **Alexa interaction model (en-IN):** intents Briefing, TodaySchedule, LogWorkout, LogWater, MarkDone, EveningCheckIn (**no `LogMood` and no weight intent in the default model, per D6**); slots for numbers, durations, times and a custom list of your own routines/exercises; an invocation name of two or more words; replies well under 8 s; confirmations that do not over-promise ("Noted — it will show in New Me shortly") | R6.4 | M | 2–3 | R6.1, R6.4 | ≥ 40 sample utterances per intent pass in the console simulator; unknown phrases handled |
| R6.7 | *(Not planned — D3 stops at Tier 1b.)* **Accountability dialogue (Tier 2):** at most three short turns — which missed item → a reason (six voice-friendly choices mapped to the nine reasons) → one smaller alternative; state in session attributes; started by you or a routine, never by the skill. Reason codes such as "Sick" or "Lost motivation" are health- and mood-adjacent, so they would need D6 to be revisited first | R4.4–R4.6 | M | 2–3 | R6.6, R4.6 | Scripted dialogue passes; silence ends gracefully; ledger events written once |
| R6.8 | **Pairing and two-user access:** one-time pairing code (spoken by the skill and typed in the app) binds your Alexa `userId` to the phone token; allow-list; your friend's path from R6.1; unpair/forget | R6.4, R6.5 | M | 1.5–3 | R6.4, R6.5 | Second user pairs independently; wrong codes lock out; unpairing deletes cloud data |
| R6.9 | *(Optional — not recommended unless Tier 0 is not enough)* **New Me event → bulb routine** through a smart-home add-on with a virtual contact sensor | — | L | 5–8 | R6.8 | Needs Lambda + OAuth account linking; routine acceptance of virtual sensors in India is unverified |

**What leaves the phone, by tier:** Tier 0 nothing · Tier 1a inbound events (type, value, time, Alexa `userId`) · Tier 1b also today's items you marked "share with Alexa", the workout name and meal names · Tier 2 also missed-item titles, two or three alternatives, and reason codes coming back.

### R7 · Integration and security testing  *(≈ 10–14 days; runs alongside every release)*

| ID | Task | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|
| R7.1 | **Threat model and audits:** permission audit per build variant, secrets scan, dependency review; the automated test that asserts the **default build's merged manifest has no `INTERNET`** (a minimal version already ships in R0.5; this task extends it per variant) | M | 2 | before any connected feature | Test fails if the permission appears in the default variant |
| R7.2 | **Device matrix on two real phones:** reminders, notification actions, speech, background behaviour under battery managers, TalkBack | M | 2–3 | each release | Checklist signed off |
| R7.3 | **Migration chain and backup round-trip** for every new schema (7→8→9→10→11) with synthetic rows in every table | M | 1.5–2 | per schema | All rows survive; restore of an old backup works |
| R7.4 | **End-to-end scripted scenarios** (10): morning briefing, log workout by text, missed → why → smaller alternative, weekly review, memory capture and expiry, undo, offline | M | 2 | R2–R4 | Scenarios pass on a fixed clock |
| R7.5 | **Signed release and in-place upgrade** on a real phone (earlier Phase 3 package G) | M | 1.5–2 | keystore + phone | Signature verified; data intact after upgrade |
| R7.6 | **Decide on encrypting the live database** (journals and chat logs raise sensitivity; README: DB "not password-encrypted") | S | 1–2 | R3 | Decision recorded; if yes, migration plan |

---

## 5. Data plan — additive schema versions

Versions are matched to releases (§6): one schema bump per release that needs one. Schema 9 holds only what Release B uses (corrected 17 Dec; see §0). The routine columns for intervals, time and duration arrive with Release E's migration, and Release C needs no schema change.

| Schema | Ships with | Content | Tasks |
|---|---|---|---|
| 8 | Release A | `routine_templates.endDate` (nullable) | R0.4 |
| 9 | Release B | `protein_logs.calories` (nullable); `user_profile.dietConfirmed` (default 0); table `workout_plan_day` (weekday, effectiveFrom, title, isRest) | R1.1, R1.3, R1.4a |
| 10 | Release D | `coach_memory`, `journal_entry`, `coach_message` (+ FTS4 tables), `commitment_event`, `weekly_review`, and `routine_templates.minimumVersion` | R3.1, R4.4, R4.6, R4.7 |
| 11 | Release E | `user_schedule`, `plan_block`, and `routine_templates.intervalDays`, `preferredMinute`, `durationMin` | R1.7, R1.8, R4.1, R4.2 |

**Rules for every version:** additive only; no destructive migration; exported schema JSON (already bundled as assets); a `MigrationTestHelper` test that fills *every* table with synthetic values and proves nothing changes (the pattern in `JourneyRobolectricTest`); backup/restore round trip; `DatabaseMigrations.ALL` updated. Released schemas 4–7 stay immutable.

---

## 6. Releases — what ships when, and the minimal path

Phases above follow your priority order. Releases regroup them into slices you can install and use.

| Release | Theme | Includes | Days | You get |
|---|---|---|---|---|
| **A · v2.1** | Solid base | R0.1–R0.7 | 8–12 | A proven baseline, safe history, one-time tasks, honest UI |
| **B · v2.2** | Better data for the coach | R1.1, R1.2, R1.3, R1.4a, R1.5 (R1.6 dropped) | 9–14 | Food preferences that are asked, real meal suggestions, calories, workout of the day, weight trends, a fixed Gym bug. Schema 9 |
| **C · v2.3** | **Ask New Me** | R2.1–R2.7 | 19–29 | A coach you can type (and optionally speak) to; answers only from your records; logs by chat after you confirm. No schema change; the conversation stays in memory until Release D |
| **D · v2.4** | Remembers and holds you accountable | R3.1–R3.3, R3.5, R4.4–R4.9 | 21–34 | Memory, missed → why → smaller step, weekly review, nudge budget, notification buttons |
| **E · v2.5** | Plans your day | R1.7, R1.8, R3.4, R4.1–R4.3 | 17–25 | A daily plan, rescheduling, personal-care routines, journal |
| F · **deferred (D2)** | Smarter language | R5 | 9–12 (+ 3–5 cloud key) | On-device wording on phones that support it — investigated only after Release C is in use |
| G · **Tier 0 now; rest deferred (D3)** | Alexa | R6 | Tier 0: 1–2 · spike: 1–2 · Tier 1: 13–21 | Routines now (no code); voice logging and briefing investigated after Release C; Tier 2 not planned |
| H · continuous | Hardening | R7 | 10–14 | Security, migration, device and end-to-end gates for every release |

**Core total (A–E + H): ≈ 84–128 developer-days** — roughly four to six months full-time for one developer using Copilot, longer part-time. F and G are on top and deferred.

### Lean v1 — the minimal implementation roadmap
The smallest slice that **answers every example question in your brief** and gives you real accountability:

| Part | Tasks | Days |
|---|---|---|
| Fix the foundation | R0.1, R0.3, R0.4, R0.5, R0.7 | 7–11 |
| Ask for diet and foods to avoid (R1.1); trends (R1.5) | R1.1, R1.5 | 2–3 |
| Dinner suggestions and "what is my workout?" | R1.2, R1.4a | 5–8 |
| **Ask New Me** (text chat with chips, safety layer) | R2.1–R2.5, R2.7 | 17–26 |
| Missed → why → weekly review | R4.4, R4.5, R4.7 | 9–15 |
| Gates | R7.1, R7.3, R7.4 | 5.5–6 |
| **Total** | | **≈ 45–68** |

Deferred from Lean v1: memory (R3), the daily planner (R4.1–R4.3), calorie logging (R1.3), voice input (R2.6), nudge budget and notification buttons (R4.8–R4.9), any model (R5), and Alexa beyond Tier 0 (R6). Alexa **Tier 0 (1–2 days, no code) can be done at any time.**

### Sequencing and critical path
- **Critical path:** R0.1 → R0.4 → R4.4 → R4.5 → R4.7, and R1.1 → R2.1 → R2.2 → R2.3 → R2.5.
- **Two streams can run in parallel** (two Copilot chats, or one after the other): *data and accountability* (R0.4 → R4.4–R4.7) and *conversation* (R1.1 → R2.x). Their only shared files are the schema version (R0.4 takes schema 8 first) and one button on Today (R2.5).
- **Earlier visual plan (Phase 3 packages C–F) is deferred (D9)** until Releases A–C are stable. It touches Today, Moments and Progress — the same files as R2.5 and R4.5 — so it must not run alongside them.

## 7. Effort summary and external prerequisites

| Phase | Days | Notes |
|---|---|---|
| R0 Fix critical issues | 8–12 | Prerequisite for everything |
| R1 Improve existing (without R1.4b) | 11–18 | + 4–6 for structured sets (R1.4b) |
| R2 Conversation | 19–29 | 17–26 without voice input |
| R3 Memory | 9–13 | |
| R4 Scheduling and accountability | 26–42 | Accountability 14–24; scheduling 12–18 |
| R5 Language model (deferred, D2) | 9–12 | + 3–5 for a cloud key |
| R6 Alexa (Tier 0 now; rest deferred, D3) | 1–2 / 1–2 / 13–21 / + 2–3 | Tier 0 / spike / Tier 1 / Tier 2 (not planned) |
| R7 Integration and security testing | 10–14 | Runs alongside |

*Estimates: one developer with Copilot, tests included, ±50 %, excluding waiting time. They are order-of-magnitude figures, not commitments.*

**External prerequisites (not code):** your two phones for device tests · your release keystore (R7.5) · for Alexa Tier 1+: an Amazon developer account, an AWS account with a payment method (or a home PC and a domain), and your Echo device · for a model: phones from the supported list or 8 GB+ RAM (R5.2 decides).

---

## 8. Testing and security plan

| Layer | What proves it |
|---|---|
| Pure logic | Table-driven tests for router, composer, intervals, trends, planner invariants, ledger classification |
| Grounding | Property test: every number and name in a reply exists in the tool results; unknown → "I don't have that yet" |
| Safety | Scripted conversations: medical questions, extreme dieting, low mood, cycle topics (blocked unless enabled) |
| Idempotency | Same command twice (retry, voice, Alexa) → one effect, XP once |
| Data | Migration chain, backup round-trip, restore of an old archive, FTS queries |
| UI | Compose tests at 2× font scale, light/dark, reduced motion; screenshot tests for new cards |
| Privacy | Default build has no `INTERNET`; cycle/journal never in `CoachContext` or snapshots; connected build shows exactly what is sent |
| Devices | Two phones: reminders, actions, speech, Doze/OEM behaviour, TalkBack |
| Platform (if Alexa) | Request-signature and timestamp verification tests, skill-ID check, replay rejection |

---

## 9. Risks and dependencies

| # | Risk | Likelihood / impact | Mitigation |
|---|---|---|---|
| 1 | The offline/no-upload contract is broken by Alexa or a cloud model | Certain if chosen / high | Decisions D1–D3; separate connected variant; default build provably network-free (R7.1) |
| 2 | Baseline is not actually green | Medium / high | R0.1 first; nothing else starts before it |
| 3 | History rewriting corrupts the ledger | High until R0.4 / high | R0.4 is a hard prerequisite for R4.4 |
| 4 | Rule-based language understanding feels "dumb" | Medium / medium | Chips and clarifying questions; coverage table; optional model later (R5) |
| 5 | Over-promising "AI" while shipping rules | Medium / medium | Say what it is in the UI copy; measure the utterance set |
| 6 | Unsafe or invented health advice | Low–medium / high | Grounding, safety layer, banned-phrase linter, calorie floors |
| 7 | Sensitive data (journal, cycle) leaks or is over-collected | Medium / high | Per-source toggles, exclusion by default, retention, optional DB encryption (R7.6) |
| 8 | Background features fail on India-market phones (battery managers) | High / medium | Keep core features foreground-driven; test on your two phones; sync optional |
| 9 | Schema mistakes are hard to undo | Low / high | Additive-only, batched versions, migration tests per version |
| 10 | Scope and credit burn | High / medium | Release slices, Lean v1, one focused prompt per task, stop gates |
| 11 | `NewMeViewModel` keeps growing | Medium / medium | `CoachViewModel`, new packages; no new logic in the monolith |
| 12 | Single point of failure: one developer | Medium / medium | Small modules, tests as documentation, `docs/STATUS.md` kept honest |

**Hard dependencies:** R0.1 → everything · R0.4 → R1.3, R1.7, R1.8, R3.1, R4.x · R1.1 → R2.1, R4.1 · R2.2 → R2.3, R2.4 → R2.5 · R4.4 → R4.5–R4.9 · R4.1 + R1.4a + R1.8 → R4.2 → R4.3.

---

## 10. Working with GitHub Copilot (credit discipline)

1. **One task = one prompt.** Give Copilot the exact files named in the gap analysis, the acceptance line from this table, and a "do not modify" list. Re-use the shared guardrails from the earlier plan (Appendix A) once per chat.
2. **Read first, then a diff plan (≤ 10 lines), then edit.** This prevents regeneration of working code.
3. **Pure Kotlin and tests before UI.** They are cheap to verify and carry most of the risk.
4. **Data in small batches.** Generate meal catalogues, phrase tables and message templates 20 items at a time and review them.
5. **No generative model until R2 is done and measured.**
6. **Stop gates.** After each release: full suite, lint, two-phone smoke test; paste the real counts back before the next release.
7. **Never paste secrets or personal data** into a prompt; use synthetic fixtures (the existing tests already do).

---

## 11. What happens next

**Already answered:** D1, D2, D3, D5, D6 and D9 (§2.1).

**To start Release A:**
1. **Your go-ahead to leave planning mode.** Nothing in the repository changes before that.
2. **Copy the two audit documents into the repository's `docs/` folder** (`docs/NEW-ME-FEATURE-GAP-ANALYSIS.md` and `docs/NEW-ME-IMPLEMENTATION-ROADMAP.md`). I can do this for you once planning mode ends; it adds two files and changes no code.
3. **Run Release A** with the copy-paste prompts in `NEW-ME-RELEASE-A-PROMPTS.md`, one at a time, and paste back the real results (test counts, lint, APK) after each, so I can verify them against the code before the next prompt. Coding sessions in this app cannot start on this machine yet: no repository is registered here and the earlier registration attempts failed. If you would rather I run the prompts, I will retry that first.
4. **Alexa Tier 0** (no code) can start today, using `NEW-ME-ALEXA-TIER0-GUIDE.md`.

**Needed later, not for Release A:** D7 (devices and accounts), D4 (gateway host), Lean v1 versus the full core (decide after Release C), and what "stable" means in D9.

**What I will not do without your explicit approval:** change source code, schemas or dependencies; start coding sessions; add any network permission; contact Amazon, AWS or any other provider; spend money.
