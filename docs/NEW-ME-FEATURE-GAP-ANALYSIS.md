# NEW ME — Feature Gap Analysis

| | |
|---|---|
| **Audited revision** | `836b6bb` ("new UI", 2 Nov 2026) on `main`; clean working tree, equal to `origin/main` |
| **Audit date** | 13 Dec 2026 |
| **App version** | 2.0 (version code 3), Room schema 7, application ID `com.aistudio.newme.trkfit` |
| **Mode** | Read-only. No source, schema, dependency, build or git changes. No build or test was run. |
| **Companion document** | `NEW-ME-IMPLEMENTATION-ROADMAP.md` |

> **REUSE FIRST. VERIFY SECOND. IMPROVE THIRD. DEVELOP ONLY WHAT IS MISSING.**

## 0. How to read this document

**Status values** (one per feature): `COMPLETE`, `PARTIAL`, `MISSING`, `REQUIRES TESTING`, `PLATFORM LIMITATION`. Where code is complete but its behaviour depends on a real phone (alarms, sensors, OEM battery rules) and no run evidence exists, the status is `COMPLETE` with a "needs device testing" note.

**Evidence.** Paths are relative to `app/src/main/java/com/example/` unless they start with `app/`, `docs/` or name a root file. `path:line` points at what I read.

**Verification marks used in this document**

| Mark | Meaning |
|---|---|
| ✔ | Verified by reading the source in this audit |
| ◐ | Reported by project docs (README, `docs/PHASE2_STATUS.md`), not re-run here |
| ✖ | Cannot be verified without a device or live platform |

**Method.** Full read of the Room entities, DAOs, repositories, the companion engine, routines, moments, reminders, onboarding wiring, manifest, Gradle files and README; targeted keyword searches for every capability named in the brief; external platform facts (Alexa, on-device AI) come from official-documentation research cited in §9–§10.

---

## 1. Executive summary

1. **New Me is a single-module, Android-only, offline app.** ✔ There is no backend, no API and no network capability: `AndroidManifest.xml` declares no `INTERNET` permission, and `app/src/main` contains no HTTP, Firebase, Gemini or WebView code. Only 18 `implementation` entries (including the Compose BOM) are compiled in (`app/build.gradle.kts`). The README states the product contract: *"Private, offline Android habit tracking … No accounts, analytics, synchronization, automatic upload"* (`README.md:3-4`).
2. **The existing "AI" is a deterministic content selector, not a conversational system.** ✔ `CompanionEngine` picks one of 128 canned messages by time of day × mood × progress band × tone, plus an if/else "next move" (`data/companion/CompanionEngine.kt:46-137`, `CompanionContentRepository.kt`, 100 reflections in `ReflectionLibrary.kt`). There is no chat UI, no language understanding, no speech input, no journal and no memory store.
3. **Most of the *data* a coach needs already exists; the *interface, memory and planning layers* do not.** ✔ 36 Room tables, a per-day rollup (`day_summary`), a reward ledger, a routines engine, reminders, a Moments cadence, a 4-tone companion model, offline text-to-speech and encrypted backup are all reusable as they are.
4. **Most onboarding "signals" are not collected at all.** *(Corrected 17 Dec 2026; this finding originally read "collected but never read", which was wrong for the live app.)* ✔ The live seven-step onboarding (`OnboardingFlow.kt`) does not ask for `wakeTimeSlot`, `sleepTimeSlot`, `difficultTimeOfDay`, `trainingFrequency`, `avoidedFoods`, `cookingSituation`, `mealPrepHabit`, `dietaryPreference` or `dietType`; they keep factory defaults ("6–7", "10–11", "Evening", "3 days/week", "", "I cook", "Sometimes", "Vegetarian") for everyone. `workType`, `commonFoods`, `identityTraits` and `startingReason` start blank and are filled later by one-question Moments (`MomentsRepository.prepared`). `weeklyWorkoutsTarget` is editable in Settings but never read by logic. Personalisation therefore needs new questions first, not just new readers.
5. **Genuinely missing (searched, not assumed):** conversational interface; personal memory and journal; a missed-commitment record and postponement tracking; weekly review; a daily scheduler with availability and time-of-day; workout planning (splits, rest days, structured sets); personal-care routines; interval recurrence; one-time task entry in the UI; any voice-assistant or external-AI integration.
6. **Accountability exists but is manual and generic.** ✔ A "Rough day" flow offers nine fixed obstacles with static advice. Nothing detects a missed item, asks about it, or tracks repetition (§6).
7. **Existing issues should be fixed before building on top.** ✔ Deleting a routine cascades away its completions and rewrites past days (`data/routine/RoutinesRepository.kt:99-102`) — this would corrupt any "missed" analytics. The final source is ◐ unverified (files changed after the last recorded test run). Template leftovers (`.env.example`, `metadata.json`) invite shipping an API key inside the APK.
8. **Alexa cannot reach a phone-local database, and the free managed backend is gone.** The brief's "secure API" does not exist and cannot live on the phone. Alexa-hosted skills can no longer be created (since 8 Dec 2026), so any Alexa feature needs a backend **you own** (an AWS Lambda inside the free tier, or a home PC behind a tunnel) plus phone sync. Alexa also cannot listen continuously or start a conversation. This is a decision about the app's offline contract, not just a task (§10, roadmap decisions D1, D3, D4).
9. **"Locally hosted" is already true.** The phone *is* the local host. A home server would duplicate business logic and is not needed for the core coach (§11).
10. **Cheapest valuable path:** deterministic coach core (context builder + tool router + templates) → memory + missed-commitment ledger + weekly review → optional on-device or user-key LLM → Alexa in tiers (Tier 0 needs no code). See the roadmap.

**Scorecard (41 feature blocks):** 10 `COMPLETE` (3 need device testing), 18 `PARTIAL`, 13 `MISSING` (2 also hit platform limits). Details in §4.

---

## 2. Reality check — the brief versus the code

| The brief assumes | What the code shows | Consequence |
|---|---|---|
| Existing API endpoints | **None.** `MainActivity` is the only exported component; `ReminderReceiver` and `ActivityTrackingService` are `exported="false"` (`AndroidManifest.xml`). No content provider, deep link, App Shortcut or assistant hook. | "Alexa → New Me API" is a brand-new component, not an extension. |
| Server-side database and business logic | One Gradle module; Room database `newme_master.db` on each phone (`data/local/NewMeDatabase.kt`); business rules live in on-device repositories. | Local-first is already satisfied; a second hosting tier would duplicate logic. |
| Network/AI plumbing (Gemini, AWS) | No `INTERNET` permission; `usesCleartextTraffic="false"`; zero matches for `HttpURLConnection`, `okhttp`, `retrofit`, `firebase`, `gemini`, `WebView`, `androidx.health` in `app/src/main`. Retrofit/OkHttp/Moshi/Firebase appear only as **unused version-catalog entries** (`gradle/libs.versions.toml`); `app/build.gradle.kts` never references them (CameraX, Coil, DataStore, Play-services-location and Accompanist are present only as commented-out lines). | Every network feature is a *new capability* that changes the privacy posture. |
| Existing conversational AI, retrieval and memory | Canned-message selector; no chat, NLU, LLM, journal or memory (§7). | Conversation and memory are genuinely missing; retrieval and recommendations are partial. |
| Cloud use is acceptable | README and the owner's stated preference: data stays on the device, no automatic upload, user-initiated encrypted backups only. Auto-backup and device transfer are disabled (`android:allowBackup="false"`; `res/xml/data_extraction_rules.xml` and `backup_rules.xml` exclude every domain). | Alexa/cloud-AI are explicit, opt-in design decisions. |
| Skincare, haircare, grooming tracking exists | Zero matches in code or resources (§5-D). | Missing; the Routines engine can host it. |
| Missed-activity recording exists | Only implicit (due and not completed). | Needs a ledger (§5-E3). |

---

## 3. Existing architecture

### 3.1 Stack ✔
Kotlin 2.2.10 · AGP 9.1.1 · Compose BOM 2024.09.00 + Material 3 · Navigation Compose 2.8.9 · Room 2.7.0 with KSP · coroutines 1.10.2 · BouncyCastle 1.83 · core-library desugaring. minSdk 24, targetSdk/compileSdk 36. No dependency-injection framework, no WorkManager, no network library. Release signing reads `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`, `KEY_ALIAS` from the environment; `isMinifyEnabled = false`. About 85 Kotlin files; the largest are `CompanionContentRepository.kt` (1,427 lines of static messages), `OnboardingScreen.kt` (1,395, including a legacy screen), `TodayScreen.kt` (1,163, largely legacy code kept for the "Details" section) and `NewMeViewModel.kt` (940 lines, 89 functions).

### 3.2 Layers ✔

```
UI (Compose)     ui/NewMeApp.kt — 5 tabs (Today, Routines, Plan, Gym, Progress), Settings via profile icon,
                 MomentHost (popup questions), CelebrationHost; screens/ today · routines · plan · gym · progress · system · onboarding
ViewModels       NewMeViewModel (monolith) + RoutinesViewModel, MomentsViewModel, BadgesViewModel; UiWriteQueue serialises writes
Domain / data    repository/ (NewMeRepository, GamificationRepository, DailyProgressRepository, DaySummaryRepository, SettingsRepository)
                 routine/ moment/ reminder/ activity/ cycle/ backup/ companion/ model/ util/NutritionCalculator
Persistence      Room NewMeDatabase v7 — 36 tables, 26 DAOs; SQL triggers on 13 tables → summary_dirty → day_summary rollups
Platform         AlarmManager + ReminderReceiver · ActivityTrackingService (foreground: health|location|specialUse) · offline TextToSpeech
```

### 3.3 Data model — 36 tables ✔

