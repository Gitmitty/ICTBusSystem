# ICT University Bus System: Accounting module (Group 4)

Student payments and revenue for the ICT University bus service (Problem 6, Accounting).
Console application for the CA of 7 December 2026. Java 17 or newer, Maven, JUnit 5, no other library.

## What it does

- Records bank payments (transfer or cash deposit slip) with matricule, amount, bank date, reference and receipt file
- Verifies, rejects or reverses each payment. Only verified money counts as revenue
- Handles partial payments and individual rolling monthly subscriptions (20,000 XAF per month, configurable)
- Reports confirmed revenue by month, Fall and Spring semester and academic year, with pending, rejected and reversed amounts shown separately
- Keeps an audit trail and saves everything between runs
- Offers Group 5 one interface, `RevenueProvider`, to read confirmed income

Start with `docs/Group4_Accounting_Report.md`. Rules marked **[Proposed policy]** are our recommendations to the university.

## Build and run

You need a JDK 17 or newer and Maven (`java -version`, `mvn -version`).

```
mvn clean test package
java -jar target/ict-bus-system-1.0.0-CA.jar
```

To rehearse without touching real records, use another data folder, then choose option 11 to load fake DEMO data:

```
java -jar target/ict-bus-system-1.0.0-CA.jar demo-data
```

Windows: same commands in PowerShell. To get the Maven Wrapper (`mvnw`) once, run `mvn -N wrapper:wrapper`, then use `./mvnw` on Linux or `mvnw.cmd` on Windows.

## JavaDoc

```
mvn javadoc:javadoc
```

Open `target/site/apidocs/index.html` in a browser. A generated copy is in `docs/javadoc/index.html`.

## Menu

1 Search student, 2 Create subscription request, 3 Record payment, 4 Verify / reject / reverse, 5 Activate subscription, 6 Payment history, 7 Validity and balance, 8 Revenue reports, 9 Pending and partial, 10 Subscriptions covering a period, 11 Load DEMO data, 0 Exit. Type `cancel` at any prompt to abandon an action.

## Folders

```
src/main/java/com/ict/bus/   app, model, payment, subscription, accounting, shared
src/test/java/com/ict/bus/   JUnit tests (86)
data/                        config.properties, then payments.csv, subscriptions.csv, audit.csv, receipts/ once used
docs/                        report, requirements, integration contract, testing report, javadoc
```

Payment files and receipts hold real financial data and are excluded from Git by `.gitignore`. `config.properties` is shared.

## Settings (`data/config.properties`)

```
monthly.fee=20000
fall.start.month=10
spring.start.month=2
summer.start.month=6
service.start.date=2026-11-02
```

`service.start.date` is the first day the bus runs in the current semester. Update it at the start of each semester.

## Scope of the prototype

Operator name instead of login, CSV storage for one user, demonstration student directory, no bank connection, Group 5 module added when delivered. See section 20 of the report.
