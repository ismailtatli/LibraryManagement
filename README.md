# Library Management System

Individual final project for **Advanced Object Oriented Programming** at Istanbul Arel University. The project implements an in-memory library domain in **Java 17** with **Maven** and **JUnit 5**. It has no `main` method, command-line menu, or user interface by design: JUnit tests exercise the domain classes.

## Final submission and GitHub

- **Final academic report:** [`docs/LibraryManagement_Final_Report.docx`](docs/LibraryManagement_Final_Report.docx)
- **UML source diagrams:** [`docs/uml/`](docs/uml/)
- **GitHub repository:** https://github.com/ismailtatli/LibraryManagement
- **Commit history:** https://github.com/ismailtatli/LibraryManagement/commits/main/
- **Final acceptance test log:** [`docs/evidence/final-release-test-results.txt`](docs/evidence/final-release-test-results.txt)

The recorded final test run on **9 December 2026** reports **124 tests passed, 0 failures, 0 errors and 0 skipped**. This is test evidence, not a measured code-coverage percentage. For reproduction, run the command below on JDK 17.

## Requirements

- JDK 17 (set `JAVA_HOME` to its installation directory)
- Maven 3.9+

## Run tests

```sh
mvn clean test
```

## Structure

- `src/main/java/`: library registration, item, loan, patron, policy, and exception models.
- `src/main/resources/`: production resources (empty placeholder).
- `src/test/java/`: focused JUnit 5 domain tests.
- `src/test/resources/`: test resources (empty placeholder).

## Domain rules

`LibraryItem` is abstract. `Book`, `Dvd`, and `Magazine` have immutable string
IDs and titles. IDs, titles, and patron IDs must not be null or blank; valid
values are preserved as supplied. Invalid inputs raise `InvalidInputException`,
a subtype of `LibraryException`.

Loan periods are project-defined values, not universal library policies:

| Item | Loan period |
| --- | --- |
| Book | 14 days |
| DVD | 7 days |
| Magazine | 3 days |

`Loan` references an item and patron ID. Its due date is the supplied
`LocalDate` borrow date plus the item's loan period in calendar days.
Models never read the system clock. A new loan is outstanding with a null
return date.

## Patron policies

`Patron` has an immutable ID and name, both non-null and non-blank. Its private,
final `PatronPolicy` strategy supplies rules through `StudentPolicy` or
`FacultyPolicy`; callers access these rules through the patron. Patron IDs are
preserved as supplied and can be passed directly to `Loan` as its `patronId`.
A null policy raises `InvalidInputException`.

These are project-defined rules:

| Policy | Maximum active loans | Daily fine rate (TRY) |
| --- | --- | --- |
| Student | 3 | 2.00 |
| Faculty | 5 | 1.00 |

Rates use `BigDecimal` constructed from decimal strings. `canBorrow(count)` is
a capacity check: zero through maximum minus one permits another loan; at or
above the maximum it returns false. Negative counts raise
`InvalidInputException`. It does not create or track loans.

## Library registration

`Library.addItem(item)` and `Library.registerPatron(patron)` register objects by
their existing IDs. Item IDs are unique across all item types; patron IDs are
unique among patrons. Items and patrons have separate ID namespaces. IDs are
case-sensitive and preserved as supplied, consistent with the domain models.

Null registrations and null or blank lookup IDs raise `InvalidInputException`.
Duplicate registrations raise `DuplicateIdException`, including re-registering
the same object. `getItemById(id)` and `getPatronById(id)` return the registered
object or throw `RecordNotFoundException` for a missing ID. All these exceptions
extend `LibraryException`.

Failed operations preserve existing records. Internal maps are private and never
exposed; only individual records can be retrieved.

## Borrowing

`Library.borrowItem(itemId, patronId, borrowDate)` requires registered IDs and
an explicit `LocalDate`. It returns and records a `Loan` after validating the
inputs, item availability, and the patron's policy. Each physical item ID can
have only one active loan, regardless of who requests it. Student and faculty
limits remain the project-defined 3 and 5 active loans respectively.

An already borrowed item raises `ItemUnavailableException`; a patron at the
limit raises `LoanLimitExceededException`. Unknown IDs raise
`RecordNotFoundException`; invalid IDs, null dates, non-positive loan periods,
and dates whose due date would overflow raise `InvalidInputException`.
Due dates use the registered item's period. Past and future borrow dates are
accepted: no system-clock comparison is made.
Reborrowing cannot be dated before that item's previous return
(`InvalidInputException`); borrowing on the return date is allowed.

