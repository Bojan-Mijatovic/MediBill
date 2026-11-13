# Shared (forms, money, layout)

Frontend building blocks used by several pages: the date helpers (local calendar days as "yyyy-MM-dd", months as "yyyy-MM"), the Italian euro formatting of amounts, the MediAgenda patient picker and its API service, the shared billing models, and the app shell layout (header, side navigation).

**Code paths**: `frontend/src/app/shared`, `frontend/src/app/core/layout` (**assumed**: the layout paths are grouped here by the component name)

**Key files**:
- `frontend/src/app/shared/utils/dates.ts`: `localIsoDate()`, `dayFromToday()`, `monthOf()`, `addMonths()`; calendar days in the browser's time zone, never UTC
- `frontend/src/app/shared/utils/money.ts`: `formatMoney()`, amounts as "22,50 €"
- `frontend/src/app/shared/components/patient-picker/patient-picker.component.ts`: the MediAgenda patient picker
- `frontend/src/app/shared/services/mediagenda-api.service.ts`: HTTP calls to MediAgenda (patients)
- `frontend/src/app/shared/models/bill.models.ts`: shared frontend models
- `frontend/src/app/core/layout/header.component.ts`, `frontend/src/app/core/layout/sidenav.component.ts`: app shell

**People who know it**: Chiara Marchetti (BIL-2, BIL-3, BIL-6, BIL-15, BIL-17, BIL-18)

## Known issues

### BIL-18: Report incassi opens on the previous month
`monthOf()` in `dates.ts` used `Date.getMonth()`, which counts from 0, so in November it returned "2026-10" and Report incassi opened on October; fixed in commit 0ca5391 (`getMonth() + 1`). The full entry is in [Report incassi](report-incassi.md#bil-18-report-incassi-opens-on-the-previous-month).

### BIL-17: Exemption saved for the previously picked patient
`PatientPickerComponent.onInput()` did not forget the picked patient when the text was edited, so the Esenzioni page saved the exemption for the old patient; fixed in commit e1462f9 (emits `picked(null)` on edit), the same fix MediLab made in LAB-19. The full entry is in [Esenzioni](esenzioni.md#bil-17-exemption-saved-for-the-previously-picked-patient).

### BIL-6: "Ieri" imports the day before yesterday
`dayFromToday()` used `Date.toISOString()` (UTC), so just after midnight it returned the previous day; fixed in commit 232b9d8 with the new `localIsoDate()`. The full entry is in [Import addebiti](import-addebiti.md#bil-6-ieri-imports-the-day-before-yesterday).
