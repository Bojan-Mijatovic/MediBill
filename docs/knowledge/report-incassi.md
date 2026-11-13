# Report incassi

Monthly report of the receipts and of the co-pay ("Ticket") collected. The backend (`GET /api/reports/monthly?month=yyyy-MM`) takes the receipts issued in the month, leaves out the cancelled (STORNATA) ones, and returns their count, the total at tariff price, the exempt part, the co-pay issued, the co-pay collected (receipts PAGATA only) and a count per status. The Report incassi page (`/report`, in the side menu) shows these figures for one month, with ‹ / › to move between months.

**Code paths**: `backend/src/main/java/com/medibill/report`, `frontend/src/app/features/reports`

**Key files**:
- `backend/src/main/java/com/medibill/report/ReportController.java`: `GET /api/reports/monthly`, which filters the receipts by month and status and sums them
- `backend/src/main/java/com/medibill/report/MonthlyReport.java`: the response (month, receipts, total, exempt, copay, collected, byStatus)
- `backend/src/test/java/com/medibill/report/ReportControllerTest.java`: the October report without the cancelled receipt
- `frontend/src/app/features/reports/report.component.ts`: the Report incassi page (Ricevute, Importo a tariffa, Esente, Ticket emesso, Ticket incassato)

**People who know it**: Roberto Ferri (BIL-15, BIL-16: the monthly report backend), Chiara Marchetti (BIL-15: the Report incassi page; BIL-18: the month helpers in `frontend/src/app/shared/utils/dates.ts`)

## Known issues

### BIL-18: Report incassi opens on the previous month
- **Type**: bug
- **Resolved**: 2026-11-02 by Chiara Marchetti (commit 0ca5391); ticket closed in Jira on 2026-11-07
- **Symptom**: on 2 November 2026 the Report incassi page (`/report`) opened on "ottobre 2026" instead of "novembre 2026", so it showed (and requested from `GET /api/reports/monthly?month=…`) the previous month's figures. Frontend only. Found in testing (label COLLAUDO).
- **Search terms**: `Report incassi`, `/report`, `ottobre 2026`, `novembre 2026`, `mese sbagliato`, `report incassi apre il mese precedente`, `report si apre sul mese scorso`, `mese corrente sbagliato`, `‹ ›`, `month-label`, `report opens on the previous month`, `wrong month in the report`, `current month off by one`, `getMonth zero-based`, `monthOf`, `addMonths`, `dates.ts`
- **Root cause**: the shared helper `monthOf()` in `frontend/src/app/shared/utils/dates.ts` (added in BIL-15, commit f27eb4c) built "yyyy-MM" from `Date.getMonth()`, which counts from 0 (January = 0), so the current month came out one month early; `ReportComponent` starts from `monthOf(new Date())` (**confirmed**: commit 0ca5391, "monthOf() used getMonth() (0 = January): in November the page showed October", and the comment by Chiara Marchetti on BIL-18). **Assumed** from the code, not stated in the ticket: `addMonths()` also goes through `monthOf()`, so the ‹ / › buttons were off by one as well, and in January the month would have been "yyyy-00".
- **Fix**: `monthOf()` now uses `date.getMonth() + 1`. Commit 0ca5391, file `frontend/src/app/shared/utils/dates.ts` (one line); `report.component.ts` was not changed.
- **How to verify**: open `/report` and check that the month label is the current month and that › / ‹ move by exactly one month. The browser test `report incassi: October without the cancelled receipt` (`e2e/tests/receipts.smoke.spec.ts`, added later in commit 7b4844d) fixes the clock at 2026-11-07, expects "novembre 2026", then "ottobre 2026" after ‹, and the requests `2026-11`, `2026-10`.
- **Test**: none: the fix added or changed no test
- **Prevent recurrence**: the browser test above. **Assumed** (not in the ticket or commit): build "yyyy-MM" / "yyyy-MM-dd" strings only through the helpers in `dates.ts`, which already handle the 0-based month in `localIsoDate()`.
- **Related**: BIL-15 (the Report incassi page and `monthOf()`, linked on the ticket), BIL-6 (another date bug in the same `dates.ts`, UTC instead of the local day; a different cause but the same family of off-by-one date errors, see [Import addebiti](import-addebiti.md#bil-6-ieri-imports-the-day-before-yesterday)), BIL-16 (other Report incassi bug). Short reference in [Shared (forms, money, layout)](shared-forms-money-layout.md#bil-18-report-incassi-opens-on-the-previous-month).

### BIL-16: Report incassi counts cancelled receipts
- **Type**: bug
- **Resolved**: 2026-10-19 by Roberto Ferri (commit 1623a25)
- **Symptom**: the Report incassi for October showed 3 receipts and 60,49 € of co-pay (Ticket emesso), while the cash register said 37,99 €; one of the receipts had been cancelled (STORNA). Backend, `GET /api/reports/monthly`. Found in testing (label COLLAUDO).
- **Search terms**: `Report incassi`, `/report`, `Ticket emesso`, `Ticket incassato`, `Ricevute`, `STORNATA`, `Stornata`, `STORNA`, `60,49`, `37,99`, `report incassi conta le ricevute stornate`, `totale ticket non torna con la cassa`, `ricevuta stornata nel report`, `report mensile sbagliato`, `monthly report counts cancelled receipts`, `report total does not match the cash register`, `cancelled receipt in the report`, `wrong monthly co-pay total`, `GET /api/reports/monthly`, `ReportController.monthly`
- **Root cause**: `ReportController.monthly()` (introduced in BIL-15, commit 1bf1200) filtered the receipts only by the month they were issued in, so STORNATA receipts were still counted in the number of receipts and summed into total, exempt and co-pay (**confirmed**: commit 1623a25 and the comment by Roberto Ferri on BIL-16: "STORNATA receipts are left out of the report now"). Co-pay collected was not affected, since it already summed PAGATA receipts only (**confirmed** by the code of `monthly()`).
- **Fix**: `monthly()` now also filters out receipts whose status is `Receipt.STORNATA` before counting and summing, so `byStatus` only has EMESSA and PAGATA; the Javadoc says "cancelled (STORNATA) ones do not count". Commit 1623a25, file `backend/src/main/java/com/medibill/report/ReportController.java`; new test `ReportControllerTest.theMonthlyReportLeavesOutCancelledReceipts` (October 2026 test data: RC-2026-00038 paid 22,50 €, RC-2026-00041 issued 15,49 €, RC-2026-00039 cancelled → 2 receipts, co-pay 37,99 €, collected 22,50 €, statuses EMESSA and PAGATA only).
- **How to verify**: run `ReportControllerTest.theMonthlyReportLeavesOutCancelledReceipts`. In the app, cancel an unpaid receipt on `/ricevute` (STORNA), open Report incassi (`/report`) on its month and check that Ricevute and Ticket emesso no longer include it and match the cash register.
- **Test**: `backend/src/test/java/com/medibill/report/ReportControllerTest.java` (`theMonthlyReportLeavesOutCancelledReceipts`)
- **Prevent recurrence**: the regression test above. **Assumed** (not in the ticket or commit): any new figure or report built on receipts should decide explicitly whether STORNATA receipts count.
- **Related**: BIL-15 (the monthly report, linked on the ticket, where the month-only filter was introduced), BIL-14 (a paid receipt can no longer be cancelled, so a STORNATA receipt was never collected; **assumed** related, not stated in either ticket), BIL-18 ([Report incassi opens on the previous month](#bil-18-report-incassi-opens-on-the-previous-month))
