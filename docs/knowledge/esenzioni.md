# Esenzioni

Co-pay exemptions ("esenzioni ticket") of the MediAgenda patients. The billing office registers an exemption on the Esenzioni page (`/esenzioni`): the patient (picked from the MediAgenda registry), the exemption code (`ExemptionType`: total exemptions such as E01, E02, 048, or disease exemptions such as 013 and 031 that cover only some tariff codes) and its validity (Valida dal / Valida al, both days included). When a receipt is issued, `ReceiptService` asks `ExemptionService.validOn(fiscalCode, serviceDate)` for the exemptions valid on the day of each service and makes the charge exempt when one of them covers its tariff.

**Code paths**: `backend/src/main/java/com/medibill/exemption`, `frontend/src/app/features/exemptions`

**Key files**:
- `backend/src/main/java/com/medibill/exemption/ExemptionService.java`: `register()` (checks the patient and the dates), `list()`, `validOn()` (the exemptions of a patient valid on a given day, used by the receipts)
- `backend/src/main/java/com/medibill/exemption/Exemption.java`: the exemption entity, `validOn(day)` (validity dates, both included) and `covers(tariffCode)`
- `backend/src/main/java/com/medibill/exemption/ExemptionType.java`: the exemption codes the office can register and the tariff codes a disease exemption covers
- `backend/src/main/java/com/medibill/exemption/ExemptionController.java`: `GET /api/exemptions`, `GET /api/exemptions/types`, `POST /api/exemptions`
- `backend/src/main/java/com/medibill/exemption/ExemptionRepository.java`, `ExemptionRequest.java`: persistence and request
- `backend/src/main/resources/db/migration/V2__exemptions.sql`: the exemptions table
- `frontend/src/app/features/exemptions/exemptions.component.ts`: the Esenzioni page (form, list with the "scaduta" chip for expired exemptions)
- `frontend/src/app/features/exemptions/exemption-api.service.ts`: HTTP calls to `/api/exemptions`

**People who know it**: Roberto Ferri (BIL-3, BIL-10: exemptions backend), Chiara Marchetti (BIL-3: the Esenzioni page; BIL-17: the patient picker)

## Known issues

