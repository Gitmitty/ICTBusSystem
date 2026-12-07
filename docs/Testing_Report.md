# Testing report: Group 4 accounting module

## Summary

```
86 tests, 86 passed, 0 failed, 0 skipped
```

Framework: JUnit 5 (Jupiter). The tests run with `mvn test` (or `mvn clean test package`) and from the Test Explorer of VS Code. They use the real services on top of temporary CSV files, so they exercise the same code as the console application.

## What each test class covers

| Test class | Tests | Covers |
|---|---|---|
| `PaymentServiceTest` | 19 | Valid registration, zero, negative and decimal amounts, invalid matricule, malformed and duplicate references, future dates, wrong student, pending, verified, rejected and reversed transactions, invalid state changes, relative receipt paths, receipt copy, possible duplicates, audit log |
| `SubscriptionServiceTest` | 31 | One and several months, fee stored per subscription, individual start dates, last month of a semester, start included and expiration excluded, verification date versus transfer date, no backdating, scheduled activation, partial payments, two partial payments completing a subscription, receipt without verification, early renewal, renewal after expiry without arrears, month ends, February, leap years, reversal and suspension, overpayment, pending and partial list, coverage view, service start date (2 November 2026) |
| `RevenueReportServiceTest` | 13 | Verified payments counted, pending, rejected and reversed excluded, partial payments counted only for money received, bank date versus verification date, exclusive end date, invalid ranges, month, Fall, Spring and academic-year totals, monthly breakdown adds up, no duplicate revenue, outstanding balances, use through `RevenueProvider` only, stand-in implementation |
| `PersistenceTest` | 8 | Save then restart, references and receipt paths kept, verification and activation kept, identifiers continue, duplicates refused after a restart, commas and quotes in text, no temporary file left, damaged file reported, history not overwritten |
| `SharedClassesTest` | 8 | Month, Fall, Spring, Summer and academic-year periods, which term a day belongs to, invalid periods, money parsing, CSV round trip, configuration file, validators |
| `ConsoleAppTest` | 7 | Demonstration data gives the expected November report, bad input does not crash the program, cancel, end of input, invalid dates asked again, future date refused, a recorded payment stays pending |

## Required test areas

| Area | Covered by |
|---|---|
| Payments | `PaymentServiceTest` |
| Accounting | `RevenueReportServiceTest` |
| Subscriptions | `SubscriptionServiceTest` |
| Persistence | `PersistenceTest` |
| Integration contract | `RevenueReportServiceTest` (stand-in report and stand-in provider) |
| Console | `ConsoleAppTest` |

The test of the final combined project (Group 4 and Group 5 together) is done when Group 5 delivers its module.

## Defect found by the tests

During development the date `31/02/2026` typed in the console was accepted and turned into 28/02/2026. Date entry was made strict and a test now checks that impossible dates are asked again.

## Manual run of the program

A session on a fresh data folder loaded the DEMO data and gave, for November 2026: confirmed revenue 50,000 XAF in 4 transactions, pending 20,000 XAF, rejected 20,000 XAF, outstanding balances 50,000 XAF. After closing and restarting the program, the history of DEMO001 showed the same three transactions with their references and verification details.

## How to repeat

```
mvn clean test package
java -jar target/ict-bus-system-1.0.0-CA.jar demo-data
```

Then follow the demonstration scenario in section 19 of the report.
