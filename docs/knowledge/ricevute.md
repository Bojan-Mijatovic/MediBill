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

### BIL-14: A paid receipt can be cancelled
- **Type**: bug
- **Resolved**: 2026-10-05 by Roberto Ferri (commit 0c6609f)
- **Symptom**: a receipt already paid (status PAGATA) was cancelled (STORNA) by mistake: it became STORNATA, its charges went back to the Addebiti page as open, and the patient got a second receipt for the same services. Backend, `POST /api/receipts/{id}/storno`. Found in testing (label COLLAUDO).
- **Search terms**: `Ricevute`, `/ricevute`, `STORNA`, `storno`, `Stornata`, `STORNATA`, `Pagata`, `PAGATA`, `Addebiti`, `ricevuta pagata stornata`, `storno di una ricevuta pagata`, `addebiti di nuovo aperti`, `seconda ricevuta`, `ricevuta doppia`, `paid receipt cancelled`, `cancel a paid receipt`, `charges reopened after payment`, `patient charged twice`, `duplicate receipt`, `POST /api/receipts/{id}/storno`, `Receipt.storno`, `ConflictException`, `409`, `only an unpaid receipt can be cancelled`
- **Root cause**: `Receipt.storno()` set the status to STORNATA without checking the current status (unlike `pay()`, which already required EMESSA), so `ReceiptService.storno()` accepted a PAGATA receipt and released its charges (`Charge::release`), which could then be put on a new receipt (**confirmed**: commit 0c6609f and the comment by Roberto Ferri on BIL-14: "Receipt.storno() requires EMESSA now (409 otherwise)"). The Ricevute page only shows STORNA for EMESSA receipts (since BIL-7), so the paid receipt was **assumed** to have been cancelled through a direct API call or from a page loaded before the payment; the ticket does not say how.
- **Fix**: `Receipt.storno()` now throws `ConflictException("status: only an unpaid receipt can be cancelled (<id> is <status>)")` unless the receipt is EMESSA, which the API returns as HTTP 409 CONFLICT; the class Javadoc now says "STORNATA (cancelled) while unpaid". Commit 0c6609f, file `backend/src/main/java/com/medibill/receipt/Receipt.java`; the test `ReceiptServiceTest.anUnpaidReceiptCanBeCancelledAPaidOneNot` now also checks that cancelling the paid receipt `RC-2026-00041` throws `ConflictException`. Because the check is on EMESSA, cancelling an already STORNATA receipt is rejected too (it would otherwise release its charges again).
- **How to verify**: run `ReceiptServiceTest.anUnpaidReceiptCanBeCancelledAPaidOneNot`. Against the API, pay a receipt (`POST /api/receipts/{id}/pay`), then call `POST /api/receipts/{id}/storno` and check the answer is 409 with "only an unpaid receipt can be cancelled", the receipt stays PAGATA on `/ricevute`, and its charges do not reappear on Addebiti.
- **Test**: `backend/src/test/java/com/medibill/receipt/ReceiptServiceTest.java`
- **Prevent recurrence**: the regression assertion above. **Assumed** (not in the ticket or commit): the commit changes no data, so receipts paid and then cancelled before the fix (with a second receipt issued for the same charges) need to be found and corrected by hand; every status change of a receipt should check the current status in the entity, as `pay()` and `storno()` now both do.
- **Related**: BIL-7 (receipts with PAGA / STORNA, linked on the ticket, where `storno()` was introduced without the check), BIL-16 ([Report incassi](report-incassi.md#bil-16-report-incassi-counts-cancelled-receipts): the monthly report leaves out STORNATA receipts; a later change in Report incassi, **assumed** related only because it depends on a STORNATA receipt never having been paid, not stated in either ticket)

### BIL-12: Co-pay shown as 3,3899999999999997 €
- **Type**: bug
- **Resolved**: 2026-09-22 by Matteo Vitale (commit 57cdcd0)
- **Symptom**: a patient with three tests of 1,13 € each got a receipt whose co-pay (Ticket) was printed on the receipt PDF as `3,3899999999999997 €` instead of `3,39 €`, and the cash register refused the amount. Backend, `POST /api/receipts` (EMETTI RICEVUTA). Found in testing (label COLLAUDO).
- **Search terms**: `Ricevute`, `/ricevute`, `EMETTI RICEVUTA`, `Ticket`, `3,3899999999999997`, `3.3899999999999997`, `1,13`, `3,39`, `ricevuta PDF`, `cassa rifiuta importo`, `ticket con troppi decimali`, `importo non arrotondato`, `errore di arrotondamento`, `co-pay with many decimals`, `floating point rounding`, `receipt amount not exact`, `cash register refuses amount`, `double`, `BigDecimal`, `POST /api/receipts`, `ReceiptService.issue`
- **Root cause**: `ReceiptService.issue()` added up the charge amounts in `double` (`totalSum += c.getAmount().doubleValue()`, same for the exempt sum) and only then converted back with `BigDecimal.valueOf(...)`, so binary floating-point error leaked into total, exempt amount and co-pay: 1,13 + 1,13 + 1,13 became 3.3899999999999997 (**confirmed**: commit 57cdcd0 and the comment by Matteo Vitale on BIL-12).
- **Fix**: `issue()` now uses `BigDecimal` throughout: `total = total.add(c.getAmount())`, `exempt = exempt.add(c.getAmount())`, and `copay = total.subtract(exempt).min(CAP)` (no more `double` and `Math.min`). Commit 57cdcd0, file `backend/src/main/java/com/medibill/receipt/ReceiptService.java`; new tests in `ReceiptServiceTest`: `amountsAreExactToTheCent` (three tests of 1,13 €: co-pay 3,39 with at most two decimals) and `aDiseaseExemptionCoversItsTariffsOnly` (exemption 013 covers only its tariffs: exempt 10,73 €, co-pay 3,39 €).
- **How to verify**: run `ReceiptServiceTest.amountsAreExactToTheCent`. In the app, issue a receipt (EMETTI RICEVUTA) for a patient with three open charges of 1,13 € and check that the Ticket is exactly 3,39 € in the response, on `/ricevute` and on the receipt PDF.
- **Test**: `backend/src/test/java/com/medibill/receipt/ReceiptServiceTest.java` (`amountsAreExactToTheCent`, `aDiseaseExemptionCoversItsTariffsOnly`)
- **Prevent recurrence**: the regression tests above. **Assumed** (not in the ticket or commit): never convert money to `double`; keep amounts in `BigDecimal` from the charge to the receipt. **Assumed**: the `receipts` columns are `DECIMAL(10,2)` (V4), so the database stored the value rounded and the long value came from the view built in memory at issue time; the commit changes no data.
- **Related**: BIL-7 (receipts with co-pay and exemptions, linked on the ticket, where this calculation was introduced), BIL-8 (same co-pay formula, the per-receipt cap, later rewritten in `BigDecimal` by this fix), BIL-9 (amount format on the Ricevute page, a different cause in the frontend)

### BIL-10: An expired exemption still makes the visit free
The full entry is in [Esenzioni](esenzioni.md#bil-10-an-expired-exemption-still-makes-the-visit-free) (the exemption validity dates were ignored by `ExemptionService.validOn()`; commit e2bf2e7).

### BIL-9: Ricevute shows amounts as 22.5 instead of 22,50 €
- **Type**: bug
- **Resolved**: 2026-07-21 by Chiara Marchetti (commit f453d98)
- **Symptom**: on the Ricevute page (`/ricevute`) the amounts were printed as raw numbers, e.g. `22.5` and `15.49` instead of `22,50 €` and `15,49 €`: the Importo, Esente and Ticket columns of the receipt list, the amount of each receipt line, and the message after PAGA ("… pagata: 22.5"). Frontend only; found in testing (label COLLAUDO).
- **Search terms**: `Ricevute`, `/ricevute`, `22.5`, `15.49`, `22,50 €`, `Importo`, `Esente`, `Ticket`, `PAGA`, `pagata`, `importi senza euro`, `importi senza decimali`, `formato importi errato`, `punto invece della virgola`, `amounts shown as 22.5`, `amount format wrong`, `missing euro sign`, `missing two decimals`, `formatMoney`
- **Root cause**: the template of `receipts.component.ts` interpolated the numbers directly (`{{ r.total }}`, `{{ r.exempt }}`, `{{ r.copay }}`, `{{ l.amount }}`) and the PAGA message used `${done.copay}`, instead of the shared `formatMoney()` (`frontend/src/app/shared/utils/money.ts`, Italian euro format with two decimals) used by the other pages (**confirmed**: commit f453d98 and the comment by Chiara Marchetti on BIL-9).
- **Fix**: the receipt totals, exempt amount, co-pay and line amounts now go through the component's `money()` helper (which calls `formatMoney()`), and the PAGA message uses `formatMoney(done.copay)`. Commit f453d98, file `frontend/src/app/features/receipts/receipts.component.ts`. The backend and the stored amounts are unchanged.
- **How to verify**: open `/ricevute` with a receipt of 22,50 € and check that Importo, Esente, Ticket and the expanded lines show `22,50 €` (comma, two decimals, euro sign), then PAGA an issued receipt and check the message shows the co-pay in the same format.
- **Test**: none: the fix added or changed no test
- **Prevent recurrence**: none mentioned in the ticket or commit. **Assumed**: show every amount on a page through `formatMoney()` (as Addebiti, Report and Tariffario already do), never with a bare `{{ value }}`.
- **Related**: BIL-7 (the Ricevute page was introduced there, linked on the ticket)

### BIL-8: Co-pay above 36,15 € with two visits
- **Type**: bug
- **Resolved**: 2026-07-14 by Matteo Vitale (commit e1c60dd)
- **Symptom**: a patient with two visits on the same day (22,50 € each) got a receipt asking 45,00 € of co-pay (Ticket), while the co-pay of a receipt must never be above 36,15 €. Backend, `POST /api/receipts` (EMETTI RICEVUTA); visible in the Ticket column of the Ricevute page (`/ricevute`).
- **Search terms**: `Ricevute`, `/ricevute`, `EMETTI RICEVUTA`, `Ticket`, `36,15`, `45,00`, `tetto ticket`, `ticket superiore a 36,15`, `ticket troppo alto`, `due visite`, `co-pay cap`, `co-pay above cap`, `co-pay too high`, `receipt co-pay wrong`, `two visits on one receipt`, `POST /api/receipts`, `ReceiptService.CAP`
- **Root cause**: `ReceiptService.issue()` applied the cap to each charge (`Math.min(amount, CAP)` per non-exempt line) and then added the lines up, so the receipt's co-pay could exceed 36,15 € as soon as the non-exempt lines together passed it; the cap is per receipt, not per service (**confirmed**: commit e1c60dd and the comment by Matteo Vitale on BIL-8).
- **Fix**: the co-pay is now computed once for the whole receipt: `min(total - exempt, CAP)`, and the per-line `copaySum` is gone; the Javadoc of the class and of `CAP` now say "per receipt". Commit e1c60dd, file `backend/src/main/java/com/medibill/receipt/ReceiptService.java`, new test `ReceiptServiceTest.theCopayOfAReceiptIsCapped` (two visits of 22,50 €: total 45,00 €, co-pay 36,15 €, 2 lines). The same formula was later rewritten in `BigDecimal` by BIL-12 (`total.subtract(exempt).min(CAP)`).
- **How to verify**: run `ReceiptServiceTest.theCopayOfAReceiptIsCapped`. In the app, import a day where one patient has two non-exempt visits totalling more than 36,15 €, issue the receipt (EMETTI RICEVUTA) and check on `/ricevute` that Importo is the full total and Ticket is 36,15 €.
- **Test**: `backend/src/test/java/com/medibill/receipt/ReceiptServiceTest.java` (`theCopayOfAReceiptIsCapped`)
- **Prevent recurrence**: the regression test above. **Assumed** (not in the ticket or commit): receipts issued before the fix keep the wrong co-pay stored on them; the commit changes no data, so an unpaid one would need STORNA and a new receipt to be corrected.
- **Related**: BIL-7 (receipts with co-pay and exemptions, linked on the ticket, where the per-service cap was introduced), BIL-12 (receipt amounts exact to the cent, same calculation)
