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
- `frontend/src/app/shared/utils/dates.ts` (shared helper): `dayFromToday()`, the default day and the Ieri / Oggi shortcuts, as local calendar days

**People who know it**: Davide Greco (BIL-4, BIL-5: the visit import), Matteo Vitale (BIL-11, BIL-13: the MediLab test import), Chiara Marchetti (BIL-4, BIL-6: the Addebiti page)

## Known issues

### BIL-13: Import fails with error 500 when a test has no tariff
- **Type**: bug
- **Resolved**: 2026-09-29 by Matteo Vitale (commit 35b58e0)
- **Symptom**: the import of a day (25/09) on the Addebiti page (`/addebiti`, IMPORTA, backend `POST /api/charges/import?date=`) failed with "Errore 500" and nothing was imported for that day, not even the MediAgenda visits. Trigger: one test reported in MediLab that day (vitamin D, tariff code `90.99.9`) whose tariff code was not yet in the fee schedule.
- **Search terms**: `Errore 500`, `error 500`, `IMPORTA`, `Addebiti`, `/addebiti`, `Import addebiti`, `POST /api/charges/import`, `MediLab`, `90.99.9`, `vitamina D`, `vitamin D`, `tariffa mancante`, `tariff missing`, `is not in the fee schedule`, `nomenclatore`, `fee schedule`, `NoSuchElementException`, `orElseThrow`, `import non importa niente`, `nessuna visita importata`, `import fails`, `nothing imported`, `new lab test`, `nuovo esame`, `skipped`, `saltati`
- **Root cause**: in `ChargeImportService.importDay` the MediLab test loop looked up the tariff with `tariffs.findById(exam.tariffCode()).orElseThrow()`; a test whose tariff code is not in the fee schedule threw an exception, which ended the whole import with a 500, and because `importDay` is `@Transactional` the visits already charged in the same run were rolled back too (**confirmed**: commit 35b58e0 and the comment by Matteo Vitale on BIL-13; the rollback explanation is **assumed** from the `@Transactional` annotation and matches the ticket's "not even the visits").
- **Fix**: the test loop now uses `tariffs.findById(exam.tariffCode()).filter(Tariff::isActive)`; when no (active) tariff is found, the test is added to the result's `skipped` list as `<requestId>/<testCode>: tariff <code> is not in the fee schedule` and the import continues, the same way visits without a provider tariff were already skipped. The Addebiti page already shows the `skipped` list under the import result. Side effect of the same change: a test whose tariff exists but is inactive is now skipped too, instead of being charged (**confirmed** by the diff). Commit 35b58e0, file `backend/src/main/java/com/medibill/charge/ChargeImportService.java`, new test `ChargeImportServiceTest.aTestWithoutTariffIsSkippedNotFailed`.
- **How to verify**: run `ChargeImportServiceTest` (`aTestWithoutTariffIsSkippedNotFailed`: an order with `GLU` (90.27.1) and `VITD` (90.99.9) imports 1 test and lists one skipped entry containing `90.99.9`). In the app, import a day with a MediLab test whose tariff code is not in the fee schedule: the result shows the other visits and tests imported and the test listed under the skipped entries, no Errore 500.
- **Test**: `backend/src/test/java/com/medibill/charge/ChargeImportServiceTest.java` (`aTestWithoutTariffIsSkippedNotFailed`)
- **Prevent recurrence**: none mentioned in the ticket or commit. **Assumed**: a skipped test is not charged at all, so once its tariff is added to the fee schedule the day must be imported again (the already-imported check of BIL-5 keeps the re-import from duplicating the rest); the billing office should watch the skipped list after each import.
- **Related**: BIL-11 (the MediLab test import that introduced the `orElseThrow`, linked on the ticket), BIL-5 (already-imported check that makes re-importing the day safe)

### BIL-6: "Ieri" imports the day before yesterday
- **Type**: bug
- **Resolved**: 2026-06-22 by Chiara Marchetti (commit 232b9d8)
- **Symptom**: the night operator clicked **Ieri** on the Addebiti page (`/addebiti`) at 00:40 and the import ran for the day before yesterday instead of yesterday, so the wrong day was imported. Frontend only: the Giorno field (and its default value, which is yesterday) got a date one day too early just after midnight; **Oggi** likewise gave yesterday in that window.
- **Search terms**: `Ieri`, `Oggi`, `Giorno`, `IMPORTA`, `Addebiti`, `/addebiti`, `Import addebiti`, `Ieri importa l'altro ieri`, `importato il giorno sbagliato`, `dopo mezzanotte`, `giorno sbagliato`, `yesterday imports the day before yesterday`, `wrong day imported`, `after midnight`, `wrong date`, `toISOString`, `UTC`, `time zone`, `fuso orario`
- **Root cause**: `dayFromToday()` in `frontend/src/app/shared/utils/dates.ts` turned the date into "yyyy-MM-dd" with `Date.toISOString()`, which is UTC: just after midnight in Italy (Europe/Rome, UTC+1/+2) it is still the previous day in UTC, so "today" became yesterday and "Ieri" became the day before yesterday (**confirmed**: commit 232b9d8 and the comment by Chiara Marchetti on BIL-6).
- **Fix**: new helper `localIsoDate(date)` in `frontend/src/app/shared/utils/dates.ts` builds "yyyy-MM-dd" from the local calendar day (`getFullYear` / `getMonth` / `getDate`), and `dayFromToday()` uses it instead of `toISOString()`. Commit 232b9d8, file `frontend/src/app/shared/utils/dates.ts`. No change in `charges.component.ts`: its Ieri / Oggi buttons and default date call `dayFromToday(-1)` / `dayFromToday(0)`. The same helper also gives the Esenzioni page its default "valid from" day and its expired check (`exemptions.component.ts`), which therefore had the same after-midnight shift and are fixed by the same commit (**assumed**: from reading the code; the ticket only reports the Addebiti page).
- **How to verify**: with the browser in the Europe/Rome time zone and the clock between 00:00 and 01:00 (02:00 in summer), open `/addebiti`: Giorno defaults to yesterday's date, **Ieri** sets yesterday and **Oggi** sets today. In code: `localIsoDate(new Date(2026, 5, 22, 0, 40))` returns `2026-06-22`.
- **Test**: none: the fix added or changed no test
- **Prevent recurrence**: the comment added at the top of `dates.ts` states the rule: calendar days are always the local day, never UTC. **Assumed** (not in the ticket or commit): any new code that formats a day should use `localIsoDate()` rather than `toISOString().slice(0, 10)`; no unit test for `dates.ts` was added by the fix.
- **Related**: BIL-4 (the Addebiti page and visit import, linked on the ticket). Shared helper: [Shared (forms, money, layout)](shared-forms-money-layout.md#bil-6-ieri-imports-the-day-before-yesterday).

### BIL-5: Importing a day twice charges its visits twice
- **Type**: bug
- **Resolved**: 2026-06-16 by Davide Greco (commit 64e38f1)
- **Symptom**: the import of a Friday was started twice on the following Monday (the first run seemed stuck), and every visit of that Friday was charged twice: each patient had two identical open charges per visit on the Addebiti page. Backend, `POST /api/charges/import`.
- **Search terms**: `Import addebiti`, `Addebiti`, `/addebiti`, `IMPORTA`, `già presenti`, `POST /api/charges/import`, `addebiti doppi`, `visite addebitate due volte`, `import lanciato due volte`, `duplicate charges`, `visits charged twice`, `import run twice`, `double import`, `import seems stuck`
- **Root cause**: `ChargeImportService.importDay` created a new `VISITA` charge for every MediAgenda booking of the day without checking whether that booking had already been charged, so each run of the same day added all its visits again (**confirmed**: commit 64e38f1 and the comment by Davide Greco on BIL-5).
- **Fix**: before charging a booking, the import checks `charges.existsBySourceAndSourceRef(VISITA, bookingId)` (new method in `ChargeRepository`); a booking already charged is counted in `alreadyImported` ("già presenti" in the result) and not charged again. Commit 64e38f1, files `ChargeImportService.java`, `ChargeRepository.java`, test `ChargeImportServiceTest.importingADayTwiceChargesOnce`. The MediLab test import added later (BIL-11) applies the same check with `LABORATORIO` and `requestId/testCode`.
- **How to verify**: run `ChargeImportServiceTest` (`importingADayTwiceChargesOnce`: the second import of the same day reports 0 visits and 2 already imported). In the app, import the same day twice on `/addebiti`: the second result shows `0 visite, 0 analisi importate · N già presenti` and no new open charges appear.
- **Test**: `backend/src/test/java/com/medibill/charge/ChargeImportServiceTest.java` (`importingADayTwiceChargesOnce`)
- **Prevent recurrence**: none mentioned in the ticket or commit. **Assumed** (from reading the code, not from the ticket): the check is done in code only; `V3__charges.sql` has no unique constraint on `(source, source_ref)`, so two imports of the same day running at the same moment could still both pass the check. A unique index on `(source, source_ref)` would close that gap. Duplicates created before the fix are not removed by it (**assumed**: the commit changes no data).
- **Related**: BIL-4 (the visit import that introduced the behaviour), BIL-11 (MediLab test import, same already-imported check), BIL-13 (import skips tests without a tariff)