| Group | Tables |
|---|---|
| Profile and settings (2) | `user_profile`, `app_settings` |
| Daily state and rollups (5) | `daily_state` (per-day targets snapshot), `day_summary`, `summary_dirty`, `reward_ledger`, `legacy_reward_exclusions` |
| Nutrition and recovery basics (7) | `meal_plans`, `protein_logs`, `meal_prep_items`, `supplements`, `supplement_logs`, `water_logs`, `sleep_logs` |
| Fitness (8) | `workout_sessions`, `exercise_logs`, `cardio_logs`, `activity_sessions`, `activity_tracks`, `active_tracking`, `tracking_day_totals`, `route_points` |
| Body (1) | `body_measurements` |
| Habits and reminders (5) | `daily_checklist` (one-off tasks), `routine_templates`, `routine_completions`, `environment_tasks` (legacy), `reminders` |
| Reflection and accountability (5) | `daily_checkins`, `reflection_history`, `recovery_logs`, `moment_log`, `friend_connections` |
| Gamification (1) | `achievements` |
| Cycle (1) | `cycle_entries` |
| Integration scaffold (1) | `health_connect_imports` (no working feature) |

### 3.4 Permissions and background work ✔
`POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM`, `ACTIVITY_RECOGNITION`, coarse/fine location (optional GPS routes), foreground-service types `health`, `location`, `specialUse`, `WAKE_LOCK`. **No `INTERNET`.** Reminders use `AlarmManager` (`setExactAndAllowWhileIdle` only for time-sensitive items when permitted, otherwise `setAndAllowWhileIdle`) with reconciliation on boot, time change, time-zone change, package replace and exact-alarm permission change (`data/reminder/ReminderScheduler.kt:58-110`).

### 3.5 Security and privacy posture
- ✔ No network permission; cleartext off; auto-backup and device transfer excluded for every data domain.
- ✔ Encrypted backup: AES-256-GCM, PBKDF2-HMAC-SHA256 600,000 iterations, password of at least 12 characters, cloud document providers rejected, staged restore through Room migrations (`README.md:53-73`, `data/backup/BackupCipher.kt`, `BackupStore.kt`). `BackupStore` enumerates every user table from `sqlite_master` (excluding `summary_dirty` and system tables) at `data/backup/BackupStore.kt:315`, and accepts any backup schema from 4 up to the current version (`BackupStore.kt:175`), rebuilding a staging database from the bundled schema JSON (`:176`) and `DatabaseMigrations.ALL` (`:220`). **New tables are therefore backed up automatically** once their schema JSON is exported (Gradle already bundles `app/schemas`) and migrations are registered.
- ✔ **The live database is not encrypted** (`README.md:55-56`). A journal and conversation history would raise the sensitivity of that file.
- ✔ Cycle reminders use a separate private channel with generic wording (`data/reminder/ReminderScheduler.kt:112,132`).

### 3.6 Quality gates and verification state
- ◐ 71 `@Test` methods in 6 files (`app/src/test/java/com/example/`) produce **72 test cases**, because one Robolectric test runs on two SDK levels (the recorded case `legacy Android supports backup restore and approximate reminder scheduling[24]` is its SDK 24 run). That matches the **72 passing** reported in `docs/PHASE2_STATUS.md` (33 + 23 + 4 + 5 + 2 + 5 from the result files), with lint 0 errors and a 22 MB debug APK.
- ◐ The reported run predates five file edits made later the same morning, including `RoutinesRepository.kt` and `RoutinesViewModel.kt` (found in the previous audit from timestamps), so "passed on the final source" is **unverified**.
- ✖ Not verified anywhere: signed release APK, in-place upgrade on a phone, screen-off tracking, manufacturer alarm restrictions, Android 7/8 and current physical phones, TalkBack (`docs/PHASE2_STATUS.md`, "Remaining Manual Gates").

### 3.7 Template leftovers and unfinished scaffolding ✔
| Item | Evidence | Risk |
|---|---|---|
| Gemini key placeholder | `.env.example`: "Uncomment the line below if your app uses the Gemini API. If left commented out, the key will NOT be packaged in the APK." | Implies a key could be packaged into the APK; never acceptable for this app. |
| Server-side Gemini capability flag | `metadata.json`: `"majorCapabilities": ["MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"]` | Misleading; nothing implements it. |
| AI Studio assets | `public/assets/aistudio/.gitignore`; `googleServices.missing.passthrough=true` in `gradle.properties` | Inert; confusing. |
| Unused catalog libraries | Retrofit, OkHttp, Moshi, `firebase-ai`, Firestore, Auth, App Check, Credentials, Google ID, Play-services-location, Coil, CameraX, DataStore | Dependency noise; invites accidental network features. |
| Unused food content | `data/model/IndianNutritionModels.kt` (12 vegetables, lunch-option enum with macros) has no references outside its own file | Reusable seed for meal planning (R1.2). |
| Health Connect scaffold | `health_connect_imports` table, `importHealthConnectRecord` (`data/repository/NewMeRepository.kt:439-455`), profile flag `usesHealthConnect`; README: "no working Health Connect" | Misleading unfinished feature. |
| UI claims not backed by logic | `ui/screens/gym/GymScreen.kt:67` "Track progressive overload"; `:86` comment "Active Split Selector" (no selector exists) | Promises behaviour that is not implemented. |

---

## 4. Feature matrix (41 blocks)

| ID | Feature | Status | Reuse | Anchor evidence |
|---|---|---|---|---|
| A1 | Nutrition targets (BMR, TDEE, macros, water) | `COMPLETE` | As is | `util/NutritionCalculator.kt` |
| A2 | Meal planning | `PARTIAL` | Extend | `data/repository/MealSuggestions.kt` |
| A3 | Food logging | `PARTIAL` | Extend | `NewMeRepository.kt:211-239` |
| A4 | Calorie tracking | `PARTIAL` | Extend | no consumed-vs-target anywhere |
| A5 | Hydration, sleep, supplements, meal prep | `COMPLETE` | As is | `NewMeRepository.kt:242-303,369-388` |
| B1 | Workout logging | `PARTIAL` | Extend | `ui/screens/gym/GymScreen.kt` |
| B2 | Workout planning (splits, rest days) | `MISSING` | New + reuse log side | no entity or code |
| B3 | Strength progression | `PARTIAL` | Extend | `GymScreen.kt:67,407` |
| B4 | Activity tracker (walk, jog, cycle, dance, swim) | `COMPLETE` (device testing needed) | As is | `data/activity/` |
| B5 | Fitness progress monitoring | `PARTIAL` | Extend | `day_summary` columns |
| C1 | Weight and body measurements | `COMPLETE` | As is | `NewMeRepository.kt:339-366` |
| C2 | Trends and goal progress | `PARTIAL` | Extend | `data/repository/MeasurementTrends.kt` |
| D | Skincare, haircare, grooming | `MISSING` | Via Routines | 0 keyword matches |
| E1 | Recurring schedules | `PARTIAL` | Extend | `data/routine/RoutinesRepository.kt:17-36` |
| E2 | Completion tracking and rewards | `COMPLETE` | As is | `RoutinesRepository.kt` `complete` |
| E3 | Missed-activity detection | `PARTIAL` | Extend | `day_summary`, `RoutineSchedule.isDue` |
| E4 | Reminders and notifications | `COMPLETE` (device testing needed) | Extend | `data/reminder/` |
| E5 | One-off tasks and backlog | `PARTIAL` | Extend | no UI caller of `addChecklistItem` |
| F1 | Habit consistency (streak, score, badges) | `COMPLETE` | As is | `DailyProgressRepository.kt`, `GamificationRepository.kt` |
| F2 | Missed-task reasons and recovery | `PARTIAL` | Extend | `ui/components/FallingOffDialog.kt` |
| F3 | Follow-ups (Moments) | `PARTIAL` | Extend | `data/moment/` |
| F4 | Progress reporting / weekly review | `PARTIAL` | Extend | `ui/screens/progress/ProgressDashboard.kt` |
| F5 | Pattern detection, repeated postponement | `MISSING` | New | no status or query exists |
| F6 | Notification restraint, non-shaming tone | `PARTIAL` | Extend | opt-in, quiet hours, per-open cap |
| F7 | Friend / ally accountability | `PARTIAL` | As is | local notes only |
| G1 | Conversational interface | `MISSING` | New | no chat, NLU or LLM |
| G2 | Context retrieval | `PARTIAL` | Extend | `CompanionContext`, `day_summary` |
| G3 | Personal memory and journal | `MISSING` | New | 0 journal/memory matches |
| G4 | Recommendations (companion engine) | `PARTIAL` | Extend | `CompanionEngine.kt` |
| G5 | Voice (speech out / speech in) | `PARTIAL` | Extend | `util/VoiceCompanion.kt` |
| G6 | Coaching personality | `COMPLETE` | As is | `CompanionModels.kt:10-15` |
| H1 | Daily plan generation | `MISSING` | New | no time-block concept |
| H2 | Availability and work timings | `MISSING` | New | coarse strings, unused |
| H3 | Reading and learning goals | `MISSING` | New | none |
| H4 | Manual rescheduling | `MISSING` | New | none |
| I1 | Alexa / voice assistants | `MISSING` + `PLATFORM LIMITATION` | New | §10 |
| I2 | Smart-home / bulb control | `MISSING` + `PLATFORM LIMITATION` | Via Alexa Routines | §10 |
| I3 | API, network, external AI | `MISSING` (by design) | New, opt-in | no `INTERNET` permission |
| I4 | Health Connect | `MISSING` (scaffold only) | Decide: build or remove | README |
| I5 | Backup and privacy controls | `COMPLETE` (device testing needed) | As is | `data/backup/` |
| I6 | Cycle tracking (opt-in, private) | `COMPLETE` | As is (exclude from coach context) | `data/cycle/CycleRepository.kt` |
| — | Gamification, onboarding, themes | `COMPLETE` | As is | 24 badges, 7-step onboarding, light/dark |

(The last row summarises gamification, onboarding and themes for completeness and is not counted in the 41 blocks.)

---

## 5. Detailed feature analysis

Every block lists: implementation and what works today, source files, API endpoints, database entities, what is missing, recommended change, and reuse. **API endpoints: none** applies to every block (there are none in the app).

