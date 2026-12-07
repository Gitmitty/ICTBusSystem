# ICT University Bus Service: Student Payments and Revenue

**Problem 6: Accounting (Comptabilité), Group 4 report**
Java Capstone Project, ICT University, Yaoundé, Cameroon
CA presentation: Monday, December 7, 2026

> How to read the labels used in this report.
> **[Assignment]** comes from the lecturer's Problem 6 sheet.
> **[Confirmed]** is information we confirmed ourselves.
> **[Proposed policy]** is a rule our group chose for the first implementation. It is a recommendation to the university, not an existing university rule.

---

## 1. Project title and institutional context

The project is the **Bus Management System of ICT University**, and this report covers the accounting module that Group 4 builds for Problem 6.

ICT University provides a student bus service. The service uses an external operator, Epic Rides & Tours. The bus is a Yutong touring coach of about 12 metres with roughly 50 to 55 seats (commonly 51 or 53) in a 2x2 arrangement. These bus details give context only. They are not used anywhere in our calculations: revenue is never estimated from seats or occupancy.

Students pay the bus fee by a bank payment into a CCA Bank account named THE ICT UNIVERSITY SCOLARITE, which the university's own document marks as "bus fee only". Our information comes from the university website, the student portal, the university's bank-information document and a real student deposit slip.

## 2. Problem 6: Accounting (Comptabilité)

Reproduced from the lecturer's assignment sheet:

**Assigned groups:** Groups 4 and 5

**Objective:** Create the module for managing and reporting the actual finances of the university bus service.

| Group responsibility | What the group must do |
|---|---|
| Group 4 - Student payments and revenue | Investigate the actual transportation fees and payment process. Build records for payments made by real bus-service users, including the student identifier, amount, date, payment period and payment status. Calculate revenue from recorded transactions, not estimated amounts. |
| Group 5 - Expenses, staff-related costs and financial reports | Collect authorized records of actual operating expenses, such as fuel, maintenance and other transport costs. Where the university authorizes access, record relevant staff remuneration/earnings. Build summaries by month, semester and academic year, and retain the underlying transactions for audit. |

**Real information to collect:** Actual fee amounts, payment records, dates, receipts or references, fuel and maintenance expenses, other documented costs and authorized staff-related financial information.

**Expected result:** An accounting module that can show actual income, expenses and balances, with reports by month, semester and year. Do not infer or invent staff earnings.

## 3. Objective

Build the Group 4 half of the accounting module: a working Java program that records real student payments, checks them, turns them into subscriptions with a clear validity period, and reports confirmed revenue by month, semester and academic year. The central principle is simple: **every franc counted as revenue must match a real, verified transaction, and every subscription must have a traceable financial basis.**

## 4. Group task division

| Group | Owns | Does not touch |
|---|---|---|
| Group 4 (this report) | Payment records, receipts, verification, subscriptions, outstanding balances, revenue and revenue reports | Expense data, staff costs, expense reports |
| Group 5 | Expenses, authorized staff-related costs, summaries of expenses, the combined financial report | Group 4's storage and payment classes |

The two modules meet at one interface, `RevenueProvider`, described in section 17 and in `Integration_Contract.md`.

## 5. Group 4 responsibilities

Our package supports: student payment registration, payment method, transaction reference, receipt association, payment verification, partial payments, duplicate detection, subscription cost calculation, individual monthly subscription periods, renewals, outstanding balances, student payment history, actual revenue, and monthly, semester and academic-year revenue reports.

The student matricule is only a supporting identifier. We did not build a student registration platform and we did not invent a university student database. The team's shared project already has `Student` and `StudentRegister` classes (package `com.ict.bus.model`). Our module uses a small `StudentReference` and a `StudentDirectory` interface, so those classes can be connected through one adapter without copying student data.

## 6. Real information collected

