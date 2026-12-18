# Release C Phone Checklist

Candidate: **NewMe 2.3, version code 6, Room schema 9**. See [STATUS.md](STATUS.md)
for the verified debug APK. Keep a separate encrypted backup and use the same
signing certificate to upgrade. Do not uninstall to work around a signature
mismatch. The [Release B checklist](RELEASE_B_CHECKLIST.md) still applies.

| Done | Check | Results |
| --- | --- | --- |
| [ ] | Install over 2.2. Verify the profile, history, quests, meals, workout plans, logs, settings, and XP remain intact. | Not run |
| [ ] | Compare the seven brief questions with the app screens: today's plan, workout, dinner, weight change, this week's misses, recording a completed workout, and low motivation. | Not run |
| [ ] | Ask to record a completed workout. Answer the duration prompt, confirm the record, and undo it. Check the original session and XP ledger. | Not run |
| [ ] | Say that you feel unmotivated. Verify the reply offers a kind small step and no weight, calorie, or appearance judgment. | Not run |
| [ ] | Try one synthetic crisis phrase from the C1 test table. Verify the fixed support script with no confirmation, then close and reopen the app to check the conversation was not stored. | Not run |
| [ ] | Open Need support? without sending anything. Verify the script is available without a matched phrase. | Not run |
| [ ] | For each write, check the exact confirmation details and that Cancel leaves the records untouched. | Not run |
| [ ] | Open and use the coach in light and dark mode. | Not run |
| [ ] | At 2x font scale, verify the input, Send, confirmation, and Undo stay reachable. | Not run |
| [ ] | With TalkBack, verify the newest reply, cards, and buttons are announced intelligibly. | Not run |
| [ ] | Repeat a read, a confirmed write, and direct support in airplane mode. Verify the installed app requests no network or microphone permission. | Not run |

Record device, Android version, signing method, and observations. Automated
tests do not replace these checks; no device upgrade or release signing was
performed for this candidate.