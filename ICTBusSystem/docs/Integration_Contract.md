# Integration contract between Group 4 and Group 5

Status: **proposed by Group 4**, to be agreed with Group 5 before merging. The combined project is compiled when Group 5's module is delivered.

## 1. One project, one build

- One shared project root and one `pom.xml`. Java release 17 for both groups.
- One entry point: `com.ict.bus.app.Main`. There must be no second `Main` class. The `Main` class that sits in `com.ict.bus.model` in the shared student project must be removed or merged into this one.
- One namespace: `com.ict.bus`.
- One `Student` concept. Group 4 uses `StudentReference`. When the shared `Student` class is adopted, only a small adapter implementing `StudentDirectory` is needed.

## 2. Ownership

| Package | Owner | Others may |
|---|---|---|
| `com.ict.bus.payment`, `com.ict.bus.subscription` | Group 4 | Not use directly |
| `com.ict.bus.accounting` (`RevenueProvider`, `RevenueReportService`, reports) | Group 4 | Use `RevenueProvider` only |
| `com.ict.bus.shared` (`Money`, `FinancialPeriod`, `AcademicCalendar`, `BusConfig`, `Validators`, `CsvUtil`, `AuditLog`) | Group 4 for now | Reuse. Changes need agreement |
| `com.ict.bus.expenses` (proposed name) | Group 5 | Not use directly |
| `com.ict.bus.reports` (proposed name, combined report) | Group 5 | |
| `com.ict.bus.app` | Shared. One person merges menu changes | |

Group 5 owns its expense data, expense classes and expense logic. Group 4 never creates or edits them.

## 3. What Group 4 provides

```java
package com.ict.bus.accounting;

public interface RevenueProvider {
    BigDecimal confirmedRevenue(LocalDate startInclusive, LocalDate endExclusive);
}
```

Implementation: `RevenueReportService implements RevenueProvider`.

Rules every implementation follows:

1. Only transactions with status VERIFIED are included. Pending, rejected and reversed are not.
2. The date tested is the **bank payment date**, not the verification date and not the service period.
3. Start **inclusive**, end **exclusive**. November 2026: `LocalDate.of(2026,11,1)` to `LocalDate.of(2026,12,1)`.
4. The result is `BigDecimal` in XAF, a whole number. It is `BigDecimal.ZERO` when there is nothing.
5. Group 4's report results can change for a past period if an older payment is verified or reversed later. Group 5 should recompute rather than store totals.

Error handling:

| Situation | Behaviour |
|---|---|
| A date is null | `NullPointerException` |
| End is not after start | `IllegalArgumentException` |
| Data files unreadable | `UncheckedIOException` |

The method never returns null and never exposes transactions.

## 4. What Group 4 asks from Group 5

Proposed counterpart, owned and implemented by Group 5 (Group 4 does not write it):

```java
package com.ict.bus.expenses;

public interface ExpenseProvider {
    BigDecimal approvedExpenses(LocalDate startInclusive, LocalDate endExclusive);
}
```

Same date convention, same `BigDecimal` XAF whole amounts. Only approved or authorized expenses are included. Staff earnings appear only when the university authorizes access, and are never inferred.

Combined report, written by Group 5:

```
Net accounting balance = confirmedRevenue(start, end) - approvedExpenses(start, end)
```

Example of the call from Group 5:

```java
BigDecimal income = revenueProvider.confirmedRevenue(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1));
BigDecimal costs  = expenseProvider.approvedExpenses(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1));
BigDecimal net    = income.subtract(costs);
```

To report by month, semester or academic year, Group 5 can build the periods with `AcademicCalendar` and `FinancialPeriod` (same package `shared`), so both groups agree on the dates.

## 5. Wiring after the merge

Not done yet. After Group 5 delivers, one person edits `Main` to create `ExpenseProvider` and the combined report, passing the existing `RevenueReportService` as the `RevenueProvider`, and adds one menu line in `ConsoleApp` that calls Group 5's report screen. Group 4's classes do not change.

## 6. Independence while waiting

Group 4 compiles and runs alone. A test (`RevenueReportServiceTest`) shows a stand-in report that depends only on `RevenueProvider`, with a clearly marked test expense value of 7,500 XAF. That number is test data, not a real expense. Group 5 can do the same with a test `RevenueProvider` lambda:

```java
RevenueProvider fake = (from, to) -> new BigDecimal("1000"); // test data only
```

## 7. Responsibilities that must not be duplicated

| Item | Single owner |
|---|---|
| Payment transactions and receipts | Group 4 |
| Subscriptions and validity dates | Group 4 |
| Confirmed revenue calculation | Group 4 |
| Expense records, staff costs | Group 5 |
| Net balance report | Group 5 |
| `Student` identity | The shared project (one class) |
| `Main` | One class, merged by one person |