| Information | Value or finding | Status |
|---|---|---|
| Lecturer's assignment | Problem 6 text reproduced in section 2 | [Assignment] |
| Current official monthly bus fee | **20,000 XAF per student per month** | [Confirmed] |
| Payment destination | CCA Bank, Cameroon, account name THE ICT UNIVERSITY SCOLARITE, marked "bus fee only" in the university's document. The account number is in that document and is deliberately **not** reproduced in this report or in the code. | Institutional document |
| Real payment evidence | A real student receipt, described in section 10 | Observed document |
| Bus operator | Epic Rides & Tours (external operator) | Institutional context |
| Academic calendar | Fall starts in mid-October (sometimes a little later) and ends at the end of January. A short break follows, then the marking and publication of exam results. Spring runs from mid-February to May. Summer runs from June to the end of September. Each semester lasts about four months. | [Confirmed] |
| Bus availability | In Fall 2026 the bus only became available on **2 November 2026**. The bus mainly serves Fall and Spring. Summer service is unlikely because very few students attend, so the prototype works on Fall and Spring. | [Confirmed] |
| Who verifies payments | The prototype records the name of the person who performs the verification (the finance officer role). User accounts and staff roles are left for the final application. | Design decision |
| Expense figures, staff earnings | None collected. Out of scope for Group 4, and never invented. | Group 5 |

We did not conduct or record any interview. No financial record in this report is invented. All sample data used in tests and in the demonstration is labelled DEMO.

## 7. Official monthly bus fee

The fee is **20,000 XAF per month**. Expected amounts due for several months:

| Months bought | Amount due |
|---|---|
| 1 | 20,000 XAF |
| 2 | 40,000 XAF |
| 3 | 60,000 XAF |
| 4 | 80,000 XAF |

These are amounts **due**, not revenue. Revenue exists only when money is received and verified.

Implementation: the fee is a setting in `data/config.properties` (`monthly.fee`) read through `BusConfig`. Each subscription stores the monthly rate that applied on the day it was created, so a future tariff change cannot alter past records (covered by a test). A student is never required to pay for a whole semester. A student who starts in the last month of the semester buys one month and owes nothing for earlier months.

## 8. Payment process

1. The student pays into the university's bus-fee account. The evidence we examined is a cash deposit slip; a bank transfer is the other expected channel.
2. The student gives the receipt to the bus-fee office.
3. An operator records the transaction in the program: student matricule, subscription, amount, bank date, method, bank reference and, optionally, the receipt file. The record starts as **PENDING_VERIFICATION**.
4. The finance officer checks the transaction against official bank information and marks it **VERIFIED**, or **REJECTED**. A verified transaction found invalid later can be **REVERSED**.
5. When verified money covers the whole subscription, the officer **activates** it. Only then does the student have access.

Four dates are kept apart and never mixed: the bank payment date, the verification date, the activation date and the expiration date.

The program does not connect to CCA Bank and does not check transfers automatically. A receipt is not proof of payment. Step 4 is a human action.

## 9. Rolling subscription business rules

**[Proposed policy]** The lecturer's sheet does not define these rules. They are our recommended implementation and would need the university's approval to become official.

| Rule | Behaviour |
|---|---|
| Individual start | Each student has their own start date. There is no fixed semester block. |
| Start date included, expiration date excluded | Activation on 2 November with one month expires on 2 December. Access runs from 2 November through 1 December. |
| Calendar months, not 30 days | Computed with Java `LocalDate.plusMonths`. Month ends and leap years are handled (tested). |
| Default activation date | The day the last needed payment was verified. Never the bank transfer date. |
| Service start | The bus ran from 2 November 2026, so no subscription starts earlier. A payment verified before that day starts on 2 November. The date is the setting `service.start.date` and is updated each semester. |
| Scheduled activation | An officer may choose a later start date. Earlier than the verification date is refused. |
| Early renewal | A renewal bought before the current subscription ends starts when it ends. No paid day is lost. |
| Renewal after expiry | Starts on the newly approved activation date. The gap is not charged. No semester arrears. |
| Several months | Expiration is computed from the starting date and the total months. |
| Month-end continuity | Successive back-to-back renewals are all computed from the first start date (the "anchor"). Starting 31 January: one month ends 28 February, but two months end 31 March, not 28 March. |
| Access needs three things | Full amount verified, authorized activation recorded. A receipt photograph alone gives nothing. |
| No automatic provisional access | If the university allows temporary access later, it must be a separate authorized exception. |

