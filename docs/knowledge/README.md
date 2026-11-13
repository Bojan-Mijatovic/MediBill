# Knowledge base

Known problems of this application, their root causes and their fixes, one file per component. Each resolved ticket is recorded under "Known issues" in the file of the component it touched, with the search terms someone will use when the problem happens again. Check here before analysing a new ticket.

## Components

| Component | Description |
|---|---|
| [Esenzioni](esenzioni.md) | Co-pay exemptions of the patients (codes, validity dates), the Esenzioni page, and which exemptions a receipt applies |
| [Import addebiti](import-addebiti.md) | Daily import of the services to charge (MediAgenda visits, MediLab tests) and the Addebiti page |
| [Report incassi](report-incassi.md) | Monthly report of the receipts and the co-pay issued and collected, and the Report incassi page |
| [Ricevute](ricevute.md) | Receipts of the patient's open charges: exemptions, co-pay (Ticket) cap, PAGA / STORNA, and the Ricevute page |
| [Shared (forms, money, layout)](shared-forms-money-layout.md) | Frontend helpers shared by the pages: dates, money formatting, patient picker, app layout |

## Documented tickets

- BIL-18: Report incassi opens on the previous month ([Report incassi](report-incassi.md#bil-18-report-incassi-opens-on-the-previous-month), 2026-11-02)
- BIL-17: Exemption saved for the previously picked patient ([Esenzioni](esenzioni.md#bil-17-exemption-saved-for-the-previously-picked-patient), 2026-10-26)
- BIL-16: Report incassi counts cancelled receipts ([Report incassi](report-incassi.md#bil-16-report-incassi-counts-cancelled-receipts), 2026-10-19)
- BIL-14: A paid receipt can be cancelled ([Ricevute](ricevute.md#bil-14-a-paid-receipt-can-be-cancelled), 2026-10-05)
- BIL-13: Import fails with error 500 when a test has no tariff ([Import addebiti](import-addebiti.md#bil-13-import-fails-with-error-500-when-a-test-has-no-tariff), 2026-09-29)
- BIL-12: Co-pay shown as 3,3899999999999997 € ([Ricevute](ricevute.md#bil-12-co-pay-shown-as-33899999999999997-), 2026-09-22)
- BIL-10: An expired exemption still makes the visit free ([Esenzioni](esenzioni.md#bil-10-an-expired-exemption-still-makes-the-visit-free), 2026-08-24)
- BIL-9: Ricevute shows amounts as 22.5 instead of 22,50 € ([Ricevute](ricevute.md#bil-9-ricevute-shows-amounts-as-225-instead-of-2250-), 2026-07-21)
- BIL-8: Co-pay above 36,15 € with two visits ([Ricevute](ricevute.md#bil-8-co-pay-above-3615--with-two-visits), 2026-07-14)
- BIL-6: "Ieri" imports the day before yesterday ([Import addebiti](import-addebiti.md#bil-6-ieri-imports-the-day-before-yesterday), 2026-06-22)
- BIL-5: Importing a day twice charges its visits twice ([Import addebiti](import-addebiti.md#bil-5-importing-a-day-twice-charges-its-visits-twice), 2026-06-16)
