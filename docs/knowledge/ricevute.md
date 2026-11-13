# Ricevute

Receipts for the patient's open charges. From the Addebiti page (EMETTI RICEVUTA) the backend (`POST /api/receipts` with the patient's fiscal code) puts every open charge of the patient on one receipt: a charge is exempt when an exemption of the patient, valid on the day of the service, covers its tariff, and the co-pay ("Ticket") is what is left, capped at `ReceiptService.CAP` (36,15 €) per receipt. The Ricevute page (`/ricevute`) lists the receipts with their lines, amount (Importo), exempt amount (Esente) and co-pay (Ticket); PAGA marks a receipt as paid at the desk and STORNA cancels an unpaid one, which reopens its charges.

**Code paths**: `backend/src/main/java/com/medibill/receipt`, `frontend/src/app/features/receipts`

**Key files**:
- `backend/src/main/java/com/medibill/receipt/ReceiptService.java`: `issue()` (totals, exemptions, co-pay cap `CAP`), `pay()`, `storno()`, the receipt view with its lines
- `backend/src/main/java/com/medibill/receipt/Receipt.java`: the receipt entity (total, exempt, copay, exemption codes, status, paid at)
- `backend/src/main/java/com/medibill/receipt/ReceiptController.java`: `GET /api/receipts?status=`, `GET /api/receipts/{id}`, `POST /api/receipts`, `POST /api/receipts/{id}/pay`, `POST /api/receipts/{id}/storno`
- `backend/src/main/java/com/medibill/receipt/ReceiptRepository.java`, `ReceiptRequest.java`, `ReceiptView.java`: persistence, request and response
- `backend/src/main/resources/db/migration/V4__receipts.sql`: the receipts table
- `backend/src/test/java/com/medibill/receipt/ReceiptServiceTest.java`: receipt totals, exemptions and co-pay cap
- `frontend/src/app/features/receipts/receipts.component.ts`: the Ricevute page (list, lines, PAGA, STORNA)
- `frontend/src/app/features/receipts/receipt-api.service.ts`: HTTP calls to `/api/receipts`

**People who know it**: Matteo Vitale (BIL-7, BIL-8, BIL-12: receipt calculation), Chiara Marchetti (BIL-7, BIL-9: the Ricevute page), Roberto Ferri (BIL-14: cancelling paid receipts)

## Known issues

### BIL-8: Co-pay above 36,15 € with two visits
- **Type**: bug
- **Resolved**: 2026-07-14 by Matteo Vitale (commit e1c60dd)
- **Symptom**: a patient with two visits on the same day (22,50 € each) got a receipt asking 45,00 € of co-pay (Ticket), while the co-pay of a receipt must never be above 36,15 €. Backend, `POST /api/receipts` (EMETTI RICEVUTA); visible in the Ticket column of the Ricevute page (`/ricevute`).
- **Search terms**: `Ricevute`, `/ricevute`, `EMETTI RICEVUTA`, `Ticket`, `36,15`, `45,00`, `tetto ticket`, `ticket superiore a 36,15`, `ticket troppo alto`, `due visite`, `co-pay cap`, `co-pay above cap`, `co-pay too high`, `receipt co-pay wrong`, `two visits on one receipt`, `POST /api/receipts`, `ReceiptService.CAP`
- **Root cause**: `ReceiptService.issue()` applied the cap to each charge (`Math.min(amount, CAP)` per non-exempt line) and then added the lines up, so the receipt's co-pay could exceed 36,15 € as soon as the non-exempt lines together passed it; the cap is per receipt, not per service (**confirmed**: commit e1c60dd and the comment by Matteo Vitale on BIL-8).
- **Fix**: the co-pay is now computed once for the whole receipt: `min(total - exempt, CAP)`, and the per-line `copaySum` is gone; the Javadoc of the class and of `CAP` now say "per receipt". Commit e1c60dd, file `backend/src/main/java/com/medibill/receipt/ReceiptService.java`, new test `ReceiptServiceTest.theCopayOfAReceiptIsCapped` (two visits of 22,50 €: total 45,00 €, co-pay 36,15 €, 2 lines). The same formula was later rewritten in `BigDecimal` by BIL-12 (`total.subtract(exempt).min(CAP)`).
- **How to verify**: run `ReceiptServiceTest.theCopayOfAReceiptIsCapped`. In the app, import a day where one patient has two non-exempt visits totalling more than 36,15 €, issue the receipt (EMETTI RICEVUTA) and check on `/ricevute` that Importo is the full total and Ticket is 36,15 €.
- **Prevent recurrence**: the regression test above. **Assumed** (not in the ticket or commit): receipts issued before the fix keep the wrong co-pay stored on them; the commit changes no data, so an unpaid one would need STORNA and a new receipt to be corrected.
- **Related**: BIL-7 (receipts with co-pay and exemptions, linked on the ticket, where the per-service cap was introduced), BIL-12 (receipt amounts exact to the cent, same calculation)