Worked examples (all produced by tests):

| Case | Result |
|---|---|
| Activation 2 Nov, 1 month | 2 Nov to 2 Dec (excluded) |
| Activation 18 Nov, 1 month | 18 Nov to 18 Dec |
| Activation 15 Dec, 1 month | 15 Dec to 15 Jan |
| Activation 2 Nov, 2 months | 2 Nov to 2 Jan |
| Transfer 1 Nov, verified 3 Nov | Default activation 3 Nov, expires 3 Dec |
| Existing 2 Nov to 2 Dec, renewal paid 25 Nov | New period 2 Dec to 2 Jan |
| Existing 2 Nov to 2 Dec, renewal paid 20 Dec | New period 20 Dec to 20 Jan |

Practical note: a subscription is activated only when its **whole** amount is verified. To pay in instalments over time, record a one-month subscription per month. The rolling chain keeps the dates continuous.

## 10. Receipt management and financial verification

**The receipt we examined.** It is a CCA Bank cash deposit slip ("Bordereau de versement especes"). It shows the beneficiary account holder, the depositor's name, telephone and identity document, the deposit date, a purpose written as "bus fee", the banknote breakdown, the total in figures and in words, a source-of-funds section, the depositor's signature and bank stamps. The total on this slip is 40,000 XAF. The slip does **not** say which months it covers, so the period must be assigned by the officer when the payment is linked to a subscription. We have not copied any personal detail from this slip into the program, the data files or this report, and we treat it as confidential.

**What the program stores.**

- A receipt reference as a **relative path**, for example `receipts/receipt-PAY-0001.jpg`. Never a path to someone's Downloads folder.
- The file itself is copied under `data/receipts/`. It is not stored inside the JAR.
- Accepted file types: jpg, png, pdf.
- Who verified a transaction, when, and the resulting status.

**What the program never does.** It never verifies a receipt from its file name or appearance, never deletes a transaction, and never overwrites the amount, bank date or reference after recording. Corrections use REJECTED or REVERSED, and every action is added to `data/audit.csv` with the operator name and a timestamp.

**Duplicates.** A bank reference can be recorded only once, whatever the case it is typed in. A second record with the same student, amount and bank date but another reference triggers a warning that the operator must confirm.

## 11. Payment and subscription statuses

Three separate questions, three separate statuses:

| Question | Status values | Applies to |
|---|---|---|
| Was this one bank transaction checked? | PENDING_VERIFICATION, VERIFIED, REJECTED, REVERSED | One transaction |
| How much of the subscription is paid? | PENDING, PARTIAL, PAID, FAILED | One subscription, **calculated** from its verified transactions |
| May the student use the bus today? | NOT_ACTIVE, SCHEDULED, ACTIVE, EXPIRED, SUSPENDED | One subscription, calculated from dates |

The assignment's statuses (PENDING, PAID, PARTIAL, FAILED) are preserved in the second row. Payment status is calculated, never typed in, so it cannot disagree with the transactions.

How PARTIAL works: for a 20,000 XAF subscription, a verified 10,000 XAF gives status PARTIAL, outstanding 10,000 XAF, access NOT_ACTIVE. A second verified 10,000 XAF gives PAID and activation becomes possible. The two incoming transactions remain two separate records. The first 10,000 XAF counts as revenue as soon as it is verified.

Reversal rule **[Proposed policy]**: if a verified payment is reversed on an activated subscription that is no longer fully paid, the subscription becomes SUSPENDED. It can be reinstated only when it is fully paid again.

Money above the amount due is shown as an unallocated excess. It is never moved to another subscription automatically.

## 12. Financial calculations

