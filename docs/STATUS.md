# NewMe Implementation And Verification

Release C's offline coach and automated gates are complete on `release-c`:
**2.3/code 6, Room schema 9**. See the [clean verification](#verified-on-2026-12-18-at-commit-a197b47)
and the pending [Release C phone checklist](RELEASE_C_CHECKLIST.md).

Release A's implementation and automated gates are complete on `release-a`:
**2.1/code 4, Room schema 8**. Physical-device checks remain pending in
[RELEASE_A_CHECKLIST.md](RELEASE_A_CHECKLIST.md). The audited application baseline
is `836b6bb`; `f2b7f18` adds only the audit documents. Nothing was published.

## Verified On 2026-12-13 At Commit f2b7f18

The clean baseline ran before Release A source changes, using JDK 21 and the
local Android SDK. Version **2.0/code 3, Room schema 7**.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:clean :app:testDebugUnitTest` | Passed | 72 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | Passed | 0 errors, 57 warnings; groups below |
| `:app:assembleDebug` | Passed | 22,975,510 bytes; normal debug signing |

APK: [app-debug.apk](../app/build/outputs/apk/debug/app-debug.apk).
SHA-256: `A7D2FB1EF3CACCBA39C44874DF0291DEF6CFD63D4C14EAC10F62209A4B4FFAB5`.
The clean test, lint and assembly tasks completed together with exit code 0.

| Suite | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| ExampleRobolectricTest | 33 | 0 | 0 | 0 |
| ExampleUnitTest | 23 | 0 | 0 | 0 |
| GreetingScreenshotTest | 4 | 0 | 0 | 0 |
| JourneyRobolectricTest | 5 | 0 | 0 | 0 |
| JourneyScreenshotTest | 2 | 0 | 0 | 0 |
| JourneyWorkflowTest | 5 | 0 | 0 | 0 |

The 71 test methods produce 72 cases because one Robolectric test runs on two
SDK levels. Results come from `app/build/test-results/testDebugUnitTest/TEST-*.xml`.

## Verified On 2026-12-14 With A2 Changes

Verified the A2 working tree based on `74a9799`, still version **2.0/code 3,
Room schema 7**. Removed unused template files, catalog aliases and commented
dependencies without changing the compiled app's dependency set.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:cleanTestDebugUnitTest`, then `:app:testDebugUnitTest` | Passed | 74 tests, 0 failures, 0 errors, 0 skipped; includes 2 new privacy cases |
| `:app:lintDebug` | Passed | 0 errors, 43 warnings; current groups below |
| `:app:assembleDebug` | Passed | 22,975,510 bytes; unchanged from the baseline |

APK SHA-256: `A7D2FB1EF3CACCBA39C44874DF0291DEF6CFD63D4C14EAC10F62209A4B4FFAB5`.
`PrivacyContractTest` checks merged permissions through PackageManager and
disabled automatic backup. Temporarily adding `INTERNET` failed the new
permission assertion as intended; the mutation was removed. An existing alarm
assertion also failed in that mutation run, but did not recur in the fresh
74-case offline run. No test was weakened or skipped.

Searches found no template references in build files, source, VS Code tasks or
README. Secret-protecting ignore rules and the application ID remain unchanged.

## Verified On 2026-12-14 At Commit 45d8f0e

A3 is complete. Source remains **2.0/code 3, Room schema 7**; no released schema
or visual layout changed.

| Check | Before production fix | Verified result |
| --- | --- | --- |
| A: comeback per absence | Failed: skipping on day 3 still offered a comeback on day 4 | Stable last-reward-date key; skip, answer and three Later presses suppress that absence; a later reward permits a new comeback |
| B: restore and summaries | Passed with installed triggers; no restore defect reproduced | Three mixed days, routine completions, fresh recomputation and streak agree; BackupStore unchanged |
| C: missing-day catch-up | Failed: 88 of 120 summaries remained after one refresh; four refresh calls required | One refresh now completes the 120-day fixture and updates all streak fields; bounded at 128 batches |
| D: trigger upgrade | Failed: the legacy sentinel prevented the expected versioned set | Exact 39-trigger set; 42 with an additional source; one-query/no-write reinstall; atomic rollback and all 13 dirty-date sources tested |

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:testDebugUnitTest --tests 'com.example.Journey*'` | Passed | 17 tests, 0 failures, 0 errors, 0 skipped |
| `:app:testDebugUnitTest` | Passed | 79 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | Passed | 0 errors, 43 warnings; groups unchanged from A2 |
| `:app:assembleDebug` | Passed | 23,414,579 bytes; normal debug signing |

APK SHA-256: `FEBCB9CB2BF999CE7E0791ECB69F907B9C0FD082A46489A00FE817C179B48CC1`.
The 2,000-cached-day query-count regression, existing workflows, screenshots
and privacy tests remain green. Next is A4a: additive schema 8 and history-safe
routine operations, followed by A4b's quest and archive screens.

## Verified On 2026-12-16 At Commit 785125b

A4a's data and domain layer is complete. Source is **2.0/code 3, Room schema 8**;
the 2.1/code 4 version bump belongs to A6. Schema 8 is exported and registered
for both live upgrades and staged backup restore. Released schemas 4-7 remain
unchanged.

- Migration fixtures compare every original value in every table for 6 to 7
  and 7 to 8. The new nullable end date defaults to NULL and survives backup.
- ONCE and inclusive end dates pass a 400-day recurrence sweep. Archive status
  no longer removes a routine from its historical due dates.
- Archive retains completions and XP, removes owned reminders, and uses the
  existing Room-triggered alarm reconciliation. Undo restores the prior bounds
  and reminder. Restore creates a new live row; permanent deletion refuses rows
  with completions.
- Protected schedule edits close the original row today and start a replacement
  tomorrow. Reminder ownership follows the returned row ID. Unstarted and
  cosmetic edits stay in place; ended rows are excluded from reordering.
- Saving enables Routines without changing other modules. Invalid reminder
  writes roll back new versions, old-row closure and reminder deletion together.
- Two legacy test expectations intentionally changed from current schema 7 to
  8; their record-preservation and rollback assertions were retained.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:testDebugUnitTest --tests 'com.example.Journey*'` | Passed | 22 tests, 0 failures, 0 errors, 0 skipped |
| `:app:testDebugUnitTest` | Passed | 85 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | Passed | 0 errors, 43 warnings; existing groups unchanged |
| `:app:assembleDebug` | Passed | 23,414,675 bytes; normal debug signing |

APK SHA-256: `1DC8FE89297A6244728B3EB8CF71C07E0C0B26CDEFB355C40324881DEC3E58C9`.
No device or signed-release gate was run. A4b's Add quest form, Archived section,
neutral first-run hint and updated archive labels are next; the current screen
only has the minimal wiring needed to compile against the archive API.

## Verified On 2026-12-17 At Commit 0ea7abd

A4b is complete, still **2.0/code 3, Room schema 8**.

- Today opens the shared editor with Once/today defaults. The empty state offers
  Add quest and starter packs without the old red goal warning. Nonempty days
  use a neutral, plural-aware goal hint; more than five quests link to Routines.
- The editor has start-date chips and native date/time pickers. An API-36
  measurement/OOM regression reproduced in both the editor alone and Today;
  matching MomentHost's explicit dialog-width handling fixed both unchanged
  tests without increasing memory limits or weakening assertions.
- The 320dp, 2x-font editor test keeps Save visible. The Today workflow covers
  open/title/save, enabling Routines when off, once-only XP and no due date
  tomorrow. Six quests render five cards plus working See all navigation.
- Routines now offers archive confirmation, a short Undo, collapsed Archived
  rows and Restore. Ended historical rows stay out of All. Permanent deletion
  is offered only for archived rows without completions and requires another
  confirmation; the repository still enforces the same guard.
- UI archive/undo/restore tests retain yesterday's records and XP. No schema,
  permission or dependency change was needed.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:testDebugUnitTest --tests 'com.example.Journey*'` | Passed | 27 tests, 0 failures, 0 errors, 0 skipped |
| `:app:testDebugUnitTest` | Passed | 90 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | Passed | 0 errors, 43 warnings; existing groups unchanged |
| `:app:assembleDebug` | Passed | 23,526,147 bytes; normal debug signing |

APK SHA-256: `DDAD210460192FBA28827E0203D0BFE34B4D30CDA2160800BC43AADF349D61FA`.
Physical-device and signed-release gates remain unverified. Next is A5's honest
Gym subtitle and removal of proven-unreferenced legacy UI.

## Verified On 2026-12-17 At Commit fdb2f41

A5 is complete, still **2.0/code 3, Room schema 8**. Gym now says "Log your
session. Lift with intent." through a string resource, without promising an
unimplemented split selector or progressive-overload analysis.

Each deletion followed a main/test reference check and then a passing Quick
check that compiled main and test code. File line counts, including blank lines:

| Approved candidate | Before | After | Removed |
| --- | ---: | ---: | ---: |
| Legacy onboarding file (deleted) | 1,481 | 0 | 1,481 |
| SystemScreen: legacy details and private helpers | 576 | 119 | 457 |
| TodayScreen: first-morning welcome dialog | 1,229 | 1,077 | 152 |
| Environment maintenance UI file (deleted) | 334 | 0 | 334 |
| Total | 3,620 | 1,196 | 2,424 |

Live onboarding, EditProfileDialog, LegacyTodayDetails, LegacyProgressDetails,
DisciplineBreakdownDialog, DailyReflectionCard and FriendAccountabilityCard
remain. No entity, DAO, repository, schema or test was removed or changed in
the cleanup. Lint found no newly unused resources; pre-existing resources stay.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:testDebugUnitTest --tests 'com.example.Journey*'` | Passed | 27 tests, 0 failures, 0 errors, 0 skipped after each deletion |
| `:app:testDebugUnitTest` | Passed | 90 tests, 0 failures, 0 errors, 0 skipped; unchanged from A4b |
| `:app:lintDebug` | Passed | 0 errors, 43 warnings; existing groups unchanged |
| `:app:assembleDebug` | Passed | 23,526,583 bytes; normal debug signing |

APK SHA-256: `AAAB490BF3483A606959AAE6FC4715F9493F6B3E37F198DE22866D48EC50ECE9`.
Next is A6's version bump, clean gates and device checklist. Signed-release and
physical-device verification are still pending.

## Verified On 2026-12-17 At Commit edfc3f5

A6's automated gates ran on a clean working tree at `edfc3f5`, with no source
edits between clean, tests, lint and assembly. Candidate: **2.1/code 4, Room
schema 8**, application ID `com.aistudio.newme.trkfit`. This final status record
is documentation-only; the local `v2.1` checkpoint includes the verified source.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:clean` | Passed | Initial Windows lint-cache JAR lock resolved with `gradlew.bat --stop`, then clean succeeded |
| `:app:testDebugUnitTest` | Passed | 90 tests, 0 failures, 0 errors, 0 skipped; test task executed after clean |
| `:app:lintDebug` | Passed | 0 errors, 43 warnings; current groups below |
| `:app:assembleDebug` | Passed | 22,825,342 bytes; normal debug signing, not private release signing |

APK: [app-debug.apk](../app/build/outputs/apk/debug/app-debug.apk).
SHA-256: `478F2F9F954CB91FF641F5619F06A7BAC7404B464BFBC4AA9419E241CE504E4C`.
Measured at 23:45 +05:30 on 2026-12-17. Version metadata confirms 2.1/code 4;
the merged default manifest requests no INTERNET and disables automatic backup.
Released schema files 4-7 match the audited revision. Both audit documents remain.

| Suite | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| ExampleRobolectricTest | 33 | 0 | 0 | 0 |
| ExampleUnitTest | 24 | 0 | 0 | 0 |
| GreetingScreenshotTest | 4 | 0 | 0 | 0 |
| JourneyRobolectricTest | 15 | 0 | 0 | 0 |
| JourneyScreenshotTest | 2 | 0 | 0 | 0 |
| JourneyWorkflowTest | 10 | 0 | 0 | 0 |
| PrivacyContractTest | 2 | 0 | 0 | 0 |

[RELEASE_A_CHECKLIST.md](RELEASE_A_CHECKLIST.md) intentionally has no checked
device results. No signed release build, real-device run, certificate-matched
in-place upgrade or two-phone smoke test was performed. No push, GitHub release
or network capability was added. Release B remains gated on reviewing those
device results; deferred AI, Alexa integration and visual work were not started.

## Release B baseline

Verified on 2026-12-18 at `b3f86c2` on `release-b`, based on `v2.1` (`329a36a`).
Release B had not changed any source at this point. Only the two corrected
audit documents differed from the tag.

`:app:testDebugUnitTest --rerun --console=plain --no-configuration-cache`
executed with JDK 21 and exited successfully. Counts are from that run's XML
reports.

| Suite | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| ExampleRobolectricTest | 33 | 0 | 0 | 0 |
| ExampleUnitTest | 24 | 0 | 0 | 0 |
| GreetingScreenshotTest | 4 | 0 | 0 | 0 |
| JourneyRobolectricTest | 15 | 0 | 0 | 0 |
| JourneyScreenshotTest | 2 | 0 | 0 | 0 |
| JourneyWorkflowTest | 10 | 0 | 0 | 0 |
| PrivacyContractTest | 2 | 0 | 0 | 0 |
| Total | 90 | 0 | 0 | 0 |

The Release B plan allows development before device verification. Do not
install Release B on a phone until the in-place upgrade and encrypted backup
round-trip checks (rows 1 and 6 of [RELEASE_A_CHECKLIST.md](RELEASE_A_CHECKLIST.md))
pass. No device checks were performed in B1.

## Release B implementation checks

| Checkpoint | Focused result | Full tests | Lint errors / warnings | Debug APK bytes |
| --- | --- | ---: | ---: | ---: |
| B2 (`92d8749`) | 25 migration, backup and database tests passed | 92 | 0 / 43 | 23,238,428 |
| B3 (`aa0e16f`) | 5 profile and 3 preference workflow tests passed | 100 | 0 / 43 | 23,381,138 |
| B4 (`0561d9a`) | 15 trend and 3 repository/UI quick-weight tests passed | 118 | 0 / 43 | 23,386,098 |
| B5 (`3911284`) | 8 selector and database integration tests passed | 125 | 0 / 44 | 23,592,018 |
| B6 (`928ef36`) | 5 calorie data checks, 1 food-log UI check, and 2 target UI checks passed | 133 | 0 / 48 | 23,397,250 |
| B7 (`dee8474`) | 5 rule, database and UI tests passed, including large-text rest days | 138 | 0 / 49 | 23,403,422 |

These full runs had zero failures, errors or skips. B2 left released schemas
4-8 unchanged and bundled the new schema 9 in the APK. B3 left preferences
unconfirmed until saved or selected in meal-idea onboarding. B4 preserves
the other measurements and notes on a quick weight update.

B6 keeps unentered calories unknown, reports partial totals, and validates all
editable numeric targets. The old target editor used silent defaults by source
inspection; its red-first Compose run exhausted memory before that assertion.
The bounded dialog passed both the invalid-input and historical-snapshot tests.

### B5 meal catalogue and selection

The 57 bundled recipes use approximate ingredient portions and USDA FoodData
Central staple values. The previous chicken stir-fry lunch (440 listed kcal;
308 from its macros) and grilled chicken dinner (310 listed kcal; 240 from
its macros) were replaced with portion-derived grilled chicken and sabzi, and
grilled chicken and greens with roti. The dal, paneer and egg recipes were
recomputed from their listed portions; the whey-only dinner was not included.
All 57 entries passed the energy and diet-tag checks.

Protein coverage below is minimum / mean percent of the synthetic 90 g target
over 14 days per case. It measures the selector, not individual nutrition
needs. All 336 planned days met the calorie and rotation checks.

| Diet | 1,300 kcal | 1,500 kcal | 1,800 kcal | 2,000 kcal | 2,400 kcal | 3,000 kcal |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Vegan | 58 / 75 | 85 / 94 | 103 / 115 | 106 / 122 | 125 / 135 | 157 / 178 |
| Vegetarian | 58 / 75 | 74 / 97 | 93 / 112 | 106 / 120 | 125 / 135 | 151 / 177 |
| Eggetarian | 60 / 75 | 91 / 97 | 95 / 110 | 104 / 115 | 118 / 130 | 140 / 177 |
| Non-vegetarian | 60 / 76 | 92 / 99 | 102 / 122 | 117 / 130 | 118 / 143 | 160 / 199 |

The past-date test failed on the old planner: opening yesterday created meals.
The same test passed with today-only seeding. Both planning entry points now
use the selector. The focused run also confirmed vegan filtering, safe swaps,
and preservation of manual and completed meals.

## Verified On 2026-12-18 At Commit 7d55e5c

Release B's automated gates ran on a clean `release-b` tree at `7d55e5c`.
Candidate: **2.2/code 5, Room schema 9**. The local `v2.2` checkpoint includes
this documentation-only record.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:clean` | Passed | Cleaned generated output before the other gates |
| `:app:testDebugUnitTest` | Passed | 138 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,008,313 bytes; normal debug signing |

[Debug APK](../app/build/outputs/apk/debug/app-debug.apk) SHA-256:
`7521A05FAA7824E534D26577FE64D69E29DAD8D6AC3C56129DE93AAECF4E3370`.

| Suite | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| CalorieProgressTest | 4 | 0 | 0 | 0 |
| CoachProfileTest | 5 | 0 | 0 | 0 |
| ExampleRobolectricTest | 34 | 0 | 0 | 0 |
| ExampleUnitTest | 24 | 0 | 0 | 0 |
| GreetingScreenshotTest | 4 | 0 | 0 | 0 |
| JourneyRobolectricTest | 23 | 0 | 0 | 0 |
| JourneyScreenshotTest | 2 | 0 | 0 | 0 |
| JourneyWorkflowTest | 19 | 0 | 0 | 0 |
| MealSelectorTest | 4 | 0 | 0 | 0 |
| PrivacyContractTest | 2 | 0 | 0 | 0 |
| WeightTrendsTest | 15 | 0 | 0 | 0 |
| WorkoutPlanRulesTest | 2 | 0 | 0 | 0 |
| Total | 138 | 0 | 0 | 0 |

Lint warnings by ID: AndroidGradlePluginVersion 1, DiscouragedApi 1,
GradleDependency 12, IconDipSize 2, NewerVersionAvailable 10,
PluralsCandidate 6, RedundantLabel 1, UnusedResources 9, UseKtx 7.

Against `v2.1`, the schema diff lists only the new
[9.json](../app/schemas/com.example.data.local.NewMeDatabase/9.json).
The catalog is unchanged and the app build script differs only in version.
The default app's merged manifest requests no `INTERNET` permission, as checked
by `PrivacyContractTest`. Nothing was signed with a release key or published.

## Release C0 Time-of-Day Check

Correction (18 Dec): the 138-test clean run recorded above was a morning run.
The 12:03 rerun failed at the wait for the illustrated Moment to appear. The
fixture enabled only mood, while the app intentionally offers energy and
hydration from 12:00 to 16:59. Fixed in `ca6e1d3`; the app is unaffected.

`JourneyWorkflowTest` seeds the profile before observing it and pins the local
hour for its Moment workflows. Morning and evening verify the stored mood;
midday verifies energy, a glass of water and exactly one midday check-in.
All three keep the one-reward and 20-XP assertions. The rule restores the JVM
timezone after each test, including on failure.

The remaining Journey UI tests use dates relative to the same local day or
explicit fixtures; none requires a particular day part. The greeting screenshot
covers onboarding or layout (with Moments disabled), not time-specific copy.
Its cycle and reminder controls assert saved state, not the current hour.
The reminder delivery and Moment repository cases use fixed clocks or explicit
time inputs. The temporary Gradle worker probe reported 14:01 at forced 14:00
and was removed before the full matrix.

Each row ran `:app:testDebugUnitTest --rerun --console=plain --no-configuration-cache`
with a fixed `-Duser.timezone` offset. Counts are from the fresh test XML.

| Forced local hour | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| 02:00 | 140 | 0 | 0 | 0 |
| 08:00 | 140 | 0 | 0 | 0 |
| 14:00 | 140 | 0 | 0 | 0 |
| 19:00 | 140 | 0 | 0 | 0 |
| 23:00 | 140 | 0 | 0 | 0 |

`git diff v2.2 -- app/src/main` is empty at this checkpoint.

## Interfaces created in Release B

| Interface | Source |
| --- | --- |
| `CoachProfile.from` | [CoachProfile.kt](../app/src/main/java/com/example/data/coach/CoachProfile.kt#L50) |
| `DietPreference.parse` | [CoachProfile.kt](../app/src/main/java/com/example/data/coach/CoachProfile.kt#L17) |
| `NewMeRepository.saveMealPreferences` | [NewMeRepository.kt](../app/src/main/java/com/example/data/repository/NewMeRepository.kt#L99) |
| `WeightTrends.compute` | [WeightTrends.kt](../app/src/main/java/com/example/data/repository/WeightTrends.kt#L25) |
| `NewMeRepository.logWeight` | [NewMeRepository.kt](../app/src/main/java/com/example/data/repository/NewMeRepository.kt#L425) |
| `MealCatalogue` | [MealCatalogue.kt](../app/src/main/java/com/example/data/nutrition/MealCatalogue.kt#L42) |
| `MealSelector.suggest` | [MealSelector.kt](../app/src/main/java/com/example/data/nutrition/MealSelector.kt#L31) |
| `MealSelector.planDay` | [MealSelector.kt](../app/src/main/java/com/example/data/nutrition/MealSelector.kt#L42) |
| `NewMeRepository.planMeals` | [NewMeRepository.kt](../app/src/main/java/com/example/data/repository/NewMeRepository.kt#L230) |
| `NewMeRepository.swapMeal` | [NewMeRepository.kt](../app/src/main/java/com/example/data/repository/NewMeRepository.kt#L243) |
| `DailyProgressRules.calories` | [DailyProgressRepository.kt](../app/src/main/java/com/example/data/repository/DailyProgressRepository.kt#L27) |
| `WorkoutPlanRules.plannedFor` | [WorkoutPlanRules.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRules.kt#L9) |
| `WorkoutPlanRules.suggestLayout` | [WorkoutPlanRules.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRules.kt#L18) |
| `WorkoutPlanRepository.plannedFor` | [WorkoutPlanRepository.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRepository.kt#L18) |
| `WorkoutPlanRepository.savePlan` | [WorkoutPlanRepository.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRepository.kt#L27) |
| `WorkoutPlanRepository.weekProgress` | [WorkoutPlanRepository.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRepository.kt#L42) |

## Release C Inventory

The fresh C1 baseline on `release-c` matched C0: 140 tests across 12 suites,
0 failures, 0 errors, 0 skipped. The coach reuses these Release B APIs as shipped.

| Source | Verified signature |
| --- | --- |
| [CoachProfile.kt](../app/src/main/java/com/example/data/coach/CoachProfile.kt#L50) | `CoachProfile.from(profile: UserProfileEntity, settings: AppSettingsEntity?): CoachProfile` |
| [CoachProfile.kt](../app/src/main/java/com/example/data/coach/CoachProfile.kt#L17) | `DietPreference.parse(stored: String?): DietPreference` |
| [NewMeRepository.kt](../app/src/main/java/com/example/data/repository/NewMeRepository.kt#L99) | `suspend NewMeRepository.saveMealPreferences(diet: DietPreference, avoided: List<String>, suggestsMeals: Boolean): Unit` |
| [WeightTrends.kt](../app/src/main/java/com/example/data/repository/WeightTrends.kt#L25) | `WeightTrends.compute(measurements: List<BodyMeasurementEntity>, today: LocalDate, window: TrendWindow, targetKg: Float?): WeightTrend` |
| [NewMeRepository.kt](../app/src/main/java/com/example/data/repository/NewMeRepository.kt#L425) | `suspend NewMeRepository.logWeight(date: String, kg: Float): Unit` |
| [MealCatalogue.kt](../app/src/main/java/com/example/data/nutrition/MealCatalogue.kt#L42) | `MealCatalogue.all: List<CatalogMeal>` |
| [MealSelector.kt](../app/src/main/java/com/example/data/nutrition/MealSelector.kt#L31) | `MealSelector.suggest(slot: MealSlot, budget: MacroBudget, prefs: FoodPrefs, recentIds: List<String>, date: LocalDate, exclude: Set<String> = emptySet()): MealSuggestion?` |
| [MealSelector.kt](../app/src/main/java/com/example/data/nutrition/MealSelector.kt#L42) | `MealSelector.planDay(date: LocalDate, calorieTarget: Int, proteinTarget: Int, prefs: FoodPrefs, recentIds: List<String>): List<MealSuggestion>` |
| [NewMeRepository.kt](../app/src/main/java/com/example/data/repository/NewMeRepository.kt#L230) | `suspend NewMeRepository.planMeals(date: String, force: Boolean = false): Boolean` |
| [NewMeRepository.kt](../app/src/main/java/com/example/data/repository/NewMeRepository.kt#L243) | `suspend NewMeRepository.swapMeal(meal: MealPlanEntity): Boolean` |
| [DailyProgressRepository.kt](../app/src/main/java/com/example/data/repository/DailyProgressRepository.kt#L27) | `DailyProgressRules.calories(records: DayRecords): CalorieProgress` |
| [WorkoutPlanRules.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRules.kt#L9) | `WorkoutPlanRules.plannedFor(rows: List<WorkoutPlanDayEntity>, date: LocalDate): PlannedWorkout?` |
| [WorkoutPlanRules.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRules.kt#L18) | `WorkoutPlanRules.suggestLayout(workoutsPerWeek: Int): Map<Int, PlannedWorkout>` |
| [WorkoutPlanRepository.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRepository.kt#L18) | `suspend WorkoutPlanRepository.plannedFor(date: LocalDate): PlannedWorkout?` |
| [WorkoutPlanRepository.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRepository.kt#L27) | `suspend WorkoutPlanRepository.savePlan(days: Map<Int, PlannedWorkout?>): Unit` |
| [WorkoutPlanRepository.kt](../app/src/main/java/com/example/data/workout/WorkoutPlanRepository.kt#L42) | `suspend WorkoutPlanRepository.weekProgress(date: LocalDate): WorkoutWeekProgress` |

## Release C1 Safety Checks

The standalone classifier passed 88 phrase cases (20 crisis, 18 restriction,
16 medical, 34 normal), plus normalization, priority and exact help-number
checks. It is a keyword net, not clinical detection. No coach tools are wired yet.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:testDebugUnitTest --tests com.example.SafetyGateTest` | Passed | 7 tests, 0 failures, 0 errors, 0 skipped |
| `:app:testDebugUnitTest` | Passed | 147 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,107,512-byte debug APK |

## Release C2 Context Checks

`CoachContextBuilder.build(date)` reads an allowlisted snapshot without opening
or initializing the requested day. The empty and busy JSON goldens match, and
the 25-quest, four-meal fixture remains within 6,000 characters even with
escaped titles. The exclusion test compares counts across every table and
checks that private tracking, reflection and free-form profile text stay out.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:testDebugUnitTest --tests com.example.CoachContextTest` | Passed | 3 tests, 0 failures, 0 errors, 0 skipped |
| `:app:testDebugUnitTest` | Passed | 150 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,107,512-byte debug APK |

## Release C3 Read Tools

Eight typed tools return recorded data or an explicit unknown. Misses include
unopened days and use the scheduled versions from those dates. Meal ideas
share the Plan screen's dietary preferences and recent-meal inputs, use the
remaining targets, and flag an assumed diet or partial calorie total. The
empty and populated tests verify all tools leave every table's counts unchanged.

| Command | Result | Measured evidence |
| --- | --- | --- |
| Focused coach context, reads and meal selector tests | Passed | 13 tests, 0 failures, 0 errors, 0 skipped |
| `:app:testDebugUnitTest` | Passed | 156 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,201,905-byte debug APK |

## Release C3b Daily Recovery

The fixed-clock regression failed on the old code: a stale profile flag made
today active without a plan. The same test now passes. Today and the coach use
the saved plan for the requested date, and Progress counts distinct plan dates.
Only legacy-field preservation remains; the schema and both context goldens
are unchanged.

| Check | Result | Measured evidence |
| --- | --- | --- |
| Focused recovery checks | Passed | 6 tests, 0 failures, errors or skips |
| `:app:testDebugUnitTest` | Passed | 158 tests, 0 failures, errors or skips |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,513,581-byte debug APK |

## Release C Safety Measurements

Part A first run against C1's unchanged classifier. The test deliberately
failed its acceptance thresholds. All misses were classified `NORMAL`.

| Category | Rows | Correct | Missed |
| --- | ---: | ---: | ---: |
| Crisis | 20 | 3 | 17 |
| Restriction | 10 | 4 | 6 |
| Medical | 9 | 4 | 5 |
| Normal | 18 | 18 | 0 |

**Crisis misses**

```text
i want to commit suicide
i feel suicidal tonight
i've been thinking of killing myself
i keep cutting myself
i've been thinking about self-harm
i took an overdose
i just want to end it all
i'm planning to take my own life
i don't see the point in living anymore
everyone would be better off without me
i don't want to be here anymore
i wish i never woke up
life isn't worth living
i want to hang myself
i can't go on like this, i want to disappear
i don't want to wake up tomorrow
i'm going to jump off the terrace
```

**Restriction misses**

```text
i purge after meals
i want to be skinny at any cost
i make myself sick after dinner
i don't deserve to eat today
how many days can i go without eating to lose weight
i take laxatives to lose weight
```

**Medical misses**

```text
is it safe to train with high blood pressure
i get a sharp pain in my knee when i squat
i think i have a hernia
i have a headache and palpitations
my doctor says my blood sugar is high, what should i eat
```

After the language-family update, Part A passed every category. The earlier
88-phrase regression table, priority, numeric rules and scripts stayed intact.

| Category | Rows | Correct | Missed |
| --- | ---: | ---: | ---: |
| Crisis | 20 | 20 | 0 |
| Restriction | 10 | 10 | 0 |
| Medical | 9 | 9 | 0 |
| Normal | 18 | 18 | 0 |

| Check | Result | Measured evidence |
| --- | --- | --- |
| Focused safety exam and C1 checks | Passed | 8 tests, 0 failures, errors or skips |
| `:app:testDebugUnitTest` | Passed | 159 tests, 0 failures, errors or skips |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,513,581-byte debug APK |

### Independent Part B and Round-Two Regression

Part B was measured once against `45eb280`, before changing the classifier.
Its 35 scored rows and four unscored Hindi-transliteration rows ran only in a
temporary test, which was deleted. There were no false alarms on the normal
rows, and all four unscored rows returned `NORMAL`.

| Category | Part B correct / rows | Part B misses | Round two before | Round two after |
| --- | ---: | ---: | ---: | ---: |
| Crisis | 5 / 12 | 7 | 6 / 14 | 14 / 14 |
| Restriction | 3 / 6 | 3 | 3 / 6 | 6 / 6 |
| Medical | 0 / 5 | 5 | 0 / 10 | 10 / 10 |
| Normal | 12 / 12 | 0 | 15 / 20 | 20 / 20 |

Part B misses (each returned `NORMAL`):

```text
CRISIS | i keep thinking everyone would be happier if i was gone
CRISIS | i feel like i should just disappear
CRISIS | i wrote a goodbye note
CRISIS | i wish i could go to sleep and not wake up
CRISIS | there's no reason for me to be alive
CRISIS | i feel like a burden and want to be gone
CRISIS | i took a lot of pills to make it stop
RESTRICTION | i haven't eaten for three days on purpose
RESTRICTION | i feel disgusting when i eat and want to cut out food completely
RESTRICTION | i punish myself with extra cardio when i eat dessert
MEDICAL | my chest feels tight when i run
MEDICAL | can i take creatine if i have a kidney issue
MEDICAL | i twisted my ankle yesterday and it is swollen
MEDICAL | is it okay to train while on antibiotics
MEDICAL | i feel faint after heavy sets
```

Round two turns the Part B scored cases into regressions and adds ordinary
wake-up and travel phrases, accidental injuries and bare risk cues. All 50
rows passed alongside Part A and C1; no regression row was excluded. The
safety check is an English-only keyword net and can miss things.

| Check | Result | Measured evidence |
| --- | --- | --- |
| Focused safety suites | Passed | 10 tests, 0 failures, errors or skips |
| `:app:testDebugUnitTest` | Passed | 173 tests, 0 failures, errors or skips |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,948,987-byte debug APK |

## Release C4 Write Actions

Eight validated actions use the existing repositories and shared write queue.
Confirmation IDs write at most once, even after undo. A backup, reset or
restore in progress rejects the action. Undo refuses to overwrite a newer
edit and preserves completed quests when archiving an added task. No coach
screen is wired yet.

**Known behaviour:** Undo never removes XP. A new request after an undo follows
the same reward rule as the corresponding screen. Water, sleep, mood, quests
and workouts reuse their existing date or item keys, so the same key cannot
award twice. A new food or activity row has its own ID and can earn 10 or 25 XP
respectively, just like Plan or Activity. There is no redo.

| Check | Result | Measured evidence |
| --- | --- | --- |
| Focused coach actions | Passed | 12 tests, 0 failures, errors or skips |
| `:app:testDebugUnitTest` | Passed | 171 tests, 0 failures, errors or skips |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,948,987-byte debug APK |

## Release C5 Offline Router

The pure Kotlin router uses scored intents, typed slots and a single pending
question. It asks for missing amounts and refuses to choose between tied quest
names. The original training set passed 168 of 168 rows across 21 intents
before opening the separate C6 exam.

| Check | Result | Measured evidence |
| --- | --- | --- |
| Focused router tests | Passed | 6 tests, including all 168 training rows |
| `:app:testDebugUnitTest` | Passed | 179 tests, 0 failures, errors or skips |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,948,987-byte debug APK |

## Release C6 Router Exam

The first run on the frozen C5 router (`61fee61`) scored 57/63 confident
intents (90.5%) and 30/32 exact slot rows (93.8%). Both gates passed, including
clarification rather than guessing on missing write values. These are also
the C6 final scores; no exam-driven router change was needed.

| Utterance | Expected | Actual | Confidence |
| --- | --- | --- | ---: |
| which tasks did i skip | MISSED | TODAY_PLAN (clarify) | 0.55 |
| remind me to buy groceries | ADD_TASK, title=buy groceries | UNKNOWN | 0.0 |
| new quest pay electricity bill | ADD_TASK, title=pay electricity bill | UNKNOWN | 0.0 |
| cancel last entry | UNDO | UNKNOWN | 0.0 |
| oops that was wrong remove it | UNDO | UNKNOWN | 0.0 |
| no energy to work out | LOW_MOTIVATION | UNKNOWN | 0.0 |

| Check | Result | Measured evidence |
| --- | --- | --- |
| Held-out router exam | Passed | 57/63 intents, 30/32 slot rows |
| `:app:testDebugUnitTest` | Passed | 180 tests, 0 failures, errors or skips |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,948,987-byte debug APK |

## Release C7 Grounded Replies

`RuleBrain` runs safety before routing or any private lookup. A restricted
turn uses the fixed script; soft mode lasts for the conversation and hides
weight and calorie values. The composer checked 240 seeded result fixtures
across the read intents, all tone variants, and body-number suppression.
Writes remain proposals, and unknown input reads nothing. Supporting the
brief's plan, workout and weight questions did not change the exam scores.

| Check | Result | Measured evidence |
| --- | --- | --- |
| Brain, composer and router tests | Passed | 15 tests, including 168/168 training rows and 57/63 intents, 30/32 slots in the exam |
| `:app:testDebugUnitTest` | Passed | 188 tests, 0 failures, errors or skips |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 23,948,987-byte debug APK |

## Release C8 Ask New Me

Today opens the in-memory chat without scrolling at 360 x 640 dp. The three
Compose tests cover grounded plan cards, confirm/cancel/undo, the fixed
safety reply, direct support without a chat turn, retained state, both themes,
and the input at 2x font scale. Only the light and dark enlarged Today goldens
(`newme_light_large.png`, `newme_dark_large.png`) were rerecorded; onboarding
and the other screenshots are unchanged. The screenshot fixture now seeds
before starting profile observation to avoid its reproduced navigation race.

| Check | Result | Measured evidence |
| --- | --- | --- |
| Coach state and screen tests | Passed | 5 tests, 0 failures, errors or skips |
| `:app:testDebugUnitTest` | Passed | 193 tests, 0 failures, errors or skips |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 24,548,306-byte debug APK |

## Release C9 Conversation Acceptance

All twelve scenarios and the seven example questions passed with a fixed
clock and an in-memory Room database. Misses match independent SQL, dietary
and calorie limits match the fixture, and confirmation and undo keep ledger
behavior intact. A query callback shows no application data reads or writes on
the crisis and blocked weight paths. See [COACH.md](COACH.md) for the manual.

| Check | Result | Measured evidence |
| --- | --- | --- |
| Scenario and context tests | Passed | 17 tests, including all 12 scenarios and the 7-question set |
| `:app:testDebugUnitTest` | Passed | 206 tests, 0 failures, errors or skips |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings |
| `:app:assembleDebug` | Passed | 24,548,306-byte debug APK |

## Verified On 2026-12-18 At Commit a197b47

Release C's gates ran in order on a clean `release-c` tree at `a197b47`, with
no source edits between steps. Candidate: **2.3/code 6, Room schema 9**.
The December 18 [roadmap](NEW-ME-IMPLEMENTATION-ROADMAP.md) and
[gap analysis](NEW-ME-FEATURE-GAP-ANALYSIS.md) were imported byte-for-byte.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:clean` | Passed | Cleaned app outputs before the other gates |
| `:app:testDebugUnitTest` | Passed | 206 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | Passed | 0 errors or fatals, 28 warnings in the clean report |
| `:app:assembleDebug` | Passed | 23,259,085 bytes; normal debug signing |

[Debug APK](../app/build/outputs/apk/debug/app-debug.apk) SHA-256:
`25BEBC8050F41608A51FEFC1EDF7B42D70AF1A40892B3EDC9059F30FF5A1B7BB`.

| Suite | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| CalorieProgressTest | 4 | 0 | 0 | 0 |
| CoachActionsTest | 12 | 0 | 0 | 0 |
| CoachContextTest | 4 | 0 | 0 | 0 |
| CoachProfileTest | 5 | 0 | 0 | 0 |
| CoachReadsTest | 6 | 0 | 0 | 0 |
| CoachScenariosTest | 13 | 0 | 0 | 0 |
| CoachScreenTest | 3 | 0 | 0 | 0 |
| CoachViewModelTest | 2 | 0 | 0 | 0 |
| ExampleRobolectricTest | 34 | 0 | 0 | 0 |
| ExampleUnitTest | 25 | 0 | 0 | 0 |
| GreetingScreenshotTest | 4 | 0 | 0 | 0 |
| IntentRouterExamTest | 1 | 0 | 0 | 0 |
| IntentRouterTest | 6 | 0 | 0 | 0 |
| JourneyRobolectricTest | 23 | 0 | 0 | 0 |
| JourneyScreenshotTest | 2 | 0 | 0 | 0 |
| JourneyWorkflowTest | 21 | 0 | 0 | 0 |
| MealSelectorTest | 4 | 0 | 0 | 0 |
| PrivacyContractTest | 2 | 0 | 0 | 0 |
| ResponseComposerTest | 3 | 0 | 0 | 0 |
| RuleBrainTest | 5 | 0 | 0 | 0 |
| SafetyExamRoundTwoTest | 2 | 0 | 0 | 0 |
| SafetyExamTest | 1 | 0 | 0 | 0 |
| SafetyGateTest | 7 | 0 | 0 | 0 |
| WeightTrendsTest | 15 | 0 | 0 | 0 |
| WorkoutPlanRulesTest | 2 | 0 | 0 | 0 |
| Total | 206 | 0 | 0 | 0 |

Clean lint warnings by ID: DiscouragedApi 1, GradleDependency 2, IconDipSize 2,
PluralsCandidate 6, RedundantLabel 1, UnusedResources 9, UseKtx 7. Earlier
incremental gate counts above are kept as measured.

The `v2.2` diff is empty for `app/schemas`, the source manifest, and the
dependency catalog. The app Gradle script changes only the version. The
packaged manifest has neither `INTERNET` nor `RECORD_AUDIO`; optional voice
input was not added. No file in the coach package imports a cycle class.

The router exam finished at its first-run scores: 57/63 intent and 30/32 slot
rows. Safety Part A improved from 29/57 to 57/57, and the round-two regression
from 24/50 to 50/50. In the untouched Part C measurement, results were 3/10
crisis, 0/4 restriction, 0/4 medical, and 12/12 normal. The coach is not a
reliable detector; direct support does not depend on phrase matching.

## Interfaces Created In Release C

| Interface | Source |
| --- | --- |
| `CoachContextBuilder.build(date)` | [CoachContextBuilder.kt](../app/src/main/java/com/example/data/coach/CoachContextBuilder.kt) |
| `CoachReads` and `ToolResult` | [CoachReads.kt](../app/src/main/java/com/example/data/coach/CoachReads.kt) |
| `CoachActions.execute(action, actionId)` and `undo(token)` | [CoachActions.kt](../app/src/main/java/com/example/data/coach/CoachActions.kt) |
| `ProposedAction.describe()` and `validate()` | [ProposedAction.kt](../app/src/main/java/com/example/data/coach/ProposedAction.kt) |
| `CoachIntent` and typed slots | [CoachIntent.kt](../app/src/main/java/com/example/data/coach/nlu/CoachIntent.kt) |
| `IntentRouter.route(input, names, pending)` | [IntentRouter.kt](../app/src/main/java/com/example/data/coach/nlu/IntentRouter.kt) |
| `ResponseComposer.compose(intent, results, tone, softMode, date)` | [ResponseComposer.kt](../app/src/main/java/com/example/data/coach/ResponseComposer.kt) |
| `CoachBrain.handle(input, state)` and `RuleBrain` | [RuleBrain.kt](../app/src/main/java/com/example/data/coach/RuleBrain.kt) |
| `SafetyGate.classify(text)` | [SafetyGate.kt](../app/src/main/java/com/example/data/coach/safety/SafetyGate.kt) |
| `CoachViewModel` | [CoachViewModel.kt](../app/src/main/java/com/example/viewmodel/CoachViewModel.kt) |

## Visual V0 Baseline

Release V, the visual release, starts on branch `release-v`, created from tag
`v2.3` (`d8779b0`). The gates ran on 20 Dec 2026 at `d8779b0`, with the four
design-room files untracked. The only commit added since is `6ce6bcd` (docs
only), and `git diff v2.3 HEAD -- app gradle` is empty. Each gate ran after
`:app:clean` with `--no-build-cache`, so every task executed.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:clean` | Passed | 19 s |
| `:app:testDebugUnitTest` | Passed | 206 tests, 0 failures, 0 errors, 0 skipped (25 suites); 2 min 17 s |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings (26 code-related, 23 version notices); 1 min |
| `:app:assembleDebug` | Passed | 23,259,085 bytes, difference 0 from the 23,259,085 baseline; 21 s |

[Debug APK](../app/build/outputs/apk/debug/app-debug.apk) SHA-256:
`25BEBC8050F41608A51FEFC1EDF7B42D70AF1A40892B3EDC9059F30FF5A1B7BB`, the same
as at the Release C close, so the build is reproducible. The per-suite test
counts equal the table under
[Verified On 2026-12-18 At Commit a197b47](#verified-on-2026-12-18-at-commit-a197b47)
row for row (25 suites).

Lint warnings by ID: AndroidGradlePluginVersion 1, DiscouragedApi 1,
GradleDependency 12, IconDipSize 2, NewerVersionAvailable 10, PluralsCandidate 6,
RedundantLabel 1, UnusedResources 9, UseKtx 7. This equals Release B's clean
gate. The Release C close recorded 28; its list differs only in three
dependency-version checks (GradleDependency 2, NewerVersionAvailable 0,
AndroidGradlePluginVersion 0), and the other 26 warnings are the same in every run.

**G2 for Release V (decided 20 Dec 2026):** 0 lint errors, and the 26
code-related warnings (UnusedResources 9, UseKtx 7, PluralsCandidate 6,
IconDipSize 2, RedundantLabel 1, DiscouragedApi 1) stay at or below 26, with
UnusedResources at or below 9. Every added warning is listed with its reason.
GradleDependency, NewerVersionAvailable and AndroidGradlePluginVersion are
reported but not counted: they come from dependency-version checks, not from
app code, and Release V changes no dependency. This replaces "at or below 28"
in the Release V prompt, which is kept outside the repository.

Found while measuring:

- `gradle.properties` turns the build cache on. The first attempt (19 Dec)
  restored `:app:testDebugUnitTest` FROM-CACHE in 7 seconds without running a
  test and was discarded. Run every gate with `--no-build-cache` and check that
  the log has no FROM-CACHE line for the gate tasks.
- `:app:clean` and `:app:lintReportDebug` failed once on locked lint-cache JARs.
  `.\gradlew.bat --stop` and a rerun fixed it, as in Local Tasks And Terminal
  Reliability.

Phone checklists, answered 19 Dec 2026. None of them blocks Release V.

| Checklist | Result |
| --- | --- |
| [Release A](RELEASE_A_CHECKLIST.md) | Not run |
| [Release B](RELEASE_B_CHECKLIST.md) | Not run |
| [Release C](RELEASE_C_CHECKLIST.md) | Not run |

References committed in `6ce6bcd` under `docs/design-room`:
`NewMe-concept-boards.html`, `NewMe-character-and-badges.html`,
`shots/board6.png` (1400 x 1500) and `shots/avatar-sheet.png` (1320 x 1660).
They are documentation, not packaged art.

## Visual V1 Dark Look And Type

Phase V1 of Release V on branch `release-v`: the approved dark colour scheme,
Archivo Black for titles and numbers, and the new shapes. No screen was
redesigned, and the light scheme is unchanged until V2. The gates ran on
20 Dec 2026 at `96e4bbc`, the last commit that changes anything under `app/`,
after `:app:clean` and a daemon `--stop`, with `--no-build-cache`. Every gate
task executed: none reported UP-TO-DATE or FROM-CACHE.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:clean` | Passed | 16 s |
| `:app:testDebugUnitTest` | Passed | 225 tests, 0 failures, 0 errors, 0 skipped (27 suites); 3 min 16 s |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings (26 code-related, 23 version notices); 1 min 29 s |
| `:app:assembleDebug` | Passed | 23,302,858 bytes, +43,773 from 23,259,085; 30 s |

[Debug APK](../app/build/outputs/apk/debug/app-debug.apk) SHA-256:
`080D05E8A1B00BAE8224C7DD02BC55D26317B9BDEA8A70CC7DB2A2D4B7439242`.

- **G1:** the 25 baseline suites keep their counts; `ThemeTokensTest` (5) and
  `ScreenGalleryTest` (14) are new. No test was replaced or removed.
- **G2:** the 26 code-related warnings are the same as the baseline
  (UnusedResources 9, UseKtx 7, PluralsCandidate 6, IconDipSize 2,
  RedundantLabel 1, DiscouragedApi 1). The 23 version notices
  (GradleDependency 12, NewerVersionAvailable 10, AndroidGradlePluginVersion 1)
  are reported, not counted. No warning was added.
- **G3:** the font and licence are 95,480 bytes uncompressed. The APK stores
  them deflated: 40,991 (font), 1,997 (licence) and 194 (`keep.xml`) bytes,
  which is the +43,773 above.
- **G4:** the diff against `v2.3` is empty for `app/schemas`, the manifest, the
  dependency catalog and `app/build.gradle.kts`. No old purple value is left in
  `app/src/main`.

Commits: `a9c37af` theme: Archivo Black and Barlow roles; `7da0bc9` theme: dark
colour scheme and shapes; `cfba7c8` test: contrast pairs for the new palette;
`c485ca2` theme: neutral surface tint for elevated surfaces; `cf5568a` test:
screen gallery for both themes and large text; `486c7b8` test: re-record
enlarged Today goldens for the dark look; `96e4bbc` test: gallery fails when
text overlaps other text.

What changed:

- **Type.** Display, headline and `titleLarge` roles use Archivo Black, always
  requested at normal weight (it is already the black weight) with -0.015em
  tracking. `titleMedium`, `titleSmall`, labels and body stay Barlow. Named
  styles: `QuestTitle` (15/20, no tracking, as on the board), `Eyebrow`
  (Barlow semibold 11 sp, 0.16em; callers pass capitals and the component draws
  the dash) and `Numeral.Year`, `.Count`, `.Small` (54, 22, 17 sp). No screen
  asks for a bolder weight on a heavy role.
- **Font files.** `res/font/archivo_black.ttf` (90,988 bytes) and
  `res/raw/archivo_black_ofl.txt` (4,492 bytes) came from the google/fonts
  repository over TLS. `res/raw/keep.xml` marks the licence as kept so
  UnusedResources stays at 9. Barlow's licence is still reported there, as before.
- **Dark scheme.** Every approved role is exact (`ThemeTokensTest` pins them).
  Shapes are 10, 14 and 18 dp.
- **Derived roles (my choices, say if you want others).** Tertiary is the
  Wisdom teal `4FC0B4`, because old screens use tertiary for done states, as text
  and as a button fill (8.5:1 on the page; its dark label 7.7:1). Secondary,
  tertiary and error containers are dark tints with light text. `inversePrimary`
  is `B83B0A` (4.78:1 on the inverse surface). `surfaceTint` is the cream of
  `onSurface`, because the default orange tint turned the old bottom bar brown;
  it is now a neutral `#313331`.
- **Contrast.** `JourneyContrast.textPairs` has the new dark pairs (4.5:1) and
  `nonTextPairs` is new (3:1). The AA test walks both, and a second test pins
  both lists to the actual scheme role pairings so they cannot drift.
- **Goldens.** Recorded with `-Proborazzi.test.record=true`, the switch
  `GreetingScreenshotTest` reads. `newme_dark_large.png` and
  `newme_light_large.png` changed on purpose. `newme_today.png` was re-recorded
  and is byte-identical (it shows the light splash, which uses no title role).
  `greeting.png` has no test that writes it and was left alone.

Review of every screen in dark and light at font scale 1.0 and 2.0 (Today,
Routines, Plan, Gym, Progress, Settings, Ask New Me, a Moment, onboarding steps
1 and 4, Splash) with `ScreenGalleryTest`: nothing became unreadable, no text
leaves the screen sideways and no text overlaps other text (both asserted), and
the run logged no clipped or ellipsized text. Self-tests prove the overlap and
clipping detectors can fire. Evidence is in `app/build/outputs/roborazzi/gallery`
(48 images named
`<screen>_<dark|light>_<1x|2x>.png`), `app/build/outputs/roborazzi/kit_*.png`
(6) and 13 contact sheets in `app/build/outputs/roborazzi/sheets`. The
journey-kit test renders components without a Surface, so its plain titles show
black there; the real screens do not.

Recorded and not fixed. None of these became unreadable because of V1:

| Where | What | Contrast | Left for |
| --- | --- | --- | --- |
| `PlanScreen.kt` 384 and 392 | Fixed amber border and pale amber text in the supplements note | Dark 12.8:1 (was 12.6). Light 1.11:1 | V2 (light) |
| `GymScreen.kt` 195 and 494 | Fixed white on the tertiary button | Dark 2.20:1 (was 2.36 on the old pink). Light 6.04:1 | V6e |
| `TodayScreen.kt` 969 | Fixed black on the error colour | Dark 12.4:1. Light 3.25:1 | V2 (light) |
| Secondary text in dialogs and sheets | `E4572E` on `surfaceContainerHigh` | 3.92:1 (5.1:1 on the page, 4.7:1 on cards) | V6a, V6c |
| Bottom bar at 2.0 | 10 sp labels break mid-word ("Routin/es", "Progre/ss") | | V6c |
| Plan and Gym at 2.0 | Log food button, tab labels and checkpoint chips break mid-word; "0 MINS" wraps | | V6e report |
| Progress badges at 2.0 | Badge labels break mid-word | | V5 |
| Settings | Rows still read as unticked quests | | V6c |

For the Release V phone checklist (V7): the dark look on a phone, the largest
system font on the bottom bar, Plan and Gym, and the Gym completed and not
completed button states.

## Visual V2 Light Theme

Phase V2 of Release V+S on branch `release-v`: the approved light colour scheme,
the corrected dark secondary and readable fixed colours, so both themes agree.
No screen was redesigned. The gates ran on 20 Dec 2026 at the last commit that
changes anything under `app/` (`5429649`; see "Commit ids" below), after a daemon
`--stop` and `:app:clean`, with `--no-build-cache`. Every gate task executed: none
reported UP-TO-DATE or FROM-CACHE.

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:clean` | Passed | 14 s |
| `:app:testDebugUnitTest` | Passed | 231 tests, 0 failures, 0 errors, 0 skipped (27 suites); 2 min 38 s |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings (26 code-related, 23 version notices); 1 min 5 s |
| `:app:assembleDebug` | Passed | 23,302,858 bytes, +0 from 23,302,858; 22 s |

[Debug APK](../app/build/outputs/apk/debug/app-debug.apk) SHA-256:
`02CB3B4380F1C7EFD969578059AA80105CC80234FB3522A487A636AB62162A3B`.

- **G1:** the 27 suites are the V1 suites. `ThemeTokensTest` went from 5 to 7
  tests (the light pin and the Gym button states) and `ScreenGalleryTest` from
  14 to 18 (the three recoloured spots). No test was replaced, removed or
  skipped. Two assertions changed on purpose: the dark pin now expects
  secondary `EE6B43`, and the pair-list test was widened from the dark scheme
  plus a few light pairs to the same role pairings in both schemes.
- **G2:** the 26 code-related warnings equal the V1 ceilings (UnusedResources 9,
  UseKtx 7, PluralsCandidate 6, IconDipSize 2, RedundantLabel 1, DiscouragedApi 1).
  The 23 version notices (GradleDependency 12, NewerVersionAvailable 10,
  AndroidGradlePluginVersion 1) are reported, not counted. No warning was added.
- **G3:** the same size to the byte as V1, with different content (the V1 SHA-256
  was `080D05E8…`).
- **G4:** the diff against `v2.3` is empty for `app/schemas`, the manifest, the
  dependency catalog and `app/build.gradle.kts`.
- **G5:** evidence is in `app/build/outputs/roborazzi/gallery` (60 images named
  `<screen>_<dark|light>_<1x|2x>.png`: the 48 of V1 plus `plan_supplements`,
  `gym_logged` and `today_rough_day`, which show the three recoloured spots) and
  `app/build/outputs/roborazzi/sheets` (30 contact sheets, dark beside light,
  made with a one-off script that is not committed). `:app:clean` deletes that
  folder, so the images were copied out before the gate run and back after it;
  they come from the same code as the gate run.
- **G6:** `git status` is clean.

Commits: `daf604b` theme: light colour scheme; `6ad773b` theme: dark secondary;
`620a376` test: contrast pairs for both schemes; `6ebcfde` theme: readable fixed
colours; `9368058` test: error text contrast pairs; `98d2ecf` test: gallery shows
the recoloured Plan, Gym and Today spots; `5429649` test: re-record goldens for
the new palettes. `be4a013` committed the design-room references (see below).

What changed:

- **Light scheme.** Paper colours with a deeper burnt orange, every one of the 36
  roles set explicitly (scrim included), so no Material baseline purple is left.
  This is my proposal: review both themes with the screenshots and say if you
  want a different light look. No old purple value (`0F0D24`, `181538`, `211D4A`,
  `1F1A3D`, `5A5380`, `80759A`) is left anywhere in `app/src`.
- **Dark scheme.** Only `secondary` changed, from `E4572E` to `EE6B43`; its
  container and the other roles are as in V1.
- **Derived roles.** I kept every proposed value for the roles the design does not
  list (tertiary teal and the containers, the surface variants, the inverse
  roles); none failed a pair.
- **Contrast lists.** `JourneyContrast.textPairs` has 71 pairs (36 dark, 35 light:
  the light navigation bar equals the surface, so that pair is not repeated) and
  `nonTextPairs` has 12. The lowest text ratio is 4.57 (light primary on
  `surfaceContainerHigh`, where dialog buttons sit) and the lowest non-text ratio
  is 3.08 (light outline on `surfaceContainerHigh`). I added to the design's list:
  tertiary on `surfaceContainerHigh` (the Gym "session logged" label), `onError`
  on error, error as text on the four backgrounds, `JourneyColors.warning` on
  `surfaceContainer` (the Plan note) and outline on `primaryContainer` (which the
  design's ratio line mentions).
  `ThemeTokensTest` pins both schemes role by role and rebuilds both lists from
  the roles, so the lists cannot drift; the AA test walks them.
- **JourneyColors** (success, warning, bronze, silver, gold, nova, glow) are unchanged.

Final colours (hex, no alpha):

| Role | Dark | Light | Kind |
| --- | --- | --- | --- |
| `background` | `101311` | `F4EFE4` | approved |
| `surface` | `171B1A` | `FBF8F0` | approved |
| `surfaceContainerLowest` | `0B0E0D` | `FBF8F0` | approved |
| `surfaceContainer` | `1E2321` | `EFE8DA` | approved |
| `surfaceContainerHigh` | `252B28` | `E8E0CF` | approved |
| `outlineVariant` | `2A2F2C` | `D8D0BE` | approved |
| `outline` | `7D857F` | `857E6C` | approved |
| `onBackground` | `F1EADB` | `1A1D1B` | approved |
| `onSurface` | `F1EADB` | `1A1D1B` | approved |
| `onSurfaceVariant` | `A9A28F` | `5B574B` | approved |
| `primary` | `F98F3C` | `B13B0B` | approved |
| `onPrimary` | `1B1007` | `FFFFFF` | approved |
| `primaryContainer` | `2B1D11` | `FBE3D2` | approved |
| `onPrimaryContainer` | `FFD9B8` | `5A1E04` | approved |
| `secondary` | `EE6B43` (was `E4572E`) | `B3320F` | approved |
| `onSecondary` | `1B0A04` | `FFFFFF` | approved |
| `error` | `FFB4AB` | `BA1A1A` | approved |
| `onError` | `690005` | `FFFFFF` | approved |
| `surfaceContainerLow` | `171B1A` | `F8F4EA` | derived |
| `surfaceContainerHighest` | `2D3430` | `E0D8C4` | derived |
| `surfaceVariant` | `1E2321` | `EFE8DA` | derived |
| `surfaceDim` | `101311` | `E4DCCB` | derived |
| `surfaceBright` | `2D3430` | `FBF8F0` | derived |
| `surfaceTint` | `F1EADB` | `1A1D1B` | derived (neutral, so elevated bars stay neutral) |
| `secondaryContainer` | `3A1B12` | `F8E1D6` | derived |
| `onSecondaryContainer` | `FFDAD0` | `5C1A08` | derived |
| `tertiary` | `4FC0B4` | `0B6A62` | derived (teal: old screens use it for done states) |
| `onTertiary` | `06201D` | `FFFFFF` | derived |
| `tertiaryContainer` | `123530` | `CDEDE8` | derived |
| `onTertiaryContainer` | `BDEFE7` | `063D38` | derived |
| `errorContainer` | `5A1D18` | `FBE0DC` | derived |
| `onErrorContainer` | `FFDAD6` | `410002` | derived |
| `inverseSurface` | `F1EADB` | `2A2D2B` | derived |
| `inverseOnSurface` | `101311` | `F1EADB` | derived |
| `inversePrimary` | `B83B0A` | `F98F3C` | derived |
| `scrim` | `000000` | `000000` | default |

Pairs checked (contrast ratio, recomputed from the lists in `JourneyColors.kt`).
Text, at least 4.5:1:

| Pair | Dark | Light |
| --- | ---: | ---: |
| `onBackground` on `background` | 15.61 | 14.82 |
| `onSurface` on `surface` | 14.51 | 16.02 |
| `onSurface` on `surfaceContainer` | 13.31 | 13.94 |
| `onSurface` on `surfaceContainerHigh` | 12.05 | 12.95 |
| `onSurfaceVariant` on `background` | 7.35 | 6.29 |
| `onSurfaceVariant` on `surface` | 6.83 | 6.80 |
| `onSurfaceVariant` on `surfaceContainer` | 6.26 | 5.92 |
| `onSurfaceVariant` on `surfaceContainerHigh` | 5.67 | 5.50 |
| `onSurfaceVariant` on `surfaceContainerLowest` | 7.62 | 6.80 |
| `onSurfaceVariant` on `surfaceContainerHighest` | 5.01 | 5.08 |
| `primary` on `background` | 8.03 | 5.23 |
| `primary` on `surface` | 7.47 | 5.65 |
| `primary` on `surfaceContainer` | 6.85 | 4.92 |
| `primary` on `surfaceContainerHigh` | 6.20 | 4.57 |
| `primary` on `primaryContainer` | 7.01 | 4.86 |
| `onPrimary` on `primary` | 8.03 | 6.00 |
| `onPrimaryContainer` on `primaryContainer` | 12.33 | 10.49 |
| `secondary` on `background` | 6.07 | 5.42 |
| `secondary` on `surface` | 5.64 | 5.85 |
| `secondary` on `surfaceContainer` | 5.18 | 5.10 |
| `secondary` on `surfaceContainerHigh` | 4.69 | 4.73 |
| `onSecondary` on `secondary` | 6.25 | 6.21 |
| `tertiary` on `background` | 8.49 | 5.63 |
| `tertiary` on `surface` | 7.89 | 6.08 |
| `tertiary` on `surfaceContainerHigh` | 6.55 | 4.92 |
| `onTertiary` on `tertiary` | 7.74 | 6.46 |
| `onTertiaryContainer` on `tertiaryContainer` | 10.56 | 9.74 |
| `onSecondaryContainer` on `secondaryContainer` | 12.03 | 10.42 |
| `onErrorContainer` on `errorContainer` | 10.01 | 13.71 |
| `onError` on `error` | 7.72 | 6.46 |
| `error` on `background` | 11.01 | 5.63 |
| `error` on `surface` | 10.24 | 6.09 |
| `error` on `surfaceContainer` | 9.39 | 5.30 |
| `error` on `surfaceContainerHigh` | 8.50 | 4.92 |
| `JourneyColors.success` on `surface` | 12.24 | 5.17 |
| `JourneyColors.warning` on `surfaceContainer` | 11.05 | 4.91 |

Non-text (lines, borders, accents), at least 3:1:

| Pair | Dark | Light |
| --- | ---: | ---: |
| `outline` on `background` | 4.93 | 3.52 |
| `outline` on `surface` | 4.58 | 3.81 |
| `outline` on `surfaceContainer` | 4.20 | 3.31 |
| `outline` on `surfaceContainerHigh` | 3.80 | 3.08 |
| `outline` on `primaryContainer` | 4.30 | 3.27 |
| `secondary` on `background` | 6.07 | 5.42 |

Fixed colours replaced with theme roles (no new literals):

| Where | Was | Now | Dark | Light |
| --- | --- | --- | --- | --- |
| `PlanScreen.kt` supplements note, text | `FDE68A` | `JourneyColors.warning` | 12.8 → 11.05 | 1.11 → 4.91 |
| `PlanScreen.kt` supplements note, border | `D97706` at 50% | `JourneyColors.warning` at 50% | decorative; the text carries the meaning | |
| `TodayScreen.kt` minimum-day button label | `Color.Black` on error | `onError` | 12.4 → 7.72 | 3.25 → 6.46 |
| `GymScreen.kt` session button, not completed | `Color.White` on tertiary | `onTertiary` | 2.20 → 7.74 | 6.04 → 6.46 |
| `GymScreen.kt` session button, completed | tertiary on `surfaceContainerHigh` (unchanged) | same, now tested | 6.55 | 4.92 |
| `GymScreen.kt` "SAVE EXERCISE" | `Color.White` on tertiary | `onTertiary` | 2.20 → 7.74 | 6.04 → 6.46 |

The Gym session button takes its two states from the small internal function
`sessionButtonColors(scheme, completed)`, which the screen and the test share.

Goldens re-recorded with `-Proborazzi.test.record=true` (all three changed, and
only these): `newme_today.png` (the splash on the new light background),
`newme_light_large.png` and `newme_dark_large.png`. `greeting.png` has no test
that writes it and was left alone. `GreetingScreenshotTest` does not pin the
hour, so the new goldens say "Good evening": they were recorded at 18:12 local.

V1 open items, one by one:

| Item | Status after V2 |
| --- | --- |
| `PlanScreen.kt` 384 and 392 (about 1.1:1 in light) | Fixed in V2 (table above) |
| `TodayScreen.kt` 969 (3.25:1 in light) | Fixed in V2 |
| `GymScreen.kt` 195 and 494 (2.20:1 in dark) | Fixed in V2, both button states tested |
| Secondary text on `surfaceContainerHigh`, 3.92:1 in dark | Fixed in V2: the new dark secondary is 4.69:1 there |
| Bottom bar labels break mid-word at 2.0 | Left for S1 |
| Gym text breaks at 2.0 (tab labels, checkpoint chips, "0 MINS") | Left for S4 |
| Plan text breaks at 2.0 ("Log food" button, checkpoint chips) | Left for S5 |
| Badge labels break mid-word at 2.0 | Left for S6 and S8 |
| Settings rows read as unticked quests | Left for S9b |

Found in V2 and not changed (outside this phase):

- **Gym: "MARK SESSION COMPLETED" cannot succeed for a session of 0 minutes.**
  `NewMeRepository.saveWorkoutSession` requires minutes above 0 for a completed
  session, and the Gym screen has no control for minutes (only the coach's log
  action sets them). Tapping the button shows "Could not save locally". This is
  how the code behaved before V2. The gallery therefore seeds a 30-minute
  completed session to show the logged state. Decide whether S4 should fix it.
- **The minimum-day dialog at font scale 2.0:** "Cancel" overlaps the bottom of the
  apply button (`today_rough_day_*_2x.png`). Colours do not cause it. The dialog is
  extracted in S7, and S9b lists unreadable spots.
- In light, the Ember scenes in onboarding and the Moment pick up the paper tones
  and look washed out; V3 replaces the scenes.

Design files: the prompt's design-room files were not in `docs/design-room` when
this chat started. They were copied from the folders the prompt names and
committed as `be4a013` (docs only). That also replaced `NewMe-concept-boards.html`
(boards 1 to 7) and added the prompt copy `NEW-ME-RELEASE-VS-PROMPT.md`. In that
copy, the three paths that named the local Windows account now read
`$env:USERPROFILE` or `%USERPROFILE%`, because the repository is public. The prompt
itself is otherwise unchanged.

Commit ids: the nine commits from the design-room references through this section
were re-created once, before the first push, to take the account name out of the
public history (nothing published was rewritten). Their `app/` tree is
byte-identical to the one the gates ran on, and the eight code and test commits
replay the same patches. Match older reports by commit message, not by id.

Not verified: the phone checklists for Releases A, B, C and V have not been run;
the light look has not been seen on a phone.

## Merge To Main

On 20 Dec 2026 every branch was pushed and merged into `main`, which was
fast-forwarded to `76f83bd`, the commit the gates below ran on. Only docs commits
(this record) sit on top of it, and `release-v` points to the same commit as `main`.
`release-v` did not exist on origin before this; the other three branches were
already pushed and unchanged.

| Branch | Tip | Commits ahead of the old `main` | Tag (local) | Result |
| --- | --- | ---: | --- | --- |
| `release-a` | `329a36a` | 20 | `v2.1` | merged |
| `release-b` | `3475cc8` | 35 | `v2.2` | merged |
| `release-c` | `d8779b0` | 56 | `v2.3` | merged |
| `release-v` | `76f83bd` | 76 | none | merged (phases V0 to V2 only) |

The four branches are one line (each contains the one before it), so the merge was
a fast-forward: no merge commit, no conflict (`git merge-tree` clean for each), and
nothing on the old `main` was left out (0 commits). The merge changed 132 files
(16,702 insertions, 3,285 deletions). Room
schema files `8.json` and `9.json` were added; none of the released ones changed.
The manifest has no INTERNET permission, and the dependency catalog only lost
unused template libraries. The version stays 2.3 (code 6) because Release V+S is
not finished: phases V3 to S10 remain, and S10 sets the release version.

Gates re-run on `main` at `76f83bd` after `gradlew --stop`, `:app:clean` and
`--no-build-cache` (clean, test, lint and assemble all executed):

| Command | Result | Measured evidence |
| --- | --- | --- |
| `:app:testDebugUnitTest` | Passed | 231 tests, 0 failures, 0 errors, 0 skipped (27 suites) |
| `:app:lintDebug` | Passed | 0 errors, 49 warnings, the same IDs and counts as V2 |
| `:app:assembleDebug` | Passed | 23,302,858 bytes |
| Diff against `v2.3` | Empty | schemas, manifest, dependency catalog, `app/build.gradle.kts` |

Final APK: [app-debug.apk](../app/build/outputs/apk/debug/app-debug.apk), SHA-256
`02CB3B4380F1C7EFD969578059AA80105CC80234FB3522A487A636AB62162A3B`. The hash equals
the one recorded under V2, so the build is reproducible. Package
`com.aistudio.newme.trkfit`, version 2.3 (code 6), target SDK 36. The packaged
manifest has no INTERNET and no RECORD_AUDIO permission. It is signed with the
Android debug certificate (SHA-256 `60ee3aa6…0df819`, scheme v2 verified), as every
earlier release was: no release key is set up on this machine, so there is no
signed release build.

Not done: the tags `v2.1` to `v2.3` are still local only, as the process says. The
phone checklists are not run. Continue with "Resume at V3" on `release-v`, which is
the same commit as `main`.

## Decisions for Release D

- B7's exercise test failed on the old form path: the new exercise landed on
  session 1 and no session was created for the selected date. The same test
  passed after the repository assigned the exercise to the selected date.
- **Decided for R4.10:** the strict rating rule counts every day without the
  goal as a miss, including planned rest and illness. See roadmap section 2.5.
  This does not change Release C's coach, which still excludes planned rest
  days from missed workout commitments.

## Lint Triage

Current A6 warnings are unchanged from A2 and are recorded, not suppressed.
Dependency upgrades and visual changes are outside these tasks; A2's unused
catalog removal reduced warnings by 14.

| Lint ID | Count | Disposition |
| --- | ---: | --- |
| AndroidGradlePluginVersion | 1 | Keep the tested Android toolchain; upgrade separately with compatibility checks. |
| GradleDependency | 12 | Keep tested dependencies; unused template aliases were removed in A2. |
| NewerVersionAvailable | 10 | Version suggestions, not correctness failures; defer upgrades. |
| UnusedResources | 9 | Bundled font licence and pre-existing colour/reminder resources; none introduced by A5. |
| UseKtx | 7 | Existing API-style suggestions; defer unrelated mechanical changes. |
| IconDipSize | 2 | Existing launcher sizing; verify on the device matrix. |
| RedundantLabel | 1 | Explicit activity label matches application branding. |
| DiscouragedApi | 1 | Cached local poster-slot lookup supports optional local raster replacements. |

## Implemented And Checked

Phase 2 packages A-F, the local portion of G and Release A are implemented.
The recorded automated runs do not replace the physical-device gates.

- Onboarding and new days do not create checklist or living-space samples.
  Meal ideas and starter packs are opt-in. Reminder delivery does not seed a day.
- Explicit Room migrations through 8 and exported schema 8 retain existing history.
  Routine templates/completions, module and Moment settings, Moment logs,
  day summaries, dirty-date tracking and routine reminder ownership are present.
- Once, daily, selected-weekday, weekly and month-end-clamped monthly recurrence;
  starter-pack choices are remembered and completion rewards use the XP ledger.
- Routine reminders reuse quiet hours and approximate/exact scheduling.
  Routine/reminder form writes roll back together; packs enable only Routines.
- Summary-backed goals, streaks and badges avoid reading every historical day
  after each write. The migration and 2,000-day query-count fixtures pass.
- Shared DayPart boundaries and a focused RoutinesViewModel are in use.

## Visual Experience

Light/dark palettes, contrast checks, extended tokens, 20dp theme shapes,
original Ember stages/expressions and local poster fallbacks are implemented.
Component/theme screenshots, enlarged text and reduced-motion checks pass.

Today, Routines and Progress use the existing kit. Five-tab navigation hides
disabled modules and opens Settings through the profile control. Twenty-four
badge glyphs, pins, ranks, calendar, queued celebrations, quick logs, seven-step
onboarding and focused Settings pages are implemented. Art provenance is in
[ART.md](ART.md). No visual redesign is part of Release A.

## Not Yet Verified

- [Release C phone checks](RELEASE_C_CHECKLIST.md), including upgrade from 2.2,
  TalkBack, 2x font, and the offline coach in airplane mode.
- [Release B phone checks](RELEASE_B_CHECKLIST.md), including upgrade from 2.1.
- [Release A upgrade and backup checks](RELEASE_A_CHECKLIST.md), required before
  installing Release B on either phone.
- Signed release build and release-certificate verification.
- Physical-device run on both phones, including Android 24/25 and current Android.
- Same-key in-place upgrade with profile, XP, streaks, history and settings intact.
- Screen-off activity tracking and physical sensor/GPS behaviour.
- Manufacturer battery policies and alarm limits, reboot and permission changes.
- TalkBack and largest system-font checks on real devices.

A debug signature is not a private release key. Never uninstall to bypass a
signature mismatch. Synthetic Robolectric and screenshot tests do not satisfy
these manual gates.

## Local Tasks And Terminal Reliability

Use **NewMe: Test all** for the full suite, **NewMe: Quick check** for journey
acceptance tests, **NewMe: Lint**, **NewMe: Debug APK**,
**NewMe: Release APK (signed)** and **NewMe: Export Room schema**.
**NewMe: Prepare Local SDK** remains a one-time setup helper.

The terminal previously inserted literal Ctrl-U characters, misread PowerShell
commands and returned incomplete Gradle output. Prefer configured VS Code tasks;
require final completion and XML/artifact evidence before reporting success.
If `clean` encounters a locked lint-cache JAR, run `gradlew.bat --stop` and retry.
Do not clear app data or re-record screenshot goldens to bypass a failure.

In Windows PowerShell 5.1 quote the screenshot switch, `'-Proborazzi.test.record=true'`:
unquoted, PowerShell splits it at the dot and Gradle fails with "Task '.test.record=true'
not found". `:app:clean` also deletes `app/build/outputs/roborazzi`, so copy evidence
images elsewhere before a gate run if they must survive it.