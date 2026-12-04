# Library Management

Advanced OOP project using Java 17, Maven, and JUnit 5. Day 5 adds borrowing.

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
return date; return behavior is reserved for a later stage.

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

Failed requests leave registrations and loan history unchanged.
`getLoanHistory()` returns an unmodifiable snapshot of all recorded loans in
borrowing order. Creating a standalone `Loan` does not register it with a
library. Loans expose no public mutation methods. Availability and active-loan
counts are derived centrally from history; overdue loans remain active.

Return operations, fine calculations, and payments are outside Day 5's scope.