- Money is `BigDecimal` in whole XAF. `double` and `float` are never used for money.
- **Confirmed revenue** = sum of transactions with status VERIFIED whose **bank payment date** is inside the period.
- Period convention: start **inclusive**, end **exclusive**. November 2026 is 2026-11-01 to 2026-12-01. A payment dated 1 December belongs to December.
- Pending, rejected and reversed transactions are reported separately and are never revenue.
- A 40,000 XAF subscription with 20,000 XAF verified produces 20,000 XAF of revenue.
- Outstanding balance = amount due minus verified money, for subscriptions that are PENDING or PARTIAL.
- Revenue reports use the **payment date**. The "subscriptions covering a period" view uses the **validity dates**. The two are never combined.
- The program does not know the real balance of the CCA account. That needs authorized bank reconciliation.

**Academic calendar used by the reports.** Real starting days move by a few weeks every year, so the periods are cut on month boundaries and set in `data/config.properties`:

| Period | Covers | Report |
|---|---|---|
| Fall (academic year 2026/2027) | 1 October 2026 to 31 January 2027, including the break and the marking period | Fall 2026 |
| Spring | 1 February 2027 to 31 May 2027 | Spring 2027 |
| Summer | 1 June 2027 to 30 September 2027, no bus service planned | Included in the academic year only |
| Academic year | 1 October 2026 to 30 September 2027 | Academic year 2026/2027 |

The semester reports cover Fall and Spring. The academic-year report shows all twelve months, so a payment received in summer is still counted in the year.

## 13. Requirements

The full numbered list is in `Requirements.md`. In summary the module must: record payments with the assignment's fields; separate transactions from subscriptions; verify before counting; support partial payments; compute individual rolling periods; compute revenue by month, semester and academic year from transactions; keep an audit trail; store data between runs; offer a validated console menu; and expose confirmed revenue to Group 5 through one interface.

## 14. Java architecture

Java 17, Maven, JUnit 5, no other library. Namespace `com.ict.bus`. One entry point: `com.ict.bus.app.Main`.

```
Console (app) --> Services (payment, subscription, accounting) --> Repositories (interfaces) --> CSV files
                         |
                  shared (money, periods, validation, audit, config)
```

- The **console** only reads input and prints. It contains no financial rule.
- The **services** hold every rule. A graphical interface for the final examination can reuse them unchanged.
- The **repositories** are interfaces. CSV can be replaced by a database later without changing the rules.
- No circular dependency: `subscription` knows only repositories; `payment` uses `subscription`; `accounting` uses both.

## 15. Package and class descriptions

| Package | Class | Role |
|---|---|---|
| `app` | `Main` | Builds objects and starts the menu |
| | `ConsoleApp` | The 11-option menu |
| | `Prompt` | Validated keyboard input, "cancel" support |
| | `DemoDataLoader` | Fake DEMO records for the presentation |
| `model` | `StudentReference`, `StudentDirectory`, `DemoStudentDirectory` | Minimal student link, no student database |
| `payment` | `PaymentTransaction` | One incoming payment. Amount, bank date and reference never change |
| | `TransactionStatus`, `PaymentStatus`, `PaymentMethod` | The status and method enums |
| | `PaymentService` | Records, verifies, rejects, reverses, detects duplicates |
| | `PaymentRepository`, `CsvPaymentRepository` | Storage interface and CSV implementation |
| | `ReceiptStore` | Copies receipts under `data/receipts/` |
| `subscription` | `BusSubscription` | Months, rate, total due, validity dates |
| | `ActivationPlan` | Dates an activation would produce, shown before confirming |
| | `AccessStatus` | Access states |
| | `SubscriptionService` | Payment status, activation, renewal, suspension |
| | `SubscriptionRepository`, `CsvSubscriptionRepository` | Storage |
| `accounting` | `RevenueProvider` | **The contract with Group 5** |
| | `RevenueReportService` | Implements it, plus period reports and outstanding balances |
| | `RevenueReport`, `MonthlyRevenue` | Report data |
| `shared` | `Money`, `Validators` | Amount and input rules |
| | `FinancialPeriod`, `AcademicCalendar`, `BusConfig` | Periods, Fall/Spring/Summer calendar, fee and service start date |
| | `CsvUtil`, `AuditLog` | Safe CSV reading and writing, audit trail |

## 16. Persistence approach