### A. Diet and nutrition

#### A1 · Nutrition targets — `COMPLETE`
- **Implementation / works today:** Mifflin-St Jeor BMR; activity multiplier from the chosen activity; goal offsets (fat loss −400 kcal with a 1,300 floor, muscle gain +300, recomposition −200 with a 1,400 floor); protein 1.4–1.8 g/kg clamped to 65–200 g; fat 25 % of calories; carbohydrates from the remainder; water 2.2–3.5 L by body weight; strict input validation (adult age, plausible ranges). Today's targets are snapshotted per day so history keeps its own targets.
- **Files:** `util/NutritionCalculator.kt`; `data/model/CoreTypes.kt` (`NutritionGoal`, `ActivityKind`); `data/repository/NewMeRepository.kt:569-572`; `ui/screens/onboarding/OnboardingFlow.kt:135`.
- **Entities:** `user_profile` (bmr, tdee, calorieTarget, protein/carbs/fat, waterTargetLiters, sleepTargetHours), `daily_state`.
- **Missing:** carbohydrate and fat targets are not in `daily_state`; targets are **not recalculated when weight changes** — `saveMeasurement` updates `currentWeightKg` only (`NewMeRepository.kt:342-363`), so plans never adapt to progress.
- **Recommend:** keep the calculator; add a "suggest recalibration" rule (weight moved ≥ 2 kg since targets were set) as a coach tool, never an automatic change (R1.6).
- **Reuse:** Yes, unchanged.

#### A2 · Meal planning — `PARTIAL`
- **Implementation / works today:** opt-in (`usesRecommendedPlan`) seeding of three meals per day from `MealSuggestions.forDate`. It branches on `dietaryPreference`, **but no screen ever sets that field** (corrected 17 Dec), so every user gets the vegetarian variant. A second fixed set, `NewMeViewModel.applyIndianFoundationMeals()` (button "LOAD INDIAN FOUNDATION MEALS"), treats Vegan as vegetarian and adds paneer and curd. Manual add/edit/delete; meal-prep stock; supplements.
- **Files:** `data/repository/MealSuggestions.kt:7-24`; `NewMeRepository.kt:190-224`; `ui/screens/plan/PlanScreen.kt` (`MealCard` :492, `MealEditDialog` :674 with a 370 kcal default, meal prep :568/:783, supplements :617/:854).
- **Entities:** `meal_plans`, `meal_prep_items`, `supplements`, `supplement_logs`.
- **Missing:** the same three meals every day totalling about **1,270 kcal** (380 + 450 + 440) whatever the user's calorie target (default 2,000); no variety or weekly rotation; `avoidedFoods`, `commonFoods`, `cookingSituation`, `mealPrepHabit` are collected in onboarding but never read (only `Moments` uses `workType`/`commonFoods` for a profile question, `data/moment/MomentsRepository.kt:48-49`); no "what's left today" logic, so "what should I eat for dinner?" cannot be answered meaningfully.
- **Recommend:** replace `MealSuggestions` internals with a rule-based selector over a small bundled catalogue — reusing the **unused** `IndianNutritionModels.kt` content — driven by remaining calories/protein and preferences (R1.2). Keep manual editing.
- **Reuse:** Yes — entities and screens stay.

#### A3 · Food logging — `PARTIAL`
- **Implementation / works today:** completing a planned meal counts its stored protein; a quick "protein food" log stores a food name, portion text and grams of protein (`logProteinFood`); protein icon-grid UI.
- **Files:** `NewMeRepository.kt:211-239`; `data/local/entity/Entities.kt` (`ProteinLogEntity`); `ui/components/QuickActionSheet.kt`.
- **Entities:** `protein_logs`, `meal_plans`.
- **Missing:** no free-form logging of calories, carbohydrates or fat (`protein_logs` has protein only); no food database or portion-to-macro lookup; no photo or voice logging.
- **Recommend:** add a nullable `calories` column (additive migration) to `protein_logs`, or a small `food_logs` table; feed both to the coach (R1.3).
- **Reuse:** Yes.

#### A4 · Calorie tracking — `PARTIAL`
- **Implementation / works today:** calories are stored per planned meal and shown on meal cards; the calorie *target* is displayed in Settings (`ui/screens/system/SystemScreen.kt:95`).
- **Files:** `DailyProgressRepository.kt:46-62` (score), `ui/screens/plan/PlanScreen.kt`.
- **Entities:** `meal_plans.approxCalories`; `day_summary` has **no calorie column**.
- **Missing:** no consumed-versus-target total anywhere in the UI or rollups; the discipline score uses meal-completion fraction and protein, not calories.
- **Recommend:** compute consumed kcal (completed meals + quick logs) in the coach context (R1.3, R2.1).
- **Reuse:** Yes.

#### A5 · Hydration, sleep, supplements, meal prep — `COMPLETE`
- **Implementation / works today:** atomic water increments with a once-only target bonus; sleep logs (also written by Moments); supplement taken/untaken logs; meal-prep stock with portion consumption; XP once per event (tests: concurrent water increments; meal/sleep/workout re-saves).
- **Files:** `NewMeRepository.kt:242-303,369-388`; `ui/components/QuickActionSheet.kt`.
- **Entities:** `water_logs`, `sleep_logs`, `supplements`, `supplement_logs`, `meal_prep_items`.
- **Missing:** nothing required for the brief.
- **Reuse:** Yes.

### B. Fitness

#### B1 · Workout logging — `PARTIAL`
- **Implementation / works today:** one `workout_sessions` row per date (title default "Strength Training", duration, warm-up / strength / cardio / cool-down checkpoints, completed flag, notes); exercises added manually with a **free-text** `setsSummary` (default `"3 sets: 10 reps"`) and free-text `previousPerformance`; cardio logs.
- **Files:** `ui/screens/gym/GymScreen.kt` (checkpoints :113-152, `AddExerciseDialog` :401, default text :407); `NewMeRepository.kt:306-336`; `WorkoutDao` in `data/local/dao/Daos.kt`.
- **Entities:** `workout_sessions`, `exercise_logs`, `cardio_logs`.
- **Missing:** structured sets (reps, weight, effort); exercise library; "repeat last session"; per-exercise history.
- **Recommend:** R1.4b (structured sets as additive tables).
- **Reuse:** Yes — the log side stays.

#### B2 · Workout planning (splits, templates, rest days, schedule) — `MISSING`
- **Implementation:** none. No entity, no logic. `GymScreen.kt:86` carries the comment "Active Split Selector & Overview Card", but the card renders only the session title and checkpoint toggles. `weeklyWorkoutsTarget` and `trainingFrequency` are captured in onboarding and Settings (`ui/screens/onboarding/OnboardingScreen.kt:292`, `ui/screens/system/SystemScreen.kt:484,563`) and **never read** by any planner, reminder or coach rule.
- **Entities:** none for plans.
- **Missing:** weekday→workout mapping, rest days, deload after missed sessions, "what is my workout?".
- **Recommend:** R1.4a `workout_plan_day` table (weekday → workout title or REST); "today's workout" = plan lookup; wire `weeklyWorkoutsTarget`.
- **Reuse:** Partial — `workout_sessions` and `exercise_logs` as the log side.

#### B3 · Strength progression ("progressive overload") — `PARTIAL`
- **Implementation:** a user-typed `previousPerformance` string shown under each exercise; the screen subtitle promises "Track progressive overload" (`GymScreen.kt:67`) but no logic compares sessions.
- **Missing:** structured history, last-session comparison, a simple progression suggestion.
- **Recommend:** R1.4b (rule: if all target reps were met last time, suggest a small increase).
- **Reuse:** Yes.

#### B4 · Activity tracker (walking, jogging, cycling, dancing, swimming and more) — `COMPLETE`, device testing needed
- **Implementation / works today:** user-started foreground session with start/pause/resume/stop, step-counter and optional GPS route, splitting at local midnight, manual fallback; `ActivityKind` covers walking, running, cycling, dancing, swimming, gym, yoga, sports, other.
- **Files:** `data/activity/ActivityTrackingService.kt` (236 lines), `ActivityTrackingRepository.kt` (182), `TrackingRules.kt`; `ui/components/ActivityControls.kt`; manifest foreground-service types.
- **Entities:** `activity_tracks`, `active_tracking`, `tracking_day_totals`, `route_points`, `activity_sessions`.
- **Missing:** run evidence on real phones (screen-off tracking, OEM restrictions) — listed as manual gates in `docs/PHASE2_STATUS.md`. ✖ not verifiable here.
- **Reuse:** Yes.

#### B5 · Fitness progress monitoring — `PARTIAL`
- **Implementation / works today:** per-day `activityMinutes` and `workoutDone` in `day_summary`; a "gym weeks" badge metric (3+ workouts in a week, `data/local/dao/JourneyDaos.kt` `gymWeeks`); steps and distance totals.
- **Missing:** weekly target versus actual; volume or personal-record trends; per-activity history.
- **Recommend:** weekly summary query on `day_summary` (R4.7).
- **Reuse:** Yes.

### C. Body monitoring

#### C1 · Weight and body measurements — `COMPLETE`
- **Implementation / works today:** weight, body-fat %, fat mass, skeletal muscle, waist, BMI, visceral fat, BMR, InBody score and notes with validation and per-date upsert; the profile's current weight follows the latest date.
- **Files:** `NewMeRepository.kt:339-366`; `ui/screens/progress/ProgressScreen.kt` (legacy details), `ProgressDashboard.kt`.
- **Entities:** `body_measurements`, `user_profile` (current/target weight, body-fat and waist targets).
- **Missing:** nothing for recording.
- **Reuse:** Yes.