Failed requests leave registrations and loan history unchanged.
`getLoanHistory()` returns an unmodifiable snapshot of all recorded loans in
borrowing order. Creating a standalone `Loan` does not register it with a
library. Loans expose no public mutation methods. Availability and active-loan
counts are derived centrally from history; overdue loans remain active.

## Returns

Each loan has an immutable UUID string ID, available through `getId()`.
`Library.returnItem(loanId, returnDate)` returns a completed loan snapshot and
replaces that loan's history entry in place, preserving its ID, item, patron,
borrow date, due date, and position. The item becomes available and the patron
regains one active borrowing slot. Use the loan ID rather than the item ID so
that an old return request cannot complete a later borrowing of the same item.

Null or blank loan IDs, null return dates, and return dates before borrowing
raise `InvalidReturnException`. Unknown or foreign-library loan IDs raise
`LoanNotFoundException`; repeated returns raise `AlreadyReturnedException`.
All extend `LibraryException`. Same-day and overdue returns are accepted with
no system-clock comparison. Failed returns leave all records unchanged.

Loans are immutable snapshots: earlier references and history snapshots retain
their original state. Read the returned snapshot or a fresh history snapshot
for current state. There are no loan-state setters; even a separately completed
copy cannot change a library's records.

## Fines and payments

All amounts are `BigDecimal` in TRY with two decimal places. The project-defined
daily rates are TRY 2.00 for students and TRY 1.00 for faculty. A fine is
`max(0, days between due date and end date) × daily rate`: the due date itself
has no fine. Active loans use the explicit assessment date; returned loans
freeze their total at the return date, regardless of subsequent query dates.
Dates must be non-null and on or after borrowing; no system clock is read.

- `calculateFine(loanId, asOfDate)` returns the total fine without changing state.
- `assessFine(loanId, asOfDate)` records the cumulative total and returns the
  outstanding amount after previous payments. Repeated assessment never adds
  the same charge again; advancing the date adds only newly accrued days.
- `getOutstandingFine(loanId)` reads the recorded outstanding amount, initially
  TRY 0.00. Active loans accrue only when explicitly assessed.
- `payFine(loanId, amount)` pays part or all of an assessed balance and returns
  the remainder. Payments are not automatically assessed against a system date.

Successful returns assess the final fine before completing the loan. Assessment
dates and return dates cannot precede the last assessed date, and assessed totals
cannot decrease (`InvalidFineStateException`). Calculate-only historical queries
do not change recorded balances. Payments require a positive amount in whole
kurus (`InvalidPaymentException`), an assessed positive balance
(`InvalidFineStateException`), and cannot exceed it (`OverpaymentException`).
Trailing decimal zeros are accepted without rounding. Invalid fine-operation IDs
raise `InvalidInputException`; unknown loans raise `LoanNotFoundException`.
These custom exceptions extend `LibraryException`.

Accounts and payment totals remain private. Failed assessments, payments, and
returns preserve balances, loan history, availability, and borrowing capacity.

## Final domain audit and limitations

The final review checks the assignment's Library Management domain rules and the regressions identified during development. The academic report explains the required Design Overview, Patterns, Exceptions, SOLID and Testing sections.

| Area | Result and evidence |
| --- | --- |
| Entities and rules | PASS: abstract items, three item types, immutable identity, loan snapshots, patron strategies and documented periods/rates. |
| Registration and borrowing | PASS: unique IDs, registered lookups, one active loan per item, exact limits and due dates; rejection preserves state. |
| Returns and history | PASS: dated returns, released capacity, immutable history snapshots, safe reborrowing and rejection of overlapping dates. |
| Fines and payments | PASS: cumulative assessments, frozen returned fines, partial/full payments, no duplicate debt or negative balance. |
| Public business API and exceptions | PASS: success and applicable failure paths have JUnit coverage; all concrete custom exceptions are exercised. Pure getters have value assertions. |
| SOLID and patterns | PASS for this scope: item polymorphism and the PatronPolicy Strategy provide extension points; orchestration depends on these abstractions. Small policy interfaces and encapsulated records avoid exposing storage. Library owns workflow consistency; no extra service layers are needed for this scope. |

Regression tests reproduce and prevent backdated overlapping reborrowing and
negative-count validation bypass through a custom policy. Additional tests cover
rejected reductions of assessed debt, invalid fine dates after return and zero
rates. Existing tests and public signatures remain unchanged.

Scope limitation: Library is an in-memory, single-threaded domain coordinator;
concurrent access is not supported or tested. This implementation covers the supplied Library Management brief; the accompanying report explains the decisions and test limitations.