Data lives in the `data/` folder: `payments.csv`, `subscriptions.csv`, `audit.csv`, `config.properties` and `receipts/`. Files are loaded at start-up and rewritten after each change, through a temporary file that is then moved into place, so an interrupted save does not leave a half-written file. Commas, quotes and accents in text are escaped correctly. A damaged file raises a clear error instead of being ignored.

CSV is an **academic prototype** storage choice. It is not a recommended production accounting database. It has no multi-user locking.

Real data and receipts are listed in `.gitignore` so they are not committed to Git.

## 17. Group 5 integration

Group 5 asks one question of Group 4: how much confirmed income was received between two dates. The answer is one method:

```java
BigDecimal confirmedRevenue(LocalDate startInclusive, LocalDate endExclusive);
```

in interface `com.ict.bus.accounting.RevenueProvider`. Group 5 never reads our files or classes. The net accounting balance is computed on their side as confirmed income minus approved expenses. Full signatures, error handling and rules are in `Integration_Contract.md`.

Status: the interface and its implementation are written and tested, including a test in which a stand-in report uses only the interface. Group 5's module will be added when it is delivered, and the combined project is compiled at that point.

## 18. Tests and actual results

86 automated tests were run and all passed. `Testing_Report.md` lists what each test class covers. One defect was found by the tests during development: an impossible date such as 31/02/2026 was silently converted to 28/02/2026. Date entry is now strict.

## 19. Demonstration scenario

Run `java -jar target/ict-bus-system-1.0.0-CA.jar demo-data` and use option 11 to load fake data. Then:

| Step | Menu | Expected |
|---|---|---|
| 1 | 9 | DEMO002 pending (20,000 receipt not verified), DEMO003 partial (10,000 verified). Total outstanding 50,000 XAF |
| 2 | 7 with DEMO001 | Two subscriptions, the second continuing the first without a gap |
| 3 | 8, month 11/2026 | Confirmed 50,000 XAF in 4 transactions. Pending 20,000. Rejected 20,000 |
| 4 | 8, semester 1 (Fall), academic year 2026 | Fall 2026 shows the same 50,000 XAF, all in November in the monthly breakdown |
| 5 | 3 then 4 | Record and verify a new payment, then repeat step 3 and watch confirmed revenue grow only after verification |
| 6 | Exit, restart, option 6 | Records are still there |

The demonstration data is fake and carries DEMO in every matricule and reference.

## 20. Scope of the prototype

This is a prototype for the CA. It deliberately leaves the following for the final application:

- **Users and roles.** The operator types a name that is recorded on every action. Login and roles (operator, finance officer) come later.
- **Storage.** CSV files, one user at a time. A database replaces them in the final version.
- **Student register.** Names come from a demonstration directory. The matricule is the real link.
- **Bank.** Verification is a human check. There is no connection to CCA Bank and no bank reconciliation, so the program reports income recorded by the module, not the bank balance.
- **Subscriptions.** A subscription is activated when its whole amount is verified. To pay month by month, a one-month subscription is created each time. Moving a partial payment from one subscription to another is a final-version feature.
- **Summer.** No semester report, because the bus does not run in summer.
- **Group 5.** The interface is ready and tested. Their module will be added when it is delivered.

## 21. Proposed improvements for the final application

- Desktop application (JavaFX): runs offline from a cross-platform distribution. Best fit if the office works on its own computers.
- Web application: needs a server, a database, secure login with roles, backups and hosting. Those requirements must be defined before proposing deployment. We deploy nothing for the CA.
- In both cases: replace CSV by a database, add user accounts and roles (operator, finance officer), connect the real student register, move a partial payment between subscriptions with authorization, export reports to PDF or CSV, and print a receipt of acknowledgement.
- Present the rolling subscription policy to the university for approval, together with the question of temporary access after a receipt, which the prototype does not allow.

## 22. Conclusion

Group 4's module records real payments, keeps receipts apart from verified money, calculates subscription periods with exact calendar rules, and reports revenue only from verified transactions. It runs from a console, keeps its data between runs, is covered by 86 passing tests, and offers Group 5 a single interface to read confirmed income. The architecture keeps the rules out of the console so a full application can be built for the final examination.