#### C2 · Trends and goal progress — `PARTIAL`
- **Implementation / works today:** `MeasurementTrends.from` returns the current value and first→last change per metric; the UI shows "Insufficient data" until two dates exist (`data/repository/MeasurementTrends.kt`; `ProgressScreen.kt:122,140-163`).
- **Missing:** windowed trends (7/30/90 days), moving average, weekly rate, progress toward `targetWeightKg`/`targetBodyFatPercent`/`targetWaistCm` (no such calculation found in `MeasurementTrends` or `DailyProgressRules`).
- **Recommend:** pure-Kotlin extension with unit tests (R1.5); expose as the coach tool `getWeightTrend(days)`.
- **Reuse:** Yes.

### D. Personal care

#### D · Skincare, haircare, grooming — `MISSING`
- **Evidence:** a case-insensitive search of all of `app/src/main` (code and resources) for *skincare, haircare, groom, shave, beard, moisturiser, sunscreen, toothbrush, floss, face wash, cleanser* returned **0 matches**.
- **What can carry it today:** the Routines engine — categories (`MORNING`, `AFTER_WORK`, `LEAVING_HOME`, `BEFORE_SLEEP`, `WEEKLY`, `MONTHLY`), recurrence (daily, weekdays, weekly, month-day), reminders, once-only XP and opt-in starter packs (`data/routine/RoutinesRepository.kt:17-67`; packs: morning, tidy, leaving, wind-down, healthy — none are personal care).
- **Missing even via Routines:** interval recurrence ("every 3 weeks" — haircut, nail trim; monthly only supports a day of the month); AM/PM ordering; optional notes (product, shade).
- **Recommend:** an opt-in "Personal care" starter pack and category (`category` is a string, so no schema change); interval recurrence and preferred time (R1.7, R1.8).
- **Reuse:** Yes, about 90 % via Routines.
- **Entities:** `routine_templates`, `routine_completions`, `reminders`.

### E. Routines and habits

#### E1 · Recurring schedules — `PARTIAL`
- **Implementation / works today:** `RoutineSchedule.isDue` for daily, selected weekdays, weekly and monthly (clamped to month end); start date; `RoutineSchedule.next`.
- **Files:** `data/routine/RoutinesRepository.kt:17-36`; `ui/screens/routines/RoutinesScreen.kt`.
- **Entities:** `routine_templates`, `routine_completions`.
- **Missing:** one-time and "every N days" recurrence; end date or archive — `delete` cascades the completions (`RoutinesRepository.kt:99-102`) and an inactive template is non-due on *every* date, so editing or removing a routine **rewrites past days**; no time of day or duration.
- **Recommend:** previously planned Phase 3 package B (ONCE, `endDate`, archive, edits apply from tomorrow) plus interval recurrence and time/duration (R0.4, R1.7, R1.8).
- **Reuse:** Yes.

#### E2 · Completion tracking and rewards — `COMPLETE`
- **Implementation / works today:** `routine_completions` (key: template + date); completing awards 10 XP once through the ledger key `routine:<id>:<date>`; undo never removes XP; per-day done/total counts feed `day_summary`.
- **Files:** `data/routine/RoutinesRepository.kt` (`complete`), `data/repository/GamificationRepository.kt` (`reward`).
- **Entities:** `routine_completions`, `reward_ledger`, `day_summary`.
- **Reuse:** Yes.

#### E3 · Missed-activity detection — `PARTIAL` (implicit only)
- **Implementation:** a miss is implicit — due and not completed. `day_summary.routineDone/routineTotal` and `tasksDone/tasksTotal` give per-day miss *counts* for days the app initialised.
- **Files:** `data/repository/DaySummaryRepository.kt`; `data/local/dao/JourneyDaos.kt` (`missing()` joins from `daily_state`); `RoutineSchedule.isDue` (a pure function).
- **Entities:** `day_summary`, `daily_state`, `routine_templates`, `routine_completions`.
- **Missing:** (1) no per-item missed record; (2) **days the app was never opened have no `daily_state` or `day_summary` row** (reminder delivery deliberately does not seed a day, `docs/PHASE2_STATUS.md`), so absence is invisible instead of counted as missed; (3) history is mutable (see E1).
- **Recommend:** R4.4 — materialise a `commitment_event` ledger idempotently from templates × dates (not from `daily_state`), after history is made stable.
- **Reuse:** Yes — `isDue` is reusable as is.

#### E4 · Reminders and notifications — `COMPLETE`, device testing needed
- **Implementation / works today:** per-item opt-in reminders for tasks and routines, a private cycle reminder, quiet hours (default 22:00–07:00), exact timing only for time-sensitive items with permission, reconciliation on reboot/time/zone/package changes; reminders off by default.
- **Files:** `data/reminder/ReminderRepository.kt:45-75,107-130,133`; `ReminderScheduler.kt:58-110`; manifest receiver.
- **Entities:** `reminders`, `app_settings` (quiet hours, `taskRemindersEnabled`).
- **Missing:** notification action buttons (there is **no `addAction`** anywhere in `data/reminder/`), so nothing can be marked done or snoozed from the notification; no daily nudge cap; no adaptive timing (for example `difficultTimeOfDay`).
- **Recommend:** R4.8 nudge budget, R4.9 notification actions.
- **Reuse:** Yes.

#### E5 · One-off tasks and backlog — `PARTIAL` (data layer only)
- **Implementation:** `daily_checklist` rows (date, section, title, `xpReward`) with `addChecklistItem` (`NewMeRepository.kt:180`, `viewmodel/NewMeViewModel.kt:374`). **No UI calls it** after the Phase 2 redesign, so a user cannot add a one-time task; there is no carry-over or backlog.
- **Entities:** `daily_checklist`.
- **Recommend:** previously planned "Add quest" (ONCE recurrence) in Phase 3 package B, then rescheduling (R4.3).
- **Reuse:** Yes.

### F. Accountability

#### F1 · Habit consistency — `COMPLETE`
- **Implementation / works today:** streak (consecutive days with the daily goal met), longest streak, perfect days; discipline score (nutrition 25, protein 15, movement 20, water 10, sleep 15, habits 5); 24 badges; XP and levels from the reward ledger; streak computed by SQL over `day_summary` and by a pure function.
- **Files:** `DailyProgressRepository.kt:36-100`; `GamificationRepository.kt`; `JourneyDaos.kt` (`streak`, `totals`, `comebacks`).
- **Entities:** `day_summary`, `reward_ledger`, `achievements`, `user_profile`.
- **Reuse:** Yes.

#### F2 · Missed-task reasons and recovery — `PARTIAL`
- **Implementation / works today:** "Rough day" → `FallingOffMinimumViableDayDialog` / `FallingOffDialog` with **nine fixed obstacles** (Too tired, Work pressure, Travel, No food available, Missed gym, Junk food cravings, Poor sleep, Lost motivation, Sick / rest day), each with four minimum-viable actions; the choice is saved to `recovery_logs` and sets recovery mode.
- **Files:** `ui/components/FallingOffDialog.kt:27-125`; `ui/screens/today/TodayScreen.kt:1010`; `ui/screens/today/TodayDashboard.kt:119`; `NewMeRepository.kt:391-418`; `NewMeViewModel.kt:300-305,667-670`.
- **Entities:** `recovery_logs` (date, obstacleReason, planSelected, isCompleted).
- **Defect found 18 Dec (not in the original audit):** the recovery mode this flow switches on (`user_profile.isRecoveryActive`) is never switched off: `NewMeRepository.restoreMomentum` has no caller outside one test. `user_profile.recoveryDays` is never incremented (the Progress stat is always 0), `recovery_logs.isCompleted` is never set, and no screen shows the saved plan. The flow is reachable from the ⋮ menu on Today ("Rough day") and from a red button in the collapsed "Details" section. Fix: prompt C3b; redesign: R4.5–R4.6.
- **Missing:** the user must start it (nothing triggers it from a missed item); one record per date, not per commitment; advice is static and generic ("Double scoop whey protein", "Perform 50 pushups + 50 bodyweight squats") and ignores diet preference or the missed item; no classification of genuine fatigue/illness versus avoidance; no analytics.
- **Recommend:** keep the nine obstacles as the **reason vocabulary** (they already separate "Too tired" and "Sick / rest day"); attach reasons to specific commitments; turn the action lists into per-item "smaller alternatives" (R4.5, R4.6).
- **Reuse:** Yes.

#### F3 · Follow-ups (Moments) — `PARTIAL`
- **Implementation / works today:** one popup per eligible app open per part of day — morning (sleep, mood, focus), midday (energy, hydration), evening (mood, win); a "comeback" Moment after two or more idle days; Later up to three times then auto-skip; Skip always available; check-in reward once. Partial answers persist as JSON.
- **Files:** `data/moment/MomentRules.kt:24-38`, `MomentsRepository.kt`, `ui/components/journey/MomentHost.kt`.
- **Entities:** `moment_log` (status, snoozeCount, answers), `daily_checkins`.
- **Missing:** nothing asks about a *specific* missed commitment; the comeback Moment can likely recur every day of an absence (`MomentRules.kt:30` only checks logs for the current day; unverified by a test).
- **Recommend:** add a "missed" Moment type (max one per day) with the nine reasons as chips (R4.5).
- **Reuse:** Yes — the natural vehicle for "why?".

#### F4 · Progress reporting / weekly review — `PARTIAL`
- **Implementation / works today:** month calendar marking goal-met days, badges, level/XP, a sleep↔mood observation once three paired days exist (`ui/screens/progress/ProgressDashboard.kt`), body trends.
- **Missing:** no weekly or monthly review screen or text (the only "week" strings are a Routines filter and a badge hint); no narrative summary.
- **Recommend:** R4.7 weekly review built from `day_summary` aggregates — every input already exists.
- **Reuse:** Yes.

#### F5 · Pattern detection and repeated postponement — `MISSING`
- **Evidence:** no postponed/skipped status for tasks or routines; no multi-week queries other than streak, totals and gym weeks; the only cross-signal logic is the sleep↔mood count.
- **Recommend:** R4.4 (ledger) and R4.7 (rules: same item missed ≥ 3 times in 14 days; weekday patterns; mood/sleep correlation).
- **Reuse:** New logic over existing tables.

