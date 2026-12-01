# 8.4 Acceptance Test Scenarios — Sprint 1

Scope: US-01, US-02, US-03, US-05. Each scenario is executed by the Product Owner at the Sprint Review; the Result column is filled with PASS or FAIL.

---

## TC-01 — US-01: Citizen reports a pothole

**Preconditions:** signed in as Citizen; location permission granted; internet on; camera available.

| # | Step | Expected result |
|---|---|---|
| 1 | From Home, tap **Report a pothole**. | The report screen opens and shows "Finding your location…". |
| 2 | Tap **Take photo**, photograph a pothole, and confirm. | The photo preview is displayed; the AI check runs; the location is shown as coordinates with an accuracy in metres. |
| 3 | Leave the note empty. | **Submit** is enabled, because the note is optional, and only when both photo and location are present. |
| 4 | Enter the note "Big pothole near the school". | The text is accepted. |
| 5 | Tap **Submit**. | "Sending report…" is shown, then "Report sent. A new ticket was created and the owner is notified."; the screen closes. |
| 6 | In Firestore, open the `tickets` collection. | A new document exists with `status = PENDING`, `reportCount = 1`, `firstPhotoId`, `latitude`, `longitude`, `note`, and the reporter's id in `reporterIds`. |
| 7 | Turn off internet and repeat steps 1–5. | "No internet: your report is saved and will be sent automatically." is shown; when internet returns, the report uploads without being re-entered. |
| 8 | Submit a second report within 20 m of the first one. | "Report sent. It joined an existing ticket for this pothole." is shown; the same ticket has `reportCount = 2`. |

**Expected final result:** the report is saved and visible to the owner as a PENDING ticket; no duplicate ticket is created for the same pothole.

---

## TC-02 — US-02: Owner is notified of new reports

**Preconditions:** owner signed in on the emulator; `users/owner.fcmToken` saved; notifier running (`node index.js`); app in the background.

| # | Step | Expected result |
|---|---|---|
| 1 | As a Citizen, submit a new pothole report. | The report is saved with `status = PENDING`. |
| 2 | Start a stopwatch and wait on the owner device. | A notification titled **New pothole report** appears **within 60 seconds**; the body is the report note (or a default text when the note is empty). |
| 3 | Tap the notification. | The report detail screen opens directly, showing the photo, location and note of that report (not the home screen). |
| 4 | Go back and open the owner **Inbox**. | The new report is listed first and marked **UNREAD**. All unread reports appear before read ones; within each group, the newest `createdAt` is first. |
| 5 | Open the report, then return to the Inbox. | The report is now **READ** and has moved below the unread reports. |

**Expected final result:** notification arrives within 1 minute, opens the correct report, and unread reports are listed newest-first.

---

## TC-03 — US-03: Owner approves or rejects a report

**Preconditions:** owner signed in; at least one PENDING ticket reported by a Citizen.

| # | Step | Expected result |
|---|---|---|
| 1 | From the owner Home, open **Inbox** (pending reports). | The list of PENDING tickets is shown. |
| 2 | Open a pending ticket. | The detail shows the photo, location, note, status **PENDING**, and the actions **Approve report** and **Reject report**. |
| 3 | Tap **Approve report**. | "Report approved." is shown; the status becomes **APPROVED**; the approve/reject actions disappear. |
| 4 | Open a second pending ticket and tap **Reject report**. | A dialog asks "Why is the report rejected?". |
| 5 | Enter the reason "Not a pothole" and confirm. | "Report rejected." is shown; the status becomes **REJECTED** and the detail displays "Reason: Not a pothole". |
| 6 | As the Citizen, open **My reports**. | The ticket shows the new status; a rejected ticket displays the reason and offers no payment or chat actions. |
| 7 | As the owner, reopen the approved ticket. | No approve/reject action is available; a report cannot be approved or rejected twice. |

**Expected final result:** the owner can approve or reject a PENDING report, the new status is persisted, and the Citizen sees the decision and reason.

---

## TC-04 — US-05: Owner sets the repair cost

**Preconditions:** owner signed in; one APPROVED ticket with no cost set; exactly 2 citizens in `reporterIds`; both participants have accounts.

| # | Step | Expected result |
|---|---|---|
| 1 | Open the approved ticket. | The action **Set the repair cost** is visible and the funding panel is hidden (cost is 0). |
| 2 | Tap **Set the repair cost**. | A dialog opens with the message "The cost is split equally between the 2 citizen(s) who reported it." |
| 3 | Enter `0`, then `-50`, then `abc`, then leave it empty, then enter `12.3456`, confirming each time. | Every invalid value is refused with "Enter a cost in TND greater than 0." and no cost is saved. |
| 4 | Enter `300` and confirm. | "Cost set. Shares sent to the citizens." is shown and the dialog closes. |
| 5 | Check the ticket detail. | Cost is **300.000 TND**, funded amount is 0.000, funding is 0%, and **Set the repair cost** is no longer available. |
| 6 | In Firestore, open the `shares` collection. | Two share documents exist for this ticket, 150.000 TND each, with status UNPAID; the two shares add up exactly to 300.000. |
| 7 | Check the two participants' devices. | Each receives "Repair cost set: 300.000 TND. Your share is ready to pay." and sees a 150.000 TND share on the ticket. |
| 8 | Repeat the test with a cost of `100` and 3 participants. | The shares are 33.334, 33.333 and 33.333 TND; their sum is exactly 100.000 TND (millime rounding). |
| 9 | As the owner, reopen the ticket after the cost is set. | **Set the repair cost** is no longer offered; the cost cannot be set twice. |

**Expected final result:** a valid cost greater than 0 is saved, split equally with exact millime rounding, and every participant is notified of their share.
