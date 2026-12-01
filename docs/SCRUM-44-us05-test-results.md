# SCRUM-44 — US-05 test results

**US-05 “Owner sets the repair cost” — test results**

Environment: Android emulator (Medium Phone, API 37.2), Firebase project `hofra-7063d`, notifier running with `node index.js`.
Test data: one report for 2 participants; cost entered from the owner cost screen.

| # | Test case | Expected | Actual | Result |
|---|---|---|---|---|
| 1 | Valid cost: 300 TND | Cost accepted and saved | Cost saved (300.000 TND) | PASS |
| 2 | Cost = 0 | Rejected | Error: “Enter a cost in TND greater than 0.” | PASS |
| 3 | Negative cost: -50 | Rejected | Error shown, nothing saved | PASS |
| 4 | Empty field | Rejected | Error shown, nothing saved | PASS |
| 5 | Non-numeric value: “abc” | Rejected | Field only accepts numbers; error shown | PASS |
| 6 | Equal split: 300 TND, 2 participants | 150 TND each | 150.000 + 150.000 = 300.000 | PASS |
| 7 | Sum of shares for an odd amount: 100 TND, 3 participants | Shares add up exactly to 100 | 33.334 + 33.333 + 33.333 = 100.000 (millime rounding) | PASS |
| 8 | Participant notification | Each participant receives their share | Push “Repair cost set: 300.000 TND. Your share is ready to pay.” received on the emulator | PASS |
| 9 | Participant with no FCM token | Skipped without crashing | Notifier printed “No token for user2, skipped.” | PASS |

**Result: all cases PASS.** The cost is validated (> 0 TND), split into equal shares with exact millime rounding, and each participant is notified of their share.

Note: the standalone cost-input screen is on `feature/SCRUM-41-cost-input-validation`; the split and notification are in the notifier (`feature/SCRUM-42-43-cost-split-notify`). The in-app **Set the repair cost** dialog lives on `full-app` and will be covered again after the PRs are merged.
