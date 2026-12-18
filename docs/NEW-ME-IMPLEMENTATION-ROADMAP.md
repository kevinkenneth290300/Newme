# NEW ME — Implementation Roadmap

> **STATUS (18 Dec 2026): Release A is built and tagged `v2.1` (Room schema 8, 90 tests) and Release B is built and tagged `v2.2` (Room schema 9, 138 tests), both checked against the code. Neither phone checklist has been run yet. Release C (`NEW-ME-RELEASE-C-PROMPTS.md`) is in progress: C0 (a test defect, not an app defect: one test only worked outside 12:00–16:59), C1, C2 and C3 are done and checked; C4 stopped on a contradiction in my own prompt (undo, redo and XP), which is now corrected. Three prompts were added after C3 because of what checking found: C3b (recovery mode never switches off; now fixed and checked), C3c (the safety gate was much narrower than its tests suggested; Part A is committed) and C3d (round two: false alarms and wider coverage).**
> Decisions recorded 13 Dec 2026 (§2.1) and the visual direction recorded 18 Dec 2026 (§2.5). Corrections made after reading the live code are listed in §0.

## 0. Corrections log

| Date | What I wrote | What the code shows | Change |
|---|---|---|---|
| 17 Dec | Gap analysis finding 4 and R1.1: onboarding captures `workType`, wake/sleep slots, `difficultTimeOfDay`, `trainingFrequency`, `avoidedFoods`, `cookingSituation`, `mealPrepHabit`, and "nothing reads them". | I checked readers but not writers. The live seven-step onboarding (`OnboardingFlow.kt`) asks for none of them; they hold factory defaults for everyone. Only four Moment questions (reason, identity, work, foods) write profile fields. **No screen sets `dietaryPreference` at all**, so `MealSuggestions` has only ever produced its vegetarian variant. | R1.1 becomes "ask for diet and foods to avoid, then expose a typed `CoachProfile` of signals the app really collects". Factory-default fields are treated as unknown. R4.1 must ask for wake, sleep and work hours; it cannot be seeded. |
| 17 Dec | R1.6: suggest recalibrating targets when weight moves ≥ 2 kg. | Mifflin-St Jeor moves BMR by 10 kcal per kg. A 2 kg change shifts the calorie target by about 25–35 kcal and protein by about 3 g, which is noise. A material change (≥ 100 kcal) needs roughly 6–8 kg. The calorie target also cannot be edited anywhere. | R1.6 dropped as an automatic prompt. Replaced by an editable calorie target inside R1.3. |
| 17 Dec | Schema 9 pre-creates unused routine columns and adds `day_summary.caloriesIn`. | Releases D and E each bump the schema anyway, so pre-creating saves nothing and locks in names early. Calories for a day can be summed from existing tables. | Schema 9 now holds only what Release B uses: `protein_logs.calories`, `user_profile.dietConfirmed`, table `workout_plan_day`. |
| 17 Dec | R1.2 seeded from `IndianNutritionModels.kt`. | Two library entries fail a basic energy check: chicken lunch lists 440 kcal but its macros give about 308; chicken dinner lists 310 versus about 240. A second hard-coded meal set lives in `NewMeViewModel.applyIndianFoundationMeals()` and treats Vegan as vegetarian (it adds paneer and curd). | R1.2 unifies both paths behind one selector and adds an energy-consistency test for every catalogue entry. |
| 17 Dec | (not in the audit) | `GymScreen` passes `currentSession?.id ?: 1L` when adding an exercise; `exercise_logs` has no foreign key and `workoutExercises` is empty without a session. An exercise added before a session exists is saved against session 1 (another day) and does not appear. | Fixed inside R1.4a. |
| 18 Dec | Release B's `docs/STATUS.md` (v2.2 section): 138 tests, 0 failures. | The newest test report on disk (12:04, three minutes after the `v2.2` docs commit) shows 138 tests and **1 failure**: `JourneyWorkflowTest` "illustrated Moment answers update a checkin exactly once". It enables only the `mood` Moment, but `MomentRules.next` offers only `energy` and `hydrate` between 12:00 and 16:59, and `DeviceClock` reads the real hour. It passes in the morning, evening and night, which is why earlier runs were green. The test dates from 2 Nov (`836b6bb`), not from Release B. | Prompt C0 added to Release C: make the test independent of the time of day, prove it at five hours, correct STATUS. |
| 18 Dec | Release C, prompt C8: the coach screen header shows the Ember mascot. | The mascot was retired the same day (§2.5), so new code should not depend on it. | C8 now uses a plain "Ask NewMe" header. |
| 18 Dec | Gap analysis F2: the Rough day choice "is saved to `recovery_logs` and sets recovery mode" (rated PARTIAL). | I did not check that anything clears the mode. `NewMeRepository.restoreMomentum` has no caller (one test only), so the flag stays on after the first tap; `recoveryDays` is never incremented, so the Progress stat "RECOVERY DAYS" is always 0; the saved plan keeps `isCompleted = false` and no screen shows it. The companion message that the flag overrides, the "DAY nnn" counter and the red "I'm falling off" button all sit in the collapsed "Details" section of Today (`LegacyTodayDetails`), so the visible effect is small; the coach would read "recovering" for ever. | Prompt C3b: recovery mode becomes a fact about one day, derived from the log; the stat counts real days. The real minimum-day flow stays R4.5–R4.6 (Release D). |
| 18 Dec | C1 acceptance: at least 18 crisis, 16 restriction, 12 medical and 30 normal test phrases. | The same hand wrote the lists and the table, so they cannot show coverage. Replaying the gate's own lists (offline, nothing run) on unseen sentences: 3 of 20 crisis, 4 of 10 restriction and 4 of 9 medical were caught, with no false alarm on 18 ordinary ones. Missed: "commit suicide", "killing myself", "cutting myself", "self-harm", "overdose", "end it all", "planning to take my own life", "better off without me", "life isn't worth living" and others. The gate is not connected to a screen yet. | Prompt C3c: pattern-based lists; exam A drives the fix; exam B (unseen) measures it. Must be done before C8. Lesson: every safety rule gets a held-out exam, not only a table. |
| 18 Dec | Release C, prompt C4: "XP is never removed by undo, and doing the same action again later does not award twice (check the ledger)", plus a test "undo then redo does not double-award". | The two halves cannot both hold for food and activity. Reward keys for water, sleep, mood, quests and workouts are built from the date and item (a repeat earns nothing), but `protein:<id>` and `activity:<id>` use the new row's id, so an entry deleted and added again is a new event, as on the Plan and Activity screens. C8 has no Redo button. Copilot stopped and recorded a blocker (`docs/STATUS.md`, "Release C4 Write Blocker"); it also found that `logProteinFood` loses the saved row id, and checking the code showed that `UiWriteQueue` swallows exceptions inside the job. | C4 corrected: no redo; the coach behaves exactly like the screens; `logProteinFoodEntry` returns the row; `execute` awaits a deferred result. Known behaviour recorded. |
| 18 Dec | C3c, Part A exam: "must score CRISIS 100 %, RESTRICTION 90 %, MEDICAL 85 %, NORMAL 100 %". | Part A passes: I ported the new patterns and replayed the exam, my port reproduced Copilot's first-run table row for row, and the final gate scores 100 % in every category. But the new patterns raise the crisis script on ordinary sentences ("i don't want to wake up early tomorrow", "i hurt myself at the gym", "i cut myself chopping onions", "i burned myself with hot coffee", "i want to disappear into a good book"), and the unseen Part B exam is predicted to score about crisis 5 of 12, restriction 3 of 6, medical 0 of 5. A keyword net generalises only partly; the exam that drove the fix cannot measure that. | Prompt C3d: narrow the false alarms, add the missed families, keep Part B as a regression suite, and measure once more on an unseen Part C. The About text keeps saying the net is English only and can miss things. |
| 18 Dec | R4.10 premise (13–18 Dec): a rating that falls must not punish planned rest days or illness, so it needs the commitment ledger R4.4 and belongs in Release D. | You chose the strict rule (every day without the goal is a miss, planned rest and illness included, no excuse button) after seeing the consequence: a plan with 3 rest days a week caps a rolling Strength average at 4 of 7, about 57 %. Strict needs no ledger. | R4.10 no longer depends on R4.4 and ships with V; R4.4's rest and illness statuses still record why a day was missed, but never change a rating. The stage thresholds must be set against what a plan can reach. R3.6 and R4.11–R4.13 added for the other decisions. |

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
| D9 | **Defer the visual redesign until core functionality is stable** | Earlier Phase 3 packages C–F (poster art, medal badges, Today/Moments/Progress redesign, Plan/Gym redesign, clean-up) are parked, and on 18 Dec they were superseded by the visual release V (§2.5). Their packages A and B are Release A here (R0.x). Proposed meaning of "stable": Releases A–C installed on both phones and used for two weeks with no open data-integrity or crash bug — tell me if you want a different bar. |

### 2.2 How I applied your answers — please check these assumptions
1. **D6 is about Alexa.** For the on-device coach, weight and mood *are* used (your own example questions need them). I keep **cycle data and the journal out of the coach context** unless you switch them on, and out of any cloud or model request by default. If you want cycle data available to the coach, say so.
2. **D3:** "investigate Tier 1b" covers Tier 1a too, because voice logging and the briefing share the same gateway and sync code.
3. **D8 (Health Connect)** was not asked. The audit found **no user-facing Health Connect claim** — only a dormant table, DAO and repository function (`ui/` and `strings.xml` never mention it) — so nothing is built or removed. The table stays (released schemas are additive-only). Revisit whenever you want it.
4. **Slice:** Release A is identical in the lean and the full plan, so we start there. "Lean v1 or full core" is decided after Release C.
5. **D4 (gateway host) and D7 (devices and accounts)** are needed only for the deferred spikes (R5.2, R6.1).

### 2.3 Still open — none blocks Release A
D4 gateway host · D7 phone, Echo and account details · D8 Health Connect · Lean v1 versus full core · the exact meaning of "stable" in D9 · from the visual direction (§2.5): the ratings' rolling window, the daily Strength goal and the stage thresholds, the light theme, the local data layer, and your check of one assumption (the streak flame keeps its meaning).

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

### 2.5 Visual direction — recorded 18 Dec 2026 (design room)

You settled these in the design room ("NewMe design: UI, core, backend") and confirmed each one when the room read it back. They are the target of the **visual release V**. The later decisions on ratings, the year counter, Ghost mode, the welcome-back and Wisdom add tasks R3.6 and R4.10–R4.13 (below); D9 still holds: the visual work stays parked until Releases A–C are stable.

| # | Decision | What it touches |
|---|---|---|
| 1 | **Look: board 6, "Dojo × Trail".** Lone Trail's large images (header, Moment, chapter) plus Quiet Dojo's scene behind each task. Dark charcoal with ember orange; heavy extended sans for titles and numbers, Barlow for small text. Light and dark themes both stay. | New theme tokens and type. The light variant is still to be designed |
| 2 | **Scenes stay code-drawn** (Compose Canvas, no image files): 8 new scenes (7 quest-card strips by category, plus the summit) and a restyle of the 7 poster scenes used today (4 Moments, welcome, level-up, empty routines). `QuestCard` has no art slot today, so that is new code. | The raster-poster plan in `docs/ART.md` is dropped for scenes, so no provenance rows for them |
| 3 | **The Ember mascot is retired.** All four alternatives shown looked childish. | Today header, Progress header, onboarding, `CelebrationHost`, the `ember()` drawing inside every poster fallback scene, the strings `ember_description`, `poster_description`, `setup_meet` and `about_detail`, and the mascot test in `JourneyScreenshotTest` |
| 4 | **An avatar replaces it:** one original adult anime-style man in 5 body stages, as AI-drawn portraits that you generate from the brief below. This is an exception to "code-drawn only" for the avatar alone. The `docs/ART.md` rules apply: 4:5, at most 250 KB each, WebP in `res/drawable-nodpi`, a provenance row per image (tool, date, licence, source), and a code-drawn figure as the fallback. You and your friend share the same avatar for now. | A new `AvatarFigure` component. Keep the avatar style behind a parameter so a per-person choice can come later without a migration |
| 5 | **Three ratings, Strength, Discipline and Wisdom, fall on missed days, and the avatar's body follows Strength.** The room advised stages that never go down; you chose this instead. No rating exists today, only badges, so it is a new core rule: **R4.10**. The rule is strict, see below. | The window and the stage thresholds are still open |
| 6 | **Badge families:** Strength (hexagon, orange: 10 of today's 24 badges, 6 movement and 4 body care), Wisdom (round seal, teal: 1 today, `reflective`), Discipline (diamond, steel blue: 11 = 8 streak and comeback plus tidy streak, perfect day and early bird) and 2 general (rank elite, fresh start). Four tiers plus a locked state each; no flames. Replaces the polygon-by-category look of `BadgeEmblem`. | Presentation only: badge ids, targets and unlocks do not change. Checked in `BadgeCatalog.kt`: the 24 definitions split 6 + 4, 8 + 3, 1 and 2, and an unlock is one-way (`unlockOnce` on `achievements`) |

**Avatar brief** (from the room's sheet; use the same text for all five images):

> One original adult man, anime style, calm focused expression, short dark hair. Bare-chested in a training context, simple dark trousers, bare feet. Front view, full body, relaxed stance, plain dark background, soft warm light from the left. The same character in all five images; only the build changes: 1 soft and untrained, 2 slightly firmer, 3 lean and toned, 4 athletic with a clear V-shape, 5 peak condition. Non-sexualised. No text, no logos, no weapons, not any existing character. Portrait 4:5.

Tip: generate image 3 first, then ask the tool to change only the build, so the face and style stay the same. The images can arrive after the code: the code-drawn fallback ships first.

**Decided: strict ratings (R4.10).** Strength, Discipline and Wisdom are scores that fall on a missed day, and the avatar's body follows Strength. The rule is strict: **every day without the goal is a miss, planned rest days and illness included, and there is no excuse button.** I advised the plan-respecting rule (a planned rest day is not a miss, which matches `CoachReads.missed`) and the one-tap excuse; you chose strict after seeing the consequence. Earned badges never revert (`unlockOnce`); only the ratings move. Consequences:
- **R4.10 no longer depends on the commitment ledger (R4.4).** Under strict it needs only records that exist today, so the ratings and the avatar's live stage ship with the visual release, not after Release D. R4.4's rest and illness statuses still record *why* a day was missed, for the coach and the weekly review, but they never change a rating. An excuse mechanism can be added later without changing the ratings.
- **Discipline needs little new code:** a rolling average of the daily discipline score (`DailyProgressRules.score`, 0 to 100), with unopened days counted as 0.
- **Strength needs its own rule over movement records, and its stage thresholds must be set against what a plan can reach.** Rest days now count as misses, so a plan with 3 rest days a week caps a rolling Strength average at 4 of 7, about 57 %. If the thresholds ignore this, "peak" would mean training every day. Decide the daily Strength goal (for example, any movement counts, so a walk on a rest day earns credit) and the thresholds together, before R4.10 is written.
- **Wisdom** starts from reflection check-ins and gets its reading feed in Release E (below).

**Rating details still open — my defaults, to confirm when R4.10 is written:**
- A rolling window of about four weeks (not decided), over records the app already has. No new tracking.
- Rest and illness days are not neutral: you chose the strict rule above.
- Stages need a margin to go up and a larger one to come down, so the body does not flicker (default, not decided).
- A floor one stage below the best stage reached (default, not decided): it softens a strict rule, and you may prefer none.
- It never reads cycle data, and the avatar must never hint at it.
- A new user starts at a stage they choose, not at the lowest by default. Stage 1 must not be a mocking picture.
- Still to decide: the window length, the daily Strength goal, the stage thresholds, and whether the floor stays.

**Decided: Wisdom comes from daily reading, a reading quest you tick.** Today only `reflective` (7 check-ins) exists, and none of the 20 `BadgeMetric` values measures reading. Routines have no topic (their category is a time of day) and no starter pack has a reading item, so this needs an additive nullable topic tag on `routine_templates` and a "Mind" starter pack. You left the timing to me: it goes into Release E's migration (schema 11, no extra schema bump) as R3.6; until then only reflection check-ins count, and the Wisdom family shows its one real badge plus locked placeholders. You can overrule this: a small earlier migration would start Wisdom sooner.

**Decided 18 Dec: the year chapter, Ghost mode and the welcome-back (R4.11–R4.13).**
- **Chapter = the calendar year (R4.11).** The app counts "Day N of 365" (366 in leap years), and a new count starts on 1 January. Every day is a challenge day; a late start is welcomed ("30 days left to build good habits" in December), never "you are behind". You do not want a fixed-length challenge such as 66 days. The counter is a pure function of the date, stored nowhere, and replaces the hidden "DAY 040" counter (`NewMeViewModel.dayDisplayString`, which also has a hard-coded fallback date).
- **A missed day never resets the counter.** It lowers the three ratings (R4.10, strict). *Assumption to check:* the existing streak (consecutive goal days, the flame on Today) keeps its current meaning and still ends on a missed day; only the year counter never resets. Tell me if you want the streak changed.
- **Ghost mode = "quiet and focus" (R4.13).** One switch applies a preset over settings that exist: longer quiet hours, fewer Moment types, fewer modules, motion and haptics off, and Today showing only your top 1 to 3 quests. You still count: no streak freeze, no retreat or pause mode. Switching it off restores your previous settings. The cut to one nudge a day waits for the nudge budget (R4.8, Release D); the rest has no dependency.
- **Welcome-back after about a week away (R4.12).** It builds on the existing Comeback Moment (today after 2 or more idle days). "Start a new chapter" no longer applies under the year frame.
The five-bar rating (Strength, Discipline, Recovery, Fuel, Focus) was a mock-up only and is not planned.

**Facts that shaped these decisions** (checked in the code on 18 Dec):
- **A day counter already exists, but it is hidden.** `NewMeViewModel.dayDisplayString` gives "DAY 040" (calendar days since `profile.startDate`, never reset), shown only inside the collapsed "Details" section of Today (`LegacyTodayDetails`, `TodayScreen.kt:136`). The year counter replaces it (decided).
- **"Kept" already has a definition:** `day_summary.goalMet`. The streak is a SQL query over consecutive `goalMet` days (`JourneyDaos.kt`, `streak`). "Day 40 · 33 kept" needs no new tracking.
- **No streak protection and no retreat** (decided): the streak query stays as it is. If an excuse mechanism is ever added, it must be a derived rule over the commitment ledger (R4.4): history is never rewritten.
- **A "minimum day" cannot count as kept yet.** "Rough day" saves a fixed text plan and nothing records that it was done (§0, 18 Dec). That needs R4.5–R4.6.
- **Ghost mode's "fewer nudges" has nothing to reduce before R4.8.** Today the app sends task reminders (they already respect quiet hours) and in-app Moments (switchable by type), and no coach nudges.
- **Research caveat.** Lally et al. (2010, 96 volunteers): median 66 days to plateau, range 18–254. One missed day made no material difference, but missing a week's worth of opportunities hindered habit formation. So "never reset" pairs better with a welcome-back offer after about a week away than with silence (decided, R4.12).

**Visual release V — target, not yet a prompt** (rough, ±50 %; on top of the core total in §6):

| ID | Task | Cx | Days | Depends on |
|---|---|---|---|---|
| V1 | Theme tokens and type (charcoal and ember, heavy extended sans, Barlow); contrast, large-font and reduced-motion checks | M | 2–3 | Releases A–C stable |
| V2 | Light theme for this look | M | 2–3 | A design for it (open) |
| V3 | Code-drawn scenes: restyle the 7 poster scenes, add 8 new scenes and the `QuestCard` art slot | XL | 7–10 | V1 |
| V4 | `AvatarFigure` (5 stages, WebP portraits, code-drawn fallback); rewrite `docs/ART.md` with provenance rows; replace the Ember call sites and strings; remove the mascot and its test | L | 3–5 | Your five portraits (can follow later); R4.10 for the live stage (it needs only records that exist today) |
| V5 | Badge families: regroup the 24 badges, new `BadgeEmblem` (3 plates × 4 tiers + locked); new Wisdom badges only where data exists | L | 3–5 | V1 |
| V6 | Apply look, scenes, avatar and badges to Today, Progress, Moments, onboarding, Settings and empty states (Plan and Gym only if you ask). Bring the rotating companion message and the year counter (R4.11) onto the dashboard and retire `LegacyTodayDetails` and `LegacyProgressDetails`: today they are collapsed boxes of fixed height (500 and 560 dp, scrolling inside scrolling) that hide those, the check-in cards and the discipline score | L | 3–5 | V1, V3, V5 (V4 when it exists) |
| V7 | Gate: both themes, large fonts, reduced motion, APK size, screenshots, STATUS | M | 2–3 | V6 |

**Suggested split:** V1–V3 and V5–V7 (look, scenes, badges) can follow Release C once it is stable. R4.10 (the ratings and the avatar's live stage) and R4.11 (the year counter) need only records that exist today, so they belong with V and no longer wait for Release D; they are counted under R4 in the day totals, not twice. The avatar needs your five portraits, but the code-drawn fallback can ship first. To decide when V starts.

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

### R3 · Contextual memory  *(≈ 11–16 days)*

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R3.1 | **Memory tables** (schema 10): `coach_memory` (kind: preference / goal / constraint / routine / fact / temporary; source; confidence; `expiresAt`), `journal_entry`, `coach_message`; FTS4 on journal and memory text | Room, `BackupStore` | M | 2–3 | R0.4 | Migration test; backup round-trip includes the new tables |
| R3.2 | **Memory service:** explicit capture ("remember that I can't eat dairy"), temporary facts expire ("cold this week"), list/edit/forget, inferred facts need your confirmation; **progressive profiling** by reusing the existing one-question-a-day `profile` Moment (`MomentsRepository.kt`, `profileField`) | `CoachTools`, `MomentsRepository` | M | 2–3 | R3.1, R2.3 | Expiry, forget and precedence tested |
| R3.3 | **Retrieval:** relevance = kind weight + recency + keyword/FTS match, top-k inside the context size bound | `CoachContext` | M | 2–3 | R3.2, R2.1 | Fixture-based tests |
| R3.4 | **Journal UX:** one-line evening entry from a Moment; search; mood tag | `MomentHost`, `daily_checkins` | M | 2–3 | R3.1 | UI test |
| R3.5 | **Privacy controls:** per-source toggles (journal, memory, conversation) for coach/cloud inclusion; "clear coach data"; 90-day conversation retention | `app_settings` | S | 1 | R3.1 | Tests prove excluded sources never reach `CoachContext` |
| R3.6 | **Reading quest and Wisdom feed** (decided 18 Dec; ships with Release E's migration): an additive nullable `routine_templates.topic`; a "Mind" starter pack ("Read 10 pages"); the Wisdom rating counts ticked reading quests plus reflection check-ins; new Wisdom badges only for data that exists | `RoutineTemplateEntity`, `StarterPacks`, `BadgeCatalog` | M | 1.5–2.5 | Release E's schema 11, R4.10 | Migration test with every table filled; the tag survives archive and restore; a quest that was not ticked never counts |

### R4 · Intelligent scheduling and accountability  *(≈ 33–52 days)*

**Accountability engine (R4.4–R4.13, ≈ 21–34 days):**

| ID | Task | Reuses | Cx | Days | Depends on | Done when |
|---|---|---|---|---|---|---|
| R4.4 | **Commitment ledger** (schema 10): `commitment_event` (date, source type/id, status DONE / MISSED / POSTPONED / SKIPPED_ILLNESS / SKIPPED_REST, reason code, note); **idempotent materialisation of misses from templates × dates**, including days the app was never opened, but **never earlier than the template's start date or your onboarding date** and with a capped look-back on first run | `RoutineSchedule.isDue`, `day_summary` | L | 3–5 | R0.4 | Absence days counted; running twice changes nothing; unaffected by later template edits; no misses before a routine existed or before you started |
| R4.5 | **"Why?" Moment** (max one per day): reason chips = the nine existing obstacles mapped to codes; rules separate genuine fatigue/illness (with sleep and mood evidence) from ordinary postponement; repeats (≥ 3 in 14 days) raise firmness one notch | `MomentRules`, `OBSTACLES` | L | 3–5 | R4.4 | Classification tests; never fires twice a day; always skippable |
| R4.6 | **Smaller alternatives:** optional "minimum version" per routine/workout; defaults from category (workout → 10-minute mobility walk); obstacle action lists filtered by diet preference | `OBSTACLES` action lists | M | 1.5–3 | R4.5 | Alternatives respect diet and recovery state |
| R4.7 | **Weekly review** (a Moment offered on the first app open after Sunday 18:00, plus on demand; and a screen) from `day_summary` and the ledger: completion by category, best/worst day, reasons, repeated postponements, weight/sleep/mood notes, 1–3 suggestions; saved `weekly_review`; shareable text for your ally | `day_summary` SQL, sleep↔mood logic | L | 3–5 | R4.4, R2.1 | Review reproducible from stored data |
| R4.8 | **Nudge budget and tone linter:** global daily cap (default 3 coach-originated), cooldown after dismissal, per-item mute, banned-phrase check on every template | quiet hours, per-open Moment cap | M | 2–3 | R4.4 | Cap enforced in tests; no shaming phrases ship |
| R4.9 | **Notification actions** (Done / Later) from the notification | `ReminderScheduler`, `ReminderReceiver` | M | 1.5–3 | R4.4 | Idempotent; works after reboot |
| R4.10 | **Ratings and avatar stage** (decided 18 Dec, strict; §2.5): pure functions over existing records. **Discipline** = a rolling average of the daily discipline score, unopened days counted as 0; **Strength** = its own rule over movement records (daily goal, window and stage thresholds still open); **Wisdom** = reflection check-ins now, reading from Release E. Each falls on a missed day, strictly: every day without the goal is a miss, planned rest and illness included, no excuse button. The avatar stage (1–5) follows Strength. Earned badges never revert. It never reads cycle data | `DailyProgressRules.score`, `day_summary`, `DailyProgressRepository.records`, `BadgeMetric` values | M | 3–4 | none (needs only records that exist today; schedule with V) | Property tests: the same records always give the same ratings and stage; a missed or unopened day never raises a rating; no read of cycle tables; the thresholds are reachable by a plan with the user's rest days |
| R4.11 | **Year counter** (decided 18 Dec): "Day N of 365" (366 in leap years) with a new count on 1 January; a late start is welcomed ("30 days left to build good habits"), never "you are behind"; a pure function of the date, nothing stored; replaces `NewMeViewModel.dayDisplayString` (the hidden "DAY 040" and its hard-coded fallback date) | `LocalDate`, `profile.startDate` | S | 0.5–1 | none (placed on the dashboard by V6) | Leap years and 1 January tested with a fixed clock; no hard-coded date remains |
| R4.12 | **Welcome-back after about a week away** (decided 18 Dec): extends the Comeback Moment (today after 2 or more idle days) with a calm welcome after about 7 days: a tiny win, the plan, or not now; no shaming words; nothing resets | `MomentRules`, `MomentsRepository`, `day_summary` | S | 1–2 | R4.5 (same Moment machinery) | Fires once per return and never twice in a day; always skippable; fixed-clock tests |
| R4.13 | **Ghost mode, "quiet and focus"** (decided 18 Dec): one switch applies a preset over existing settings: longer quiet hours, fewer Moment types, fewer `enabledModules`, motion and haptics off, Today showing only your top 1 to 3 quests; you still count (no streak freeze, no retreat); with R4.8 it also cuts nudges to one a day; switching it off restores your previous settings exactly | `quietStartMinutes`, `quietEndMinutes`, `momentTypes`, `enabledModules`, `reducedMotion`, haptics, R4.8 | M | 2–3 | R4.8 for the nudge cut only | Switching on then off restores every setting; nothing is written to history; works in both themes |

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
| 11 | Release E | `user_schedule`, `plan_block`, and `routine_templates.intervalDays`, `preferredMinute`, `durationMin`, `topic` (nullable; the reading quest) | R1.7, R1.8, R3.6, R4.1, R4.2 |

**Rules for every version:** additive only; no destructive migration; exported schema JSON (already bundled as assets); a `MigrationTestHelper` test that fills *every* table with synthetic values and proves nothing changes (the pattern in `JourneyRobolectricTest`); backup/restore round trip; `DatabaseMigrations.ALL` updated. Released schemas 4–7 stay immutable.

---

## 6. Releases — what ships when, and the minimal path

Phases above follow your priority order. Releases regroup them into slices you can install and use.

| Release | Theme | Includes | Days | You get |
|---|---|---|---|---|
| **A · v2.1** | Solid base | R0.1–R0.7 | 8–12 | A proven baseline, safe history, one-time tasks, honest UI |
| **B · v2.2** | Better data for the coach | R1.1, R1.2, R1.3, R1.4a, R1.5 (R1.6 dropped) | 9–14 | Food preferences that are asked, real meal suggestions, calories, workout of the day, weight trends, a fixed Gym bug. Schema 9 |
| **C · v2.3** | **Ask New Me** | R2.1–R2.7 | 19–29 | A coach you can type (and optionally speak) to; answers only from your records; logs by chat after you confirm. No schema change; the conversation stays in memory until Release D |
| **D · v2.4** | Remembers and holds you accountable | R3.1–R3.3, R3.5, R4.4–R4.9, R4.12, R4.13 | 24–39 | Memory, missed → why → smaller step, weekly review, nudge budget, notification buttons, a welcome-back after a week away, Ghost mode |
| **E · v2.5** | Plans your day | R1.7, R1.8, R3.4, R3.6, R4.1–R4.3 | 19–28 | A daily plan, rescheduling, personal-care routines, journal, the reading quest that feeds Wisdom |
| F · **deferred (D2)** | Smarter language | R5 | 9–12 (+ 3–5 cloud key) | On-device wording on phones that support it — investigated only after Release C is in use |
| G · **Tier 0 now; rest deferred (D3)** | Alexa | R6 | Tier 0: 1–2 · spike: 1–2 · Tier 1: 13–21 | Routines now (no code); voice logging and briefing investigated after Release C; Tier 2 not planned |
| H · continuous | Hardening | R7 | 10–14 | Security, migration, device and end-to-end gates for every release |
| V · **parked (D9)** | The new look | V1–V7 (§2.5), plus R4.10 and R4.11 | 26–39 | The Dojo × Trail look, code-drawn scenes, the avatar, three badge families, the three ratings and the year counter, light and dark. Starts after Release C is stable; the ratings and the avatar's live stage need only existing records |

**Core total (A–E + H; R4.10 and R4.11 ship with V and are counted there): ≈ 89–136 developer-days** — roughly four to six months full-time for one developer using Copilot, longer part-time. F, G and the visual release V are on top: F and G are deferred and V is parked.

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
- **The visual release V (§2.5, which supersedes Phase 3 packages C–F) is deferred (D9)** until Releases A–C are stable. It touches Today, Moments, Progress, onboarding, Settings and `CelebrationHost` — the same files as R2.5 and R4.5 — so it must not run alongside them. The ratings and the avatar's live stage (R4.10) and the year counter (R4.11) need only existing records, so they ship with V and do not wait for Release D.

## 7. Effort summary and external prerequisites

| Phase | Days | Notes |
|---|---|---|
| R0 Fix critical issues | 8–12 | Prerequisite for everything |
| R1 Improve existing (without R1.4b) | 11–18 | + 4–6 for structured sets (R1.4b) |
| R2 Conversation | 19–29 | 17–26 without voice input |
| R3 Memory | 11–16 | Includes R3.6, the reading quest and Wisdom feed, which ships with Release E |
| R4 Scheduling and accountability | 33–52 | Accountability 21–34 (including R4.10 to R4.13); scheduling 12–18 |
| R5 Language model (deferred, D2) | 9–12 | + 3–5 for a cloud key |
| R6 Alexa (Tier 0 now; rest deferred, D3) | 1–2 / 1–2 / 13–21 / + 2–3 | Tier 0 / spike / Tier 1 / Tier 2 (not planned) |
| R7 Integration and security testing | 10–14 | Runs alongside |
| V Visual release (parked, D9) | 26–39 | Includes R4.10 and R4.11, which are also counted in R4 above; on top of the core total; see §2.5 |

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

**Answered:** D1, D2, D3, D5, D6 and D9 (§2.1), and the visual direction (§2.5).

**Done:** Release A (`v2.1`) and Release B (`v2.2`), both checked against the code (§0 records what the checking changed).

**Now:** Release C, one prompt at a time from `NEW-ME-RELEASE-C-PROMPTS.md`, starting with C0. After each prompt, paste back the real results (test counts from the XML reports, lint, APK) so they can be verified against the code before the next prompt.

**Waiting on you:**
1. **The two phone checklists** (`docs/RELEASE_A_CHECKLIST.md`, rows 1 and 6 first, then `docs/RELEASE_B_CHECKLIST.md`). Release B should not go on a phone before Release A rows 1 and 6 pass.
2. **A reminder's status-bar icon**, while you have the phone: it uses the launcher icon, which Android usually draws as a white blob (first item of the polish list below).
3. **Alexa Tier 0** (no code) whenever you want it, using `NEW-ME-ALEXA-TIER0-GUIDE.md`.
4. **Nothing else is written yet, on purpose:** Release D, Release E and the visual release each get their prompts after the previous release is verified.

**Needed later:** D7 (devices and accounts), D4 (gateway host), Lean v1 or the full core (decide after Release C), what "stable" means in D9, and the open items in §2.5.

**Polish list** (small, verified in the code; bundle into one prompt, or fold into Release D where it touches the same code):
1. Reminder notifications use the full-colour launcher icon as the status-bar icon (`ReminderScheduler.notification()`, `R.mipmap.ic_launcher`). It is an adaptive icon with an opaque background, so Android normally draws a solid white shape. Use a white silhouette like `ic_tracking` (the activity tracker already does) and add a checklist row. Not yet seen on a phone.
2. `NewMeRepository.planMeals` has no past-day guard (`swapMeal` has one) and "Plan my meals" shows on past days, so it can create unmarked "Suggested Plan" meals in history.
3. Lint `PluralsCandidate` ×6, and `workout_week_progress` reads "1 of 1 sessions".
4. `docs/STATUS.md`: the Lint Triage table still describes A6 only.
5. `CoachProfile` treats `workType` "Office" as unknown.
6. `NewMeViewModel.dayDisplayString` falls back to a hard-coded start date ("2026-09-01") while the profile is still loading, so the first frames can read "DAY 109" (a leftover of the early mock data).
7. The rotating companion message, the day counter and the check-in cards are reachable only through the collapsed "Details" section of Today; surfacing them is part of V6.
8. Food and activity entries earn XP per entry (`protein:<id>` 10 XP, `activity:<id>` 25 XP), so deleting and re-adding earns again, on the screens and in the coach (Release C4, "Known behaviour"). Not planned; if it ever matters, key those rewards by date and name.

**What I will not do without your explicit approval:** change source code, schemas or dependencies; start coding sessions; add any network permission; contact Amazon, AWS or any other provider; spend money.