#### F6 · Notification restraint and non-shaming tone — `PARTIAL` (by design)
- **Implementation / works today:** reminders are opt-in; quiet hours; at most one Moment per open; Later→Skip cap; supportive copy ("A missed task is just data", `data/companion/CompanionContentRepository.kt:592`).
- **Missing:** a global daily nudge budget, cooldown after dismissal, escalation rules; a content audit of the STRICT tone ("Push me when I'm avoiding what I know I should do").
- **Recommend:** R4.8.
- **Reuse:** Yes.

#### F7 · Friend / ally accountability — `PARTIAL` (local notes only)
- **Implementation:** `friend_connections` + `FriendAccountabilityCard`: "Stored only here. These entries do not connect or synchronize devices." Shown in Settings only when entries exist (`ui/screens/system/SettingsHub.kt:69`). README: "no working … friend synchronization".
- **Recommend:** for two users, a manual, privacy-preserving share (weekly summary text the user sends through any messenger) meets the need without sync — a suggestion, not in the brief.
- **Reuse:** Yes.

### G. Existing AI, memory and voice

#### G1 · Conversational interface — `MISSING`
- **Evidence:** no chat screen, no command parser, no `SpeechRecognizer`/`RecognizerIntent`, no LLM client; the app has no network capability.
- **Recommend:** R2.x.

#### G2 · Context retrieval — `PARTIAL`
- **Implementation / works today:** `CompanionContext` (profile, discipline score, protein, water, workout done, sleep logged, goal) built in `NewMeViewModel.kt` (~lines 250-257); `DailyProgressRepository.records(date)` aggregates one day; `day_summary` and its DAO aggregates cover many days.
- **Missing:** DAO reads are mostly per-date; bounded multi-day reads exist only as `getRecentSleepLogs` (7 days), `getRecentCardioLogs` (30), all measurements, all activity sessions and `day_summary`; no single read-only, privacy-filtered, size-bounded "coach context".
- **Recommend:** R2.1 `CoachContext` builder.
- **Reuse:** Yes.

