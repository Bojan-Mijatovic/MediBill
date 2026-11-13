# Report incassi

Monthly report of the receipts and of the co-pay ("Ticket") collected. The backend (`GET /api/reports/monthly?month=yyyy-MM`) takes the receipts issued in the month, leaves out the cancelled (STORNATA) ones, and returns their count, the total at tariff price, the exempt part, the co-pay issued, the co-pay collected (receipts PAGATA only) and a count per status. The Report incassi page (`/report`, in the side menu) shows these figures for one month, with ‹ / › to move between months.

**Code paths**: `backend/src/main/java/com/medibill/report`, `frontend/src/app/features/reports`

**Key files**:
- `backend/src/main/java/com/medibill/report/ReportController.java`: `GET /api/reports/monthly`, which filters the receipts by month and status and sums them
- `backend/src/main/java/com/medibill/report/MonthlyReport.java`: the response (month, receipts, total, exempt, copay, collected, byStatus)
- `backend/src/test/java/com/medibill/report/ReportControllerTest.java`: the October report without the cancelled receipt
- `frontend/src/app/features/reports/report.component.ts`: the Report incassi page (Ricevute, Importo a tariffa, Esente, Ticket emesso, Ticket incassato)

**People who know it**: Roberto Ferri (BIL-15, BIL-16: the monthly report backend), Chiara Marchetti (BIL-15: the Report incassi page)

## Known issues

### BIL-16: Report incassi counts cancelled receipts
- **Type**: bug
- **Resolved**: 2026-10-19 by Roberto Ferri (commit 1623a25)
- **Symptom**: the Report incassi for October showed 3 receipts and 60,49 € of co-pay (Ticket emesso), while the cash register said 37,99 €; one of the receipts had been cancelled (STORNA). Backend, `GET /api/reports/monthly`. Found in testing (label COLLAUDO).
- **Search terms**: `Report incassi`, `/report`, `Ticket emesso`, `Ticket incassato`, `Ricevute`, `STORNATA`, `Stornata`, `STORNA`, `60,49`, `37,99`, `report incassi conta le ricevute stornate`, `totale ticket non torna con la cassa`, `ricevuta stornata nel report`, `report mensile sbagliato`, `monthly report counts cancelled receipts`, `report total does not match the cash register`, `cancelled receipt in the report`, `wrong monthly co-pay total`, `GET /api/reports/monthly`, `ReportController.monthly`
- **Root cause**: `ReportController.monthly()` (introduced in BIL-15, commit 1bf1200) filtered the receipts only by the month they were issued in, so STORNATA receipts were still counted in the number of receipts and summed into total, exempt and co-pay (**confirmed**: commit 1623a25 and the comment by Roberto Ferri on BIL-16: "STORNATA receipts are left out of the report now"). Co-pay collected was not affected, since it already summed PAGATA receipts only (**confirmed** by the code of `monthly()`).
- **Fix**: `monthly()` now also filters out receipts whose status is `Receipt.STORNATA` before counting and summing, so `byStatus` only has EMESSA and PAGATA; the Javadoc says "cancelled (STORNATA) ones do not count". Commit 1623a25, file `backend/src/main/java/com/medibill/report/ReportController.java`; new test `ReportControllerTest.theMonthlyReportLeavesOutCancelledReceipts` (October 2026 test data: RC-2026-00038 paid 22,50 €, RC-2026-00041 issued 15,49 €, RC-2026-00039 cancelled → 2 receipts, co-pay 37,99 €, collected 22,50 €, statuses EMESSA and PAGATA only).
- **How to verify**: run `ReportControllerTest.theMonthlyReportLeavesOutCancelledReceipts`. In the app, cancel an unpaid receipt on `/ricevute` (STORNA), open Report incassi (`/report`) on its month and check that Ricevute and Ticket emesso no longer include it and match the cash register.
- **Prevent recurrence**: the regression test above. **Assumed** (not in the ticket or commit): any new figure or report built on receipts should decide explicitly whether STORNATA receipts count.
- **Related**: BIL-15 (the monthly report, linked on the ticket, where the month-only filter was introduced), BIL-14 (a paid receipt can no longer be cancelled, so a STORNATA receipt was never collected; **assumed** related, not stated in either ticket), BIL-18 (Report incassi opens on the current month)
