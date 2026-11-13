# Import addebiti

The daily import of the services to charge ("addebiti"). On the Addebiti page (`/addebiti`) the billing office picks a day (Giorno, with the Ieri / Oggi shortcuts) and clicks IMPORTA; the backend (`POST /api/charges/import?date=YYYY-MM-DD`) reads the MediAgenda bookings with their appointment on that day and charges each visit at the tariff of its provider (resource code), then charges each test reported that day in MediLab at its tariff code. Every charge records its source (`VISITA` or `LABORATORIO`) and source reference (booking id, or request id/test code); the result reports the new visits and tests, the ones already present ("già presenti") and the skipped ones. The page also lists the open charges by patient.

**Code paths**: `backend/src/main/java/com/medibill/charge`, `frontend/src/app/features/charges`

**Key files**:
- `backend/src/main/java/com/medibill/charge/ChargeImportService.java`: `importDay(day)`, the import of the visits (MediAgenda) and tests (MediLab) of a day
- `backend/src/main/java/com/medibill/charge/ChargeRepository.java`: charge queries, including `existsBySourceAndSourceRef` (already-imported check)
- `backend/src/main/java/com/medibill/charge/Charge.java`: the charge entity (source, sourceRef, service date, patient, tariff, amount, status)
- `backend/src/main/java/com/medibill/charge/ChargeController.java`: `GET /api/charges?status=`, `POST /api/charges/import?date=`
- `backend/src/main/java/com/medibill/charge/ImportResult.java`: what an import did (visits, tests, alreadyImported, skipped)
- `backend/src/main/resources/db/migration/V3__charges.sql`: the `charges` table
- `frontend/src/app/features/charges/charges.component.ts`: the Addebiti page (day picker, IMPORTA, import result, open charges by patient)
- `frontend/src/app/features/charges/charge-api.service.ts`: HTTP calls to `/api/charges`

**People who know it**: Davide Greco (BIL-4, BIL-5: the visit import), Matteo Vitale (BIL-11, BIL-13: the MediLab test import), Chiara Marchetti (BIL-4: the Addebiti page)

## Known issues

### BIL-5: Importing a day twice charges its visits twice
- **Type**: bug
- **Resolved**: 2026-06-16 by Davide Greco (commit 64e38f1)
- **Symptom**: the import of a Friday was started twice on the following Monday (the first run seemed stuck), and every visit of that Friday was charged twice: each patient had two identical open charges per visit on the Addebiti page. Backend, `POST /api/charges/import`.
- **Search terms**: `Import addebiti`, `Addebiti`, `/addebiti`, `IMPORTA`, `già presenti`, `POST /api/charges/import`, `addebiti doppi`, `visite addebitate due volte`, `import lanciato due volte`, `duplicate charges`, `visits charged twice`, `import run twice`, `double import`, `import seems stuck`
- **Root cause**: `ChargeImportService.importDay` created a new `VISITA` charge for every MediAgenda booking of the day without checking whether that booking had already been charged, so each run of the same day added all its visits again (**confirmed**: commit 64e38f1 and the comment by Davide Greco on BIL-5).
- **Fix**: before charging a booking, the import checks `charges.existsBySourceAndSourceRef(VISITA, bookingId)` (new method in `ChargeRepository`); a booking already charged is counted in `alreadyImported` ("già presenti" in the result) and not charged again. Commit 64e38f1, files `ChargeImportService.java`, `ChargeRepository.java`, test `ChargeImportServiceTest.importingADayTwiceChargesOnce`. The MediLab test import added later (BIL-11) applies the same check with `LABORATORIO` and `requestId/testCode`.
- **How to verify**: run `ChargeImportServiceTest` (`importingADayTwiceChargesOnce`: the second import of the same day reports 0 visits and 2 already imported). In the app, import the same day twice on `/addebiti`: the second result shows `0 visite, 0 analisi importate · N già presenti` and no new open charges appear.
- **Prevent recurrence**: none mentioned in the ticket or commit. **Assumed** (from reading the code, not from the ticket): the check is done in code only; `V3__charges.sql` has no unique constraint on `(source, source_ref)`, so two imports of the same day running at the same moment could still both pass the check. A unique index on `(source, source_ref)` would close that gap. Duplicates created before the fix are not removed by it (**assumed**: the commit changes no data).
- **Related**: BIL-4 (the visit import that introduced the behaviour), BIL-11 (MediLab test import, same already-imported check), BIL-13 (import skips tests without a tariff)