#### G3 · Personal memory and journal — `MISSING` (profile fields only)
- **Evidence:** a search for journal/diary/memory/note finds no feature code (the only hit is SQLite's journal mode in `BackupStore.kt:221`). Static preferences live in `user_profile`: `identityTraits`, `startingReason`, `goalDescription`, `selectedGoals`, `primaryGoal`, `companionTone`, `dietaryPreference`, `commonFoods`, `avoidedFoods`. `moment_log.answers` keeps per-Moment JSON; `daily_checkins` stores mood plus reflection prompts (`mattersMost`, `practiceVirtue`, `refuseToLeaveUnfinished`) — the closest thing to a journal, but structured, not free text.
- **Missing:** permanent versus temporary information ("I have a cold this week" should expire); free-text journal; conversation history; relevance-based recall.
- **Recommend:** R3.x (`coach_memory`, `journal_entry`, `coach_message`).
- **Reuse:** Profile fields become the seed memory; new tables are additive.

#### G4 · Recommendations (companion engine) — `PARTIAL`
- **Implementation / works today:** `CompanionEngine.generateCompanionMessage` selects one of **128** canned messages (`CompanionContentRepository.kt`, selection at `CompanionContentRepository.kt:1431`) by time of day, mood, progress band and tone with deterministic rotation; the "next move" is an if/else on water, protein, workout and sleep (inside `generateCompanionMessage`, `CompanionEngine.kt`); identity echo ("Remember: you are becoming …"); recovery override. **100** reflections (`data/local/content/ReflectionLibrary.kt`) avoid repeats using `reflection_history` (last 20).
- **Missing:** no use of multi-day history; no explanation of *why* a suggestion appears; text is not parameterised by user data beyond the name and one trait.
- **Hidden by default (found 18 Dec):** the engine's message, identity echo and suggested action are rendered only inside the collapsed "Details" section of Today (`LegacyTodayDetails`, `TodayScreen.kt:187-294`); the dashboard itself shows a static three-way line (`companion_goal_met`, `companion_empty`, `companion_next`) and a greeting from string resources. So the data-driven, motivating messages you asked for are not on the first screen. Fix: V6.
- **Recommend:** keep as the offline fallback voice of the coach; add data-driven templates (R2.4).
- **Reuse:** Yes.

#### G5 · Voice — `PARTIAL`
- **Implementation / works today:** speech output only through offline Android text-to-speech voices; it refuses network voices and tells the user to install an offline voice (`util/VoiceCompanion.kt`; `NewMeViewModel.kt:871`). Spoken on an explicit button press (`ui/screens/today/TodayScreen.kt:210-212`). Profile flags `speakMorning/Midday/Evening` are stored (`data/local/entity/Entities.kt:43-45`) but nothing reads them, so there are no automatic spoken briefings.
- **Missing:** speech input; automatic briefings.
- **Recommend:** R2.6 (on-device speech recogniser only; hide the microphone if unavailable), reusing `VoiceCompanion` for spoken replies.
- **Reuse:** Yes.

#### G6 · Coaching personality — `COMPLETE`
- **Implementation:** four tones — Calm, Direct, Strict, **Balanced** — chosen in onboarding; Balanced is defined as *"Support me when I'm struggling. Challenge me when I'm making excuses."*, which is the requested "supportive, moderately firm" personality; default `companionTone = "BALANCED"` (`data/companion/CompanionModels.kt:10-15`, `Entities.kt` profile).
- **Recommend:** keep Balanced as the default; audit Strict-tone wording before reuse.
- **Reuse:** Yes.

### H. Scheduling

#### H1 · Daily plan generation — `MISSING`
- **Evidence:** no time-block concept. Routines have no time, reminders have `minuteOfDay`, meals have a free-text `time` ("08:00 AM"), checklist items only a `section`. Today shows a ranked list of up to five quests (`ui/screens/today/TodayDashboard.kt`).
- **Recommend:** R4.2 — a deterministic planner, not an LLM job.

#### H2 · Availability and work timings — `MISSING`
- **Evidence (corrected 17 Dec):** the live onboarding collects none of `wakeTimeSlot`, `sleepTimeSlot` or `difficultTimeOfDay`; they hold factory defaults for everyone, and no logic reads them. The app records no wake time or bedtime reliably (quick sleep logs store minutes and quality only).
- **Recommend:** R4.1 — seed a structured availability model from these answers; no new questions at first.

#### H3 · Reading and learning goals — `MISSING`
- **Evidence:** no entity or UI; the only trace is a morning Moment option "Learn" stored in `moment_log.answers` (`data/moment/MomentRules.kt`, `MomentCatalog`).
- **Recommend:** model as Routines with a "Learning" category plus a weekly target (R1.7).

#### H4 · Manual rescheduling — `MISSING`
- **Recommend:** R4.3.

### I. Integrations and platform

#### I1 · Alexa and voice assistants — `MISSING`, with `PLATFORM LIMITATION` — see §10.
#### I2 · Smart-home and bulb control — `MISSING`, with `PLATFORM LIMITATION` — see §10.

#### I3 · API, network and external AI — `MISSING` (by design)
- **Evidence:** no `INTERNET` permission; no HTTP client compiled in; the README contract; inert template leftovers (§3.7).
- **Recommend:** keep the default build network-free; any network feature belongs in an opt-in build variant (roadmap D1).

#### I4 · Health Connect — `MISSING` (scaffold only)
- **Evidence:** `health_connect_imports` table, `importHealthConnectRecord` (`NewMeRepository.kt:439-455`), `usesHealthConnect` flag; no dependency, permission or reader. README: "There is no working Health Connect".
- **Recommend:** decide — build it (read steps/sleep/weight from Android's on-device store; still no cloud) or remove the scaffold so the UI stops implying it exists.

#### I5 · Backup and privacy controls — `COMPLETE`, device testing needed
- See §3.5. Encrypted export/restore, staged migration, reset, recalibration that keeps XP, cycle opt-out that hides but keeps history.

#### I6 · Cycle tracking (opt-in, private) — `COMPLETE`
- **Implementation:** period dates and optional symptoms; estimates only after three reliable starts; reminders off by default with generic private wording; history hidden (not deleted) when disabled.
- **Files:** `data/cycle/CycleRepository.kt`; `ui/components/CycleControls.kt`; entity `cycle_entries`.
- **Recommend for the coach:** **exclude cycle data from coach context, memory, Alexa snapshots and any cloud request by default**; make inclusion an explicit per-feature opt-in.

---

## 6. Existing accountability — assessment

**What works and should be kept**
- A trustworthy consistency core: ledger-based XP once per event, streak from per-day summaries, discipline score, 24 badges, "XP is never removed after a missed day" policy.
- A humane recovery flow: nine obstacle categories (already distinguishing "Too tired" from "Sick / rest day") with minimum-viable actions, saved to `recovery_logs`.
- Restraint by design: opt-in reminders, quiet hours, one Moment per open, Later → Skip after three.
- A tone model whose default (Balanced) matches the requested personality.

**What is missing or weak**
1. **Not proactive.** The user must open the "Rough day" menu; nothing detects a missed item (`TodayDashboard.kt:119`).
2. **Day-level, not commitment-level.** One `recovery_logs` row per date; no link to the routine, task, meal or workout that was missed.
3. **Generic advice.** Static lists written for one persona (whey protein, 50 push-ups, "no late-night work past 10:30 PM").
4. **No classification or learning.** The nine reasons are stored as text; no rule distinguishes genuine fatigue/illness from repeated postponement; nothing counts repeats.
5. **Absence is invisible.** A day the app was not opened has no summary row, so it is neither "missed" nor "unknown" (E3).
6. **No weekly review** (F4) and **no notification budget** (F6).
7. **Mutable history.** Deleting a routine erases its completions and changes past days (E1), which would poison any analytics.
8. **Friend accountability is local notes only** (F7).

**Verdict:** a good *foundation* (data, tone, vocabulary, restraint). The *engine* — detection → ask why → classify → adapt → review — does not exist. Most of the engine's inputs are already stored; what is missing is the ledger, the rules and the review.

---

## 7. Existing "AI" — assessment

- **What it is:** a rule-based content selector. Inputs: hour of day, a mood string parsed from check-ins, discipline-score band, tone, recovery flag, protein/water/workout/sleep status. Output: one canned message + one suggested action. Deterministic and offline by construction.
- **Strengths:** zero cost, zero latency, no privacy exposure, testable (the suite includes "local companion is deterministic and does not assume location or a workout plan"), and a ready-made content library that can be the coach's **fallback voice**.
- **Limits:** no free-text understanding; no multi-day memory; no questions answered from data; no learning; messages are not parameterised by real figures; the generated "voice text" is just greeting + message.
- **Not present:** LLM, embeddings, retrieval, function-calling, guardrails, evaluation set, conversation log.

---

## 8. Requirements from the brief — status against the code

### 8.1 Intelligent personal coach
| Requirement | Today | Status | Feature |
|---|---|---|---|
| Understand goals and preferences | Captured in the profile; about ten fields never read | `PARTIAL` | G3, A2 |
| Prepare daily plans | None (ranked quest list only) | `MISSING` | H1 |
| Recommend appropriate activities | Next-move rules (water, protein, workout, sleep) | `PARTIAL` | G4 |
| Monitor completed and missed commitments | Completions and `day_summary`; no missed ledger | `PARTIAL` | E3 |
| Adjust future plans from history | None; targets, meals and workouts are static | `MISSING` | A1, A2, B2 |
| Personalised feedback | Tone/mood/progress-banded canned text | `PARTIAL` | G4 |
| Identify recurring behavioural patterns | None | `MISSING` | F5 |
| Supportive, moderately firm personality | Balanced tone exists | `COMPLETE` | G6 |

### 8.2 Conversational AI and personal memory
| Requirement | Today | Status | Feature |
|---|---|---|---|
| Talk to New Me naturally | None | `MISSING` | G1 |
| Answer from app data, never invent history | Data is readable; no interface or grounding layer | `PARTIAL` | G2 |
| User preferences / long-term goals | Profile fields | `PARTIAL` | G3 |
| Recurring routines | `routine_templates` | `COMPLETE` | E1 |
| Historical activity | Many tables plus rollups | `COMPLETE` | — |
| Daily journal entries | None | `MISSING` | G3 |
| Conversation context | None | `MISSING` | G1, G3 |
| Permanent versus temporary information | None | `MISSING` | G3 |

### 8.3 Accountability engine
| Requirement | Today | Status | Feature |
|---|---|---|---|
| Identify missed activities | Derivable, not recorded | `PARTIAL` | E3 |
| Ask why | Manual "Rough day" flow | `PARTIAL` | F2 |
| Fatigue/illness versus postponement | Nine labels, no logic | `PARTIAL` | F2 |
| Suggest smaller alternatives | Static lists | `PARTIAL` | F2 |
| Track repeated postponements | None | `MISSING` | F5 |
| Weekly reviews | None | `MISSING` | F4 |
| Avoid excess notifications and shaming | Opt-in, quiet hours, per-open cap; no global budget | `PARTIAL` | F6 |

### 8.4 Intelligent daily scheduling
| Input | Today | Status | Feature |
|---|---|---|---|
| Work timings | Coarse string, unused | `MISSING` | H2 |
| Recurring routines | Yes, without time of day | `PARTIAL` | E1 |
| Gym and rest days | No plan | `MISSING` | B2 |
| Meal schedules | Meal times as text | `PARTIAL` | A2 |
| Personal-care routines | Not present | `MISSING` | D |
| Reading and learning goals | None | `MISSING` | H3 |
| Outstanding tasks | Data layer only | `PARTIAL` | E5 |
| User availability | None | `MISSING` | H2 |
| Manual changes and rescheduling | None | `MISSING` | H4 |

### 8.5 Alexa — see §10.

---

## 9. Conversational AI feasibility

**Verdict.** Feasible now **without any language model.** A deterministic intent router, a read-only context, typed tools and templates can answer every example question in the brief from the user's own records, once four data gaps are closed (workout plan, meal suggestions, windowed trends, missed-commitment ledger). A model is an optional enhancer, never a prerequisite. Research below was done on 13 Dec 2026 from official documentation; evidence tags: **[O]** official doc, **[C]** community measurement, **[E]** estimate.

### 9.1 Can the brief's example questions be answered from existing data?

| Question | Data and code that exist today | Ready? | Gap |
|---|---|---|---|
| "What should I do today?" | One-off tasks + routines due (`data/routine/RoutinesRepository.kt` `quests`, `DailyProgressRepository.observeDay`), meals, workout status, goal progress | Data yes; no interface | G1 |
| "What is my workout?" | Only today's `workout_sessions` row (default title "Strength Training"); no plan | **No** | B2 |
| "What should I eat for dinner?" | `MealSuggestions` fixed dinner; no "remaining today" logic | Partly | A2, A4 |
| "How has my weight changed?" | `MeasurementTrends` first→last change | Partly | C2 |
| "What did I miss this week?" | `day_summary` counts per day; templates + `isDue` | Partly (days the app was not opened are invisible; no per-item record) | E3 |
| "Record my completed workout" | `saveWorkoutSession`, `logActivitySession`, once-only rewards | Write path yes; no interface | G1 |
| "I am feeling unmotivated today" | `parseMoodState` (Unmotivated), the "Lost motivation" obstacle, message library | Parts exist | G1, F2 |

Five of seven need no new *data*; two need data work first (workout plan, missed ledger). The common missing piece is the **interface and glue**.

### 9.2 Options compared (research)

| Option | Privacy | Cost for two users | Effort | Fit | Main caveat |
|---|---|---|---|---|---|
| **Rules + SQL + templates** | Best: no model, no network | ₹0 | Medium | **Default foundation** | Stiff wording; needs a tuning loop |
| Gemini Nano via ML Kit GenAI (Prompt API, GA) | On-device, isolated by AICore | ₹0 | Low–Medium | Only if a phone is on the supported list | Android 14+, ≈ 4,000-token context, **foreground-only**, model managed by AICore (first use needs internet); structured output and function calling still experimental |
| Gemma 4 E2B via LiteRT-LM (Apache-2.0) | On-device | ₹0; 2.6 GB file | Medium | Opt-in on 8 GB+ phones | Flagship ≈ 47 tokens/s, but **mid-range ≈ 7–8 tokens/s** → a 3-sentence reply takes ≈ 15–20 s at a ≤ 600-token prompt **[E]**; GPU path unstable on some chipsets **[C]** |
| Small classifier or embeddings | On-device | ₹0 | Medium–High | Marginal at ~20 intents | Only worth it if a "didn't understand" log shows misses |
| Cloud API with the user's **own paid key** | Data leaves the phone; paid tiers not used for training | ≈ ₹45–240 per month on a cheap tier (1,800 exchanges/month, 2K-token prompt) **[E]** | Low–Medium | Optional upgrade | **Never a free tier** (Gemini free tier uses content to improve products); never ship a key in the APK |
| Firebase AI Logic | As cloud, plus a Google proxy | Same API cost, billing account | Medium | **Not recommended** | Adds a Firebase project and one shared key, no privacy gain |
| Home PC (Ollama or LM Studio over Tailscale) | Stays on your hardware | ≈ electricity | Medium–High | Optional | PC must stay on; Ollama has no authentication by default |
| Assistant / Gemini hooks (App Actions, AppFunctions) | — | — | — | **Not realistic** | Need Play Console registration or Android 16+ developer-preview programs; not for a sideloaded app |

### 9.3 What the research means for New Me

1. **Rules cover most of the job.** About 20 English (en-IN) intents reach **≥ 90 %** on the phrasings the two users actually use after one or two weeks of tuning from a local "didn't understand" log; first-time paraphrases land around 70–85 % **[E]**, and "Did you mean…" chips recover most misses.
2. **Where a model genuinely helps:** paraphrase tolerance, multi-intent requests ("log my run and how's my week"), empathic open turns ("I'm feeling unmotivated"), varied wording, narrative weekly reviews, summarising journal text. It adds nothing for numbers, dates or decisions — those stay in code.
3. **On-device model depends on the phones.** Gemini Nano is listed for the Pixel 9/10/11, Galaxy S25/S26 families, OnePlus 13/15, vivo X200/X300, OPPO Find X8/X9 and a few others; most mid-range phones are not listed **[O]**. Indian SKUs were not verified. **The audit needs your phone models** (decision D7); the roadmap includes a one-day spike per phone (R5.2).
4. **Keep the app network-free.** If you opt into the 2.6 GB Gemma model, import the file from storage instead of downloading it inside the app.
5. **No vector database.** Thousands of rows are handled by SQL aggregates (the real memory); a few hundred journal entries or facts need FTS4 + recency + tags. Room's `@Fts4` works on all API levels; FTS5 is not guaranteed by the platform SQLite. Embeddings only if logs later show recall misses.
6. **Voice input must be on-device or absent.** The default Android recogniser is "likely to stream audio to remote servers" **[O]**, which would break the offline contract. Use the on-device recogniser where `isOnDeviceRecognitionAvailable` and `checkRecognitionSupport` pass for en-IN; otherwise hide the microphone. Offline en-IN availability is **unverified**; ML Kit's speech API lists en-US and hi-IN, not en-IN. Speech output already uses offline TTS (`util/VoiceCompanion.kt`).
7. **Lightweight Assistant-style entry points** that do work for a sideloaded app: App Shortcuts ("Log workout", "Today's plan", "Ask coach"), a widget or quick-settings tile, and deep links.

### 9.4 Safety rules to build in code before any generated text ships
- **Scope:** general wellness only; no diagnosis, treatment, medication or supplement advice; disclose "AI, not a clinician".
- **Diet and weight:** no rate-of-loss coaching beyond the user's own goal, no "earn/burn off food", no shaming. A deterministic **soft mode** (no numbers, no weight talk, suggest a professional) on rapid loss, very low logged intake, or restriction/binge wording. (A comparable eating-disorder chatbot was withdrawn in 2023 after giving deficit targets.)
- **Mood and self-harm:** a deterministic keyword pre-filter runs *before* any router or model; on a match the app shows a fixed supportive script, drops the "firm" tone, and offers Tele-MANAS 14416 / 1-800-891-4416 (free, 24×7) and 112. "Unmotivated" is **not** a crisis: gentle small steps, and a suggestion to talk to someone if low mood lasts two weeks or more.
- **Cycle data:** on-device only; excluded from every cloud or home-PC prompt unless the user opts in per field; never logged.
- **Grounding:** the model never touches the database; code builds a FACTS packet with explicit "no data" markers; every number or date in a reply must appear in FACTS or the reply falls back to a template; writes require confirmation; journal text is treated as data, not instructions.
- **Tone:** firm about commitments and plans, never about body or appearance; soft mode overrides.

### 9.5 Uncertainties
Hugging Face model cards and some vendor docs were not fetchable, so some figures come from Google's LiteRT-LM tables and search excerpts; mid-range speeds come from two community devices; Gemini API pricing pages were read from crawled excerpts (verify before committing money); unverified: Indian SKUs on the Nano list, offline en-IN speech recognition, exact API levels of the on-device speech APIs, and the current stability of Room 3.0. The roadmap's R5.2 spike replaces these estimates with measurements on your own phones.

**Sources (accessed 13 Dec 2026):** ML Kit GenAI (developers.google.com/ml-kit/genai, `/prompt/android`) · AICore device list (support.google.com/android/answer/17065362) · LiteRT-LM (developers.google.com/edge/litert-lm, github.com/google-ai-edge/LiteRT-LM) · Gemma 4 announcement (blog.google, 2 Apr 2026) · community benchmarks (github.com/blyzai/lexa-edge-benchmarks; google-ai-edge/gallery issue #1188) · Gemini API terms and pricing (aistudio.google.com/docs) · OpenAI and Anthropic pricing and data-retention pages · Firebase AI Logic docs · Android Keystore, SpeechRecognizer, WorkManager, App Standby and foreground-service docs (developer.android.com) · Ollama FAQ and Tailscale pricing · APA health advisory on AI chatbots (10 Nov 2025) · FDA general-wellness guidance (Jan 2026) · Tele-MANAS (telemanas.mohfw.gov.in).

## 10. Alexa integration feasibility

**Verdict.** Feasible **in part**, as a *private custom skill* plus a small internet-facing backend plus a phone sync client. Four of your seven use cases work when you (or a routine you built) start them. Others hit hard platform limits: Alexa **cannot listen continuously**, **cannot start a conversation**, and **cannot reach a database that lives on your phone** — so every Alexa feature must pass data through a gateway, which breaks the app's offline contract unless you choose the minimal tiers in §10.4. Researched on 13 Dec 2026 from Amazon's documentation (sources below). I re-checked the three most decision-relevant deprecations on Amazon's own page (marked ✔).

### 10.1 Platform facts and limits

| Topic | What the documentation says | Status |
|---|---|---|
| Skill type | Only a **custom skill** fits these use cases (you define intents and slots; Alexa calls your HTTPS endpoint or Lambda). The Smart Home API exposes your own devices; Alexa Conversations is beta and unnecessary; Alexa+ builder tools (AI Action SDK, MCP add-ons and similar) are "available to select partners". | Custom skill: feasible. Alexa+ tools: `PLATFORM LIMITATION` |
| Invocation | "Alexa, open <name>" starts a session; "Alexa, ask <name> to …" is one shot. The invocation name needs two or more words and must be distinctive. India uses **en-IN and hi-IN**, served from Alexa's EU region. | Feasible |
| Session | With the session left open, the microphone stays on for "a few seconds", then one reprompt, then the session ends. The endpoint must answer within **8 seconds** (progressive responses do not extend this); response ≤ 120 KB; speech ≤ 8,000 characters. Exact mic timings are not published. | Limits apply |
| **Continuous listening** | **No.** Devices detect the wake word locally; audio goes to the cloud only after the wake word or a button press. "Follow-Up Mode" is a device setting that skills cannot control. | `PLATFORM LIMITATION` |
| **Skill-started conversation** | **No.** A skill cannot start speech or a session. Outbound channels are notifications, reminders and routines the user builds. | `PLATFORM LIMITATION` |
| Proactive notifications | Fixed templates only (weather, sports, message alert, order status, occasion, trash collection, media, game invite); there is no coaching schema. The user must enable notifications; delivery is a yellow ring and the user must then ask "what are my notifications". There is a per-customer 24-hour cap (not on development endpoints). India delivery is unverified. | `PLATFORM LIMITATION` for nudges; `REQUIRES TESTING` |
| Reminders API | Needs the reminders permission and consent per reminder; reminders can be created only inside a session; the minimum recurrence is 1 hour in en-US but **4 hours for other locales**; en-IN support is not explicitly confirmed. | `REQUIRES TESTING` |
| Routines | Triggers: time, voice phrase, smart-home device. Location (arrive/leave) triggers appear only in US how-tos; India unverified. A routine can run a **"Custom" action** (a fixed voice command); whether that can open a skill ("ask <name> …") is not documented. "Custom tasks" need a certified, **published** skill (unusable for private use); "custom triggers" are a US/Canada developer preview. The old Routines Kit was removed on 13 May 2026 ✔. | Mixed; `REQUIRES TESTING` |
| Private use | **Development stage** works on Echo devices and the Alexa app signed in with the developer's Amazon account (locale must match), needs no certification, and has no documented expiry. **Beta test:** up to 500 testers, ends after 90 days (a new test must be created), must pass Certification → Validation and needs a privacy-policy URL. The Private Skill Distribution API is removed ✔. | Fine for you |
| Your friend | Options: Amazon Family/household sharing of a dev-stage skill, a beta test renewed every 90 days, or **your friend creates a free developer account and a dev copy of the skill** while your backend allows both skill IDs (my inference, not documented). | `REQUIRES TESTING` |
| Hosting | **Alexa-hosted skills can no longer be created (from 8 Dec 2026; existing ones must migrate by March 2027)** ✔. Remaining options: your own **AWS Lambda**, or an **HTTPS endpoint** (port 443, trusted-CA certificate; you must verify Alexa's signature, certificate chain, a timestamp within 150 seconds, and the skill ID). | Own backend required |
| Privacy | The skill receives JSON (intent, slots including free text, locale, `userId`, `deviceId`, a short-lived API token) — **no audio**. Amazon keeps voice recordings and transcripts in the user's account until deleted (the India page offers retention choices). Everything Alexa speaks passes through Amazon's text-to-speech. | Inherent |
| Health-data policy | Certification policy rejects skills that "collect information relating to any person's physical or mental health". It applies at certification; enforcement for dev/beta skills is unverified, and the beta route's Validation step may be affected. | Risk |

### 10.2 Your seven use cases

| # | Use case | Feasible? | Mechanism | Key limitation | Data leaving the phone | Effort | Status |
|---|---|---|---|---|---|---|---|
| 1 | Good-morning briefing | Yes | Alarm or time routine → Custom action "ask <skill> …" → skill reads a small pushed snapshot | Action→skill unverified; stale if the phone has not synced | Today's plan lines only (no weight, mood, cycle) | M | `MISSING`; `REQUIRES TESTING` |
| 2 | Today's schedule | Yes | "Alexa, ask <skill> what's today" | Snapshot freshness | Today and tomorrow items | S–M | `MISSING` |
| 3 | Record an activity by voice | Yes | Custom intents with number/duration slots → queued command → phone pulls and applies | Delay until the phone syncs; needs idempotency | Inbound event (type, value, time) | M | `MISSING` |
| 4 | Leaving home / returning | Partly | Voice-phrase routine ("I'm leaving") or sensor → Custom action | Location trigger unverified in India; mic-open after a routine launch unverified | Event and timestamp | M | `MISSING`; `PLATFORM LIMITATION` if location is required |
| 5 | Evening check-in | Yes if you or a routine start it; **no** if the skill must start it | 21:00 routine → Custom action, or an Alexa reminder | A skill cannot self-start; reminder recurrence ≥ 4 h | Done/missed counts and titles | S–M | `MISSING`; `PLATFORM LIMITATION` (self-start) |
| 6 | Daily accountability conversation | Yes, inside session limits | State machine in session attributes: missed item → reason (enumerated) → smaller alternative | Mic open only a few seconds; ends on silence; must be user- or routine-started | Missed titles + 2–3 precomputed alternatives; reason code inbound | M | `MISSING`; `PLATFORM LIMITATION` (length) |
| 7 | Smart-bulb control | Yes via routines; partly if New Me-driven | Routine actions using the bulb vendor's own Alexa skill — no New Me link needed. A custom skill cannot command other vendors' devices (unverified negative). A New Me **event → routine** trigger would need a smart-home add-on with a virtual sensor (Lambda + OAuth account linking; en-IN listed for `Alexa.ContactSensor`; routine acceptance in India unverified) | — | None for routines | S (routine) / L (event trigger) | `PLATFORM LIMITATION` for direct control |

Brands: Amazon India names Wipro, Atomberg, Qubo and Dreame as supported; Hue, Tapo, Tuya/Smart Life and Syska were not individually verified for India.

### 10.3 Reaching data that lives on a phone
1. **Snapshot push.** The phone pushes a small snapshot to a store the skill reads (Lambda + DynamoDB, or a Cloudflare Worker + KV); the skill builds the speech.
2. **Command queue.** The skill appends idempotent commands; the phone pulls them (WorkManager every 15 minutes at the shortest, plus on app open; an optional high-priority push can wake it).
3. **Home hub.** Phone → Pi/PC over LAN or Tailscale; the skill reads through a tunnel. Fewer cloud copies, but availability risk.
4. **Write-only.** No snapshot at all: Alexa only logs events and gives generic confirmations.
5. **Calendar mirror.** Write the schedule to a calendar Alexa can read; Alexa keeps a cloud copy; India provider support unverified.

**End-to-end encryption is not realistic for briefings** — the backend and Amazon's text-to-speech need plaintext. Realistic protections: encryption at rest with a server-held key, short TTLs, minimal fields, nothing about weight, mood, journal or cycle in speech by default, and a command queue sealed to the phone's public key.

### 10.4 Recommended tiers

| Tier | What it does | Cost and effort | What leaves the phone |
|---|---|---|---|
| **0 — recommended now** | Native Alexa Routines: lights on a schedule or a phrase ("I'm leaving"), fixed-text announcements ("Time for your New Me check-in"); phone-side App Shortcuts | No code, about 1–2 days | **Nothing** |
| 1a | Private skill for **voice logging only** ("I finished my workout"); generic confirmations | Own Lambda + DynamoDB; about 13–21 days with 1b (shared plumbing) | Inbound events only |
| 1b | + morning briefing and today's schedule from a small snapshot | as above | Plan lines you mark "share with Alexa" (24–48 h TTL) |
| 2 | + a short accountability dialogue | +2–3 days | Missed titles, alternatives, reason codes |
| Not recommended | Alexa+ builder tools (select partners), calendar mirror, event→routine bulb add-on (effort L, unverified) | — | — |

### 10.5 Security checklist
Verify Alexa's request signature, certificate chain, timestamp (≤ 150 s) and skill ID (a Lambda trigger with a skill-ID restriction does this for you); allow-list your skill IDs and `userId`s; unguessable endpoint path and rate limiting; secrets in environment variables or a parameter store, never in the APK; never log slot values; rotate tokens; TTL on snapshots; AWS budget alarms.

### 10.6 Unverified — settle with a one-day spike before writing any Alexa code (roadmap R6.1)
Whether a routine's Custom action can open a skill, and whether the mic stays open afterwards · location triggers in India · Reminders and Proactive-event delivery in en-IN · dev-stage expiry · whether your amazon.in login signs in to the developer console · whether your Echo is on Alexa+ (Alexa+ reached India in Early Access on 16 Sep 2026; behaviour of existing skills there is untested) · the friend's access path · health-data policy treatment of a dev or beta skill.

**Sources (Amazon documentation, accessed 13 Dec 2026):** Deprecated features (updated 7 Dec 2026 ✔) · Host a custom skill as an AWS Lambda function (en-IN, 7 Nov 2025) · Host a custom skill as a web service · Manage skill session and session attributes · Request and response JSON reference · Proactive Events API and schemas · Alexa Reminders API · Custom tasks and custom triggers for Routines · Skills beta testing · Test your skill · Account linking for custom skills · Alexa+ for builders and MCP add-ons · Smart-home add-ons (steps to build) · Alexa privacy and voice-recording help pages (amazon.com and amazon.in) · AWS free-tier plan and Lambda/DynamoDB pricing · Cloudflare Workers, Tunnel and KV docs · Tailscale Funnel and ngrok free-plan limits · Android WorkManager and FCM message-priority docs.

---

## 11. Local hosting feasibility and architecture options

**Verdict.** The phone is already the "local host": it holds the database and all business logic. That fully satisfies "locally hosted" and is **all the coach needs** (conversation, memory, accountability, scheduling). A second host is needed only for Alexa — and optionally for a home-PC model — and it should hold as little as possible.

### 11.1 Options

| Option | What lives where | Privacy | Cost | Effort | Fit |
|---|---|---|---|---|---|
| **A. Phone only** (today) | Everything on each phone | Best | ₹0 | — | **Core of the plan** |
| **B. Phone + mailbox gateway** (your own Lambda + DynamoDB) | Source of truth on the phone; gateway holds a small snapshot (TTL) and a command queue | Small, transient cloud copy | ≈ ₹0 inside the free tier (needs an AWS account with a payment method) | L | **Only for Alexa Tier 1+** |
| C. Phone + home PC or Pi behind a tunnel | Snapshot and Alexa endpoint on the PC | Data stays at home | Domain name for a named Cloudflare tunnel + electricity | L | Optional; PC uptime; you write the verification |
| D. Home-PC model server (Ollama or LM Studio over Tailscale) | Model on the PC; phone sends minimal facts | Stays on your hardware | ≈ electricity | M–L | Optional (decision D2) |
| E. Move business logic to a server | Duplicate repositories server-side | Worse | Higher | XL | **Rejected** — violates reuse-first |

### 11.2 Free-tier facts (13 Dec 2026)
- **AWS Lambda:** 1 million requests and 400,000 GB-seconds per month, indefinitely. **DynamoDB:** 25 GB with 25 write and 25 read capacity units, always free. Expected use at this scale: under about 10,000 requests per month **[E]**.
- **Catch:** AWS accounts created after 15 Jul 2025 choose a Free plan (closes after six months or when credits run out) or a Paid plan (pay-as-you-go, does not auto-close; always-free offers apply to both). Practically you need a Paid-plan account with a payment method, $0 expected usage, and budget alarms.
- **Cloudflare:** Workers free tier allows 100,000 requests per day; a *named* tunnel is free but needs a domain; Quick Tunnels are unsuitable (random hostname, no uptime guarantee). **Tailscale Funnel** is beta, limited to ports 443/8443/10000, and the Personal plan is non-commercial. **ngrok free:** one static dev domain, 1 GB and 20,000 requests per month.
- **Tailscale Personal** (free, up to 6 users) suits option D, but the phone must run the Tailscale VPN and only one VPN can be active.

### 11.3 Phone-side transport (research summary)
- **WorkManager** periodic work: minimum 15 minutes, subject to Doze; after about 8 days without use an app enters the "Restricted" standby bucket (one job window per day).
- **FCM** is free but needs a Firebase project and Google Play services; normal-priority messages are delayed in Doze; high priority should show a visible notification; force-stopped apps get nothing.
- **OEM battery managers** (Xiaomi, OnePlus, Samsung, Oppo, vivo, realme) often kill background work; users need battery "No restrictions" and auto-start on.
- **Least fragile for two users:** treat the cloud as a **mailbox** — pull on app open and every 30–60 minutes; skip FCM at first; never design a flow that needs a seconds-level round trip to the phone. Answer Alexa from the pushed snapshot, or queue writes.

### 11.4 Keeping the default app provably offline
Use two build variants with the **same application ID and signing key** (so a phone can upgrade in place and keep its data): `default` (no `INTERNET`, today's behaviour) and `connected` (adds `INTERNET` and the sync client). The operating system then enforces the offline promise on `default`, and an automated test on the merged manifest guards it (roadmap R6.3, R7.1). Each phone installs one variant; your friend can stay on `default`.

---

## 12. Risks found in the audit

| # | Risk | Evidence | Mitigation (roadmap) |
|---|---|---|---|
| K1 | Final source unverified: the last recorded run (2 Nov 00:49) predates edits made at 09:36, including `JourneyRobolectricTest.kt`, `RoutinesRepository.kt` and `RoutinesViewModel.kt` | §3.6 | R0.1 clean full run |
| K2 | History can be rewritten (routine delete/edit), corrupting missed-analytics | `RoutinesRepository.kt:99-102` | R0.4 archive, not delete |
| K3 | Privacy contract conflict if Alexa or a cloud LLM is added | README:3-4 | Decisions D1–D3; opt-in build variant |
| K4 | API-key leakage via template leftovers | `.env.example`, `metadata.json` | R0.5 remove, document rule |
| K5 | Live DB is unencrypted; journals and chat logs are more sensitive | README:55-56 | R3.5 minimise and let the user clear; R7.6 decide on encrypting the database |
| K6 | Health and diet advice generated by an LLM could be unsafe or invented | n/a (future) | Grounded tool results, safety rules, golden tests (R2.7, R5.3, R5.6) |
| K7 | Cycle data leaking into coach context or the cloud | `cycle_entries` | Excluded by default (I6) |
| K8 | `NewMeViewModel` (940 lines, 89 functions) becomes the dumping ground | §3.1 | New `CoachViewModel`, `data/coach/` package |
| K9 | Released Room schemas are immutable; mistakes in new migrations are costly | `app/schemas/` | Additive-only migrations, migration tests per version |
| K10 | Background sync and nudges are fragile on India-market phones (OEM battery managers) | ✖ | Device matrix tests (R7.2); keep sync optional |
| K11 | Scope and credit burn: 31 of 41 blocks are not complete (18 partial, 13 missing) | §4 | MVP cut in the roadmap; one focused prompt per task |
| K12 | Alexa platform churn: Alexa-hosted creation closed (8 Dec 2026), Routines Kit removed (13 May 2026), Alexa+ changes; undocumented behaviours (routine → skill, location triggers in India) | §10.1, §10.6 | One-day spike first (R6.1); Tier 0 needs no code |
| K13 | Alexa needs a backend you own: AWS account with a payment method, or a home PC and domain | §10.1, §11.2 | Decision D4; budget alarms; minimal data and TTLs |
| K14 | Health-data policy: certification rejects skills collecting physical or mental-health information; beta Validation may apply | §10.1 | Stay in development stage; friend uses household sharing or their own dev copy |
| K15 | Voice input could stream audio to a remote service if the default recogniser is used | §9.3 | On-device recogniser only, otherwise hide the microphone (R2.6) |

## 13. What I did not verify, and assumptions

- **Not run:** builds, tests, lint, the app. All behavioural statements come from reading code; runtime behaviour is ✖.
- **Not read in full:** `CompanionContentRepository.kt` and `ReflectionLibrary.kt` beyond structure and samples; `OnboardingScreen.kt` (legacy); UI composables beyond the call sites cited.
- **Assumption:** the repository at `836b6bb` is the build the owner is running (clean tree, equal to `origin/main`).
- **Open facts I need from you** (they change the plan, see roadmap §2): phone make/model/Android version for you and your friend; Echo model(s) and Amazon account/region; whether an always-on PC or Raspberry Pi is available; whether you accept any opt-in network feature.
