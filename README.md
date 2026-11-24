# Library Management

Advanced OOP project using Java 17, Maven, and JUnit 5. Day 2 adds domain models.

## Requirements

- JDK 17 (set `JAVA_HOME` to its installation directory)
- Maven 3.9+

## Run tests

```sh
mvn test
```

## Structure

- `src/main/java/`: library item, loan, and exception models.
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

Library and Patron classes, borrowing and return operations, fines, and payments
are outside Day 2's scope.
