# Release A Phone Checklist

Candidate: **NewMe 2.1, version code 4, Room schema 8**. Automated verification
and the APK hash are recorded in [STATUS.md](STATUS.md).

All checks below are pending. Record the phone model, Android version, date and
observed result for each check; repeat on the second phone where applicable.
Use synthetic data and keep a separate encrypted backup before upgrade testing.

| Done | Check | Results |
| --- | --- | --- |
| [ ] | Install over the current build without uninstalling, using the same debug certificate. Confirm profile, XP, streak, routines, history and settings are intact. | Not run |
| [ ] | Add a one-time quest, complete it, undo and complete it again. Confirm only +10 XP total and that the quest is absent tomorrow. | Not run |
| [ ] | Archive a routine, try immediate Undo, archive again and Restore. Confirm yesterday's history and earned XP never change. | Not run |
| [ ] | Skip a comeback prompt after an absence. Confirm it does not return the next day; a new absence after an eligible action may offer another. | Not run |
| [ ] | On a fresh installation on the second phone or an emulator, finish onboarding without packs. Confirm Add quest is visible, no red goal warning appears and no sample records are pre-filled. | Not run |
| [ ] | Export an encrypted backup locally, then restore it. Confirm profile, XP, settings, routine bounds, completions and other records return. | Not run |

Do not uninstall or clear app data to bypass a certificate mismatch. A debug
certificate is not the private release certificate. This checklist does not
claim signed-release, sensor, screen-off, manufacturer-alarm or accessibility
verification; those remaining gates are listed in [STATUS.md](STATUS.md).

Nothing is published automatically. Do not start Release B until Release A's
device results have been reviewed.