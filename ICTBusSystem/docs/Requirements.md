# Requirements: Group 4 accounting module

Source of each requirement: **A** = lecturer's assignment (Problem 6), **C** = confirmed fact, **P** = proposed policy (our recommendation to the university), **T** = technical decision of the team.

## Functional requirements

| ID | Requirement | Source | Priority |
|---|---|---|---|
| FR-01 | Record a payment with student identifier, amount, bank date, payment period (via its subscription), status, method and transaction reference | A | High |
| FR-02 | Keep incoming transactions separate from subscriptions. One subscription can receive several transactions | P | High |
| FR-03 | A payment starts as PENDING_VERIFICATION and is revenue only after an authorized officer verifies it | A, P | High |
| FR-04 | Support REJECTED and REVERSED. Never delete a transaction | P | High |
| FR-05 | Refuse duplicate bank references (case-insensitive). Warn on same student, amount and date | A | High |
| FR-06 | Associate a receipt file with a transaction. Store a relative path only | A | High |
| FR-07 | Support partial payments. Status PARTIAL, outstanding balance shown, no access | A, P | High |
| FR-08 | Calculate the amount due from months bought and the monthly rate applied at creation | C | High |
| FR-09 | Individual rolling subscription with start included and expiration excluded, using calendar months | P | High |
| FR-10 | Activate only when fully paid by verified money and authorized. Default start is the verification date, never earlier | P | High |
| FR-11 | Early renewal continues the current subscription. Renewal after expiry starts on the new date with no arrears | P | High |
| FR-12 | Compute subscription payment status (PENDING, PARTIAL, PAID, FAILED) from transactions | A | High |
| FR-13 | Compute access status (NOT_ACTIVE, SCHEDULED, ACTIVE, EXPIRED, SUSPENDED) from dates | P | High |
| FR-14 | Suspend an activated subscription whose payment is reversed. Reinstate only when fully paid again | P | Medium |
| FR-15 | Show a student's payment history and subscription validity with outstanding balance | A | High |
| FR-16 | Report confirmed revenue by month, semester and academic year, from transactions only | A | High |
| FR-17 | Report pending, rejected and reversed amounts separately from revenue | A, P | High |
| FR-18 | Report outstanding balances and list pending and partially paid subscriptions | A | Medium |
| FR-19 | List subscriptions covering a period (service view, based on validity dates) | P | Low |
| FR-20 | Offer Group 5 one interface that returns confirmed revenue for a date range | A, T | High |
| FR-21 | Write every financial action to an append-only audit log with operator and time | A | High |
| FR-22 | Console menu with validated input. No crash on invalid dates, empty matricules, negative amounts, bad references or bad menu choices | T | High |
| FR-23 | Load clearly labelled demonstration data on request | T | Low |
| FR-24 | No subscription starts before the first day the bus runs (setting `service.start.date`, 2 November 2026 for Fall 2026) | C | High |
| FR-25 | Semester reports for Fall (October to January) and Spring (February to May). The academic-year report adds Summer (June to September) | C | High |

## Non-functional requirements

| ID | Requirement |
|---|---|
| NFR-01 | Money uses `BigDecimal`, whole XAF. No `double` or `float` for money |
| NFR-02 | Dates use `LocalDate`. Date input is strict (31/02/2026 is refused) |
| NFR-03 | Data survives restarting the program. Saves go through a temporary file then a move |
| NFR-04 | Storage sits behind repository interfaces so a database can replace CSV |
| NFR-05 | Business rules live in services, not in the console, so a graphical interface can reuse them |
| NFR-06 | Builds and runs on Linux and Windows. No personal paths, no OS-specific commands, `Path` and `Files` only |
| NFR-07 | One Maven project, one entry point `com.ict.bus.app.Main`, one namespace `com.ict.bus` |
| NFR-08 | Sensitive data (bank account number, receipts, real records) stays out of source code and Git |
| NFR-09 | Public classes and important methods have JavaDoc. `mvn javadoc:javadoc` generates HTML |
| NFR-10 | Automated tests for payments, accounting, subscriptions, persistence, integration and the console |

## Rules that are our proposed policy

The rolling monthly subscription, the default activation date, the early-renewal and no-arrears rules, the suspension after a reversal and the rule that partial money gives no access are **proposed policy**. They are our recommendation and would be presented to the university for approval.

## Not in the scope of Group 4

Expenses, fuel, maintenance, staff earnings and the combined net balance (Group 5). Bank connection or automatic verification. A student registration platform. Revenue estimated from seats or occupancy.