### BIL-17: Exemption saved for the previously picked patient
- **Type**: bug
- **Resolved**: 2026-10-26 by Chiara Marchetti (commit e1462f9)
- **Symptom**: on the Esenzioni page (`/esenzioni`) the user picked a patient by mistake in the Paziente field, then typed another patient's last name over it and pressed SALVA without picking from the suggestions again: the exemption was registered (`POST /api/exemptions`) for the first, wrongly picked patient. Frontend.
- **Search terms**: `esenzione salvata sul paziente sbagliato`, `esenzione registrata per un altro paziente`, `paziente sbagliato`, `Paziente`, `Cognome o codice fiscale (MediAgenda)`, `SALVA`, `Esenzione registrata per`, `Esenzioni`, `/esenzioni`, `exemption saved for the wrong patient`, `previously picked patient`, `patient picker keeps old patient`, `edited patient field ignored`, `app-patient-picker`, `PatientPickerComponent`, `onInput`, `POST /api/exemptions`
- **Root cause**: the shared `PatientPickerComponent` emitted `picked` only when a suggestion was chosen; editing or clearing the text afterwards changed the field but never told the page, so `ExemptionsComponent.patient` kept the old patient, SALVA stayed enabled and `save()` sent the old patient's id (**confirmed**: commit e1462f9 and the comment by Chiara Marchetti on BIL-17). The picker had been copied from MediLab (BIL-3, commit 00cf296) before MediLab fixed the same bug in LAB-19.
- **Fix**: `PatientPickerComponent.onInput()` now clears the chosen patient and emits `picked(null)` as soon as the text is edited after a pick, so the page drops the patient (the "patient-picked" line disappears and SALVA is disabled until a patient is picked again). Commit e1462f9, file `frontend/src/app/shared/components/patient-picker/patient-picker.component.ts`.
- **How to verify**: on `/esenzioni` pick a patient, then type another name in the Paziente field without picking a suggestion: the picked patient line under the field must disappear and SALVA must be disabled; pick the second patient, save, and check the list shows the exemption for the second patient.
- **Test**: none: the fix added or changed no test
- **Prevent recurrence**: none mentioned in the ticket or commit. **Assumed** (not in the ticket or commit): exemptions saved on the wrong patient before the fix stay in the list and are not corrected by the commit; they need to be checked and fixed by hand. The commit adds no test; an e2e test with `pickPatient()` that edits the field after a pick would cover it.
- **Related**: LAB-19 (same bug in MediLab's patient picker, linked on the ticket), BIL-3 (Esenzioni page, where the picker was copied); the picker is documented in [Shared (forms, money, layout)](shared-forms-money-layout.md#bil-17-exemption-saved-for-the-previously-picked-patient)

### BIL-10: An expired exemption still makes the visit free
- **Type**: bug
- **Resolved**: 2026-08-24 by Roberto Ferri (commit e2bf2e7)
- **Symptom**: a patient whose E02 exemption ended on 30/06 was still charged 0 € for a visit in August: the receipt (EMETTI RICEVUTA, `POST /api/receipts`) treated the visit as exempt, so on the Ricevute page (`/ricevute`) the Esente column held the whole amount and Ticket was 0. Backend; found in testing (label COLLAUDO).
- **Search terms**: `esenzione scaduta`, `esenzione non più valida`, `scaduta`, `visita gratuita`, `ticket 0 €`, `Esente`, `Ticket`, `E02`, `Valida al`, `Esenzioni`, `/esenzioni`, `Ricevute`, `/ricevute`, `EMETTI RICEVUTA`, `expired exemption still applied`, `exemption validity ignored`, `visit free after exemption ended`, `co-pay is zero`, `ExemptionService.validOn`, `POST /api/receipts`
- **Root cause**: `ExemptionService.validOn(fiscalCode, day)` ignored `day` and returned every exemption of the patient (`findByFiscalCodeIgnoreCase`), so `ReceiptService` applied exemptions whose validity dates did not include the day of the service (**confirmed**: commit e2bf2e7 and the comment by Roberto Ferri on BIL-10). The method had this body since it was written for BIL-3 (cf5f3df), the only other commit on the file.
- **Fix**: `validOn()` now filters the patient's exemptions with `Exemption.validOn(day)` (validity dates, both days included), where `day` is the day of the service, not the day of the receipt. Commit e2bf2e7, file `backend/src/main/java/com/medibill/exemption/ExemptionService.java`, new test `ReceiptServiceTest.anExpiredExemptionDoesNotApply` (an E02 exemption that ended on 2026-06-30 and a visit on 2026-11-06: exempt 0, no exemption codes, co-pay above 0).
- **How to verify**: run `ReceiptServiceTest.anExpiredExemptionDoesNotApply`. In the app, register on `/esenzioni` an exemption whose Valida al is before a visit's date, import that day, issue the receipt (EMETTI RICEVUTA) and check on `/ricevute` that Esente is 0 and Ticket is charged; a visit inside the validity period must still be exempt.
- **Test**: `backend/src/test/java/com/medibill/receipt/ReceiptServiceTest.java` (`anExpiredExemptionDoesNotApply`)
- **Prevent recurrence**: the regression test above. **Assumed** (not in the ticket or commit): receipts issued before the fix keep the wrong exempt amount stored on them; the commit changes no data, so an unpaid one would need STORNA and a new receipt to be corrected.
- **Related**: BIL-3 (co-pay exemptions, linked on the ticket, where `validOn()` was introduced); the symptom shows on receipts, see [Ricevute](ricevute.md#bil-10-an-expired-exemption-still-makes-the-visit-free)
