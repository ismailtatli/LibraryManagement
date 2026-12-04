package com.example.library;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BorrowingTest {
    private static final LocalDate DATE = LocalDate.of(2024, 2, 27);
    private final Library library = new Library();
    private final Patron student = new Patron("student", "Ada", new StudentPolicy());
    private final Patron faculty = new Patron("faculty", "Grace", new FacultyPolicy());
    private final Book book = new Book("book", "A Book");

    private void registerRecords() {
        library.registerPatron(student);
        library.registerPatron(faculty);
        library.addItem(book);
    }

    static Stream<Arguments> itemsAndDueDates() {
        return Stream.of(
                Arguments.of(new Book("b", "Book"), LocalDate.of(2024, 3, 12)),
                Arguments.of(new Dvd("d", "DVD"), LocalDate.of(2024, 3, 5)),
                Arguments.of(new Magazine("m", "Magazine"), LocalDate.of(2024, 3, 1)));
    }

    @ParameterizedTest
    @MethodSource("itemsAndDueDates")
    void borrowsRegisteredItemAndCalculatesDueDate(LibraryItem item, LocalDate expectedDueDate) {
        library.addItem(item);
        library.registerPatron(student);

        Loan loan = library.borrowItem(item.getId(), student.getId(), DATE);

        assertSame(item, loan.getItem());
        assertEquals(student.getId(), loan.getPatronId());
        assertEquals(DATE, loan.getBorrowDate());
        assertEquals(expectedDueDate, loan.getDueDate());
        assertFalse(loan.isReturned());
        assertNull(loan.getReturnDate());
        assertEquals(List.of(loan), library.getLoanHistory());
    }

    @Test
    void rejectsRepeatBorrowingBySameAndOtherPatronEvenAfterDueDate() {
        registerRecords();
        Loan original = library.borrowItem(book.getId(), student.getId(), DATE);

        for (Patron patron : List.of(student, faculty)) {
            LibraryException exception = assertThrows(ItemUnavailableException.class,
                    () -> library.borrowItem(book.getId(), patron.getId(), DATE.plusYears(1)));
            assertEquals("Item is already on loan: book", exception.getMessage());
            assertEquals(List.of(original), library.getLoanHistory());
        }
        assertSame(book, library.getItemById(book.getId()));
        assertSame(student, library.getPatronById(student.getId()));
    }

    static Stream<Arguments> policiesAndLimits() {
        return Stream.of(Arguments.of(new StudentPolicy(), 3), Arguments.of(new FacultyPolicy(), 5));
    }

    @ParameterizedTest
    @MethodSource("policiesAndLimits")
    void permitsExactlyTheLimitAndPreservesStateWhenExceeded(PatronPolicy policy, int limit) {
        Patron patron = new Patron("patron", "Patron", policy);
        library.registerPatron(patron);
        library.registerPatron(faculty);
        for (int index = 0; index <= limit; index++) {
            library.addItem(new Book("item-" + index, "Book " + index));
        }
        for (int index = 0; index < limit; index++) {
            library.borrowItem("item-" + index, patron.getId(), DATE);
            assertEquals(index + 1, library.getLoanHistory().size());
        }
        List<Loan> before = library.getLoanHistory();

        LibraryException exception = assertThrows(LoanLimitExceededException.class,
                () -> library.borrowItem("item-" + limit, patron.getId(), DATE));

        assertEquals("Active loan limit reached for patron: patron", exception.getMessage());
        assertEquals(before, library.getLoanHistory());
        // A failed attempt must not reserve the otherwise available item.
        Loan otherLoan = library.borrowItem("item-" + limit, faculty.getId(), DATE);
        assertEquals(faculty.getId(), otherLoan.getPatronId());
        assertEquals(limit + 1, library.getLoanHistory().size());
        assertEquals(before, library.getLoanHistory().subList(0, limit));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rejectsInvalidIdsWithoutChangingHistory(String invalidId) {
        registerRecords();
        Loan existing = library.borrowItem(book.getId(), faculty.getId(), DATE);

        assertThrows(InvalidInputException.class,
                () -> library.borrowItem(invalidId, student.getId(), DATE));
        assertThrows(InvalidInputException.class,
                () -> library.borrowItem(book.getId(), invalidId, DATE));

        assertEquals(List.of(existing), library.getLoanHistory());
    }

    @Test
    void rejectsUnknownIdsAndLeavesAvailableItemAndPatronCapacityUnchanged() {
        registerRecords();

        assertThrows(RecordNotFoundException.class,
                () -> library.borrowItem("missing-item", student.getId(), DATE));
        assertThrows(RecordNotFoundException.class,
                () -> library.borrowItem(book.getId(), "missing-patron", DATE));
        assertEquals(List.of(), library.getLoanHistory());
        assertSame(book, library.getItemById(book.getId()));
        assertSame(student, library.getPatronById(student.getId()));

        Loan loan = library.borrowItem(book.getId(), student.getId(), DATE);
        assertEquals(List.of(loan), library.getLoanHistory());
    }

    @Test
    void rejectsNullDateAndOverflowWithoutConsumingAvailabilityOrCapacity() {
        registerRecords();
        for (LocalDate invalid : new LocalDate[] {null, LocalDate.MAX}) {
            assertThrows(InvalidInputException.class,
                    () -> library.borrowItem(book.getId(), student.getId(), invalid));
            assertEquals(List.of(), library.getLoanHistory());
        }

        Loan loan = library.borrowItem(book.getId(), student.getId(), DATE);
        for (int index = 0; index < 2; index++) {
            Book extra = new Book("extra-" + index, "Extra");
            library.addItem(extra);
            library.borrowItem(extra.getId(), student.getId(), DATE);
        }
        assertSame(loan, library.getLoanHistory().get(0));
        assertEquals(3, library.getLoanHistory().size());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsInvalidItemPeriodBeforeRecordingLoan(int days) {
        registerRecords();
        Loan existing = library.borrowItem(book.getId(), faculty.getId(), DATE);
        LibraryItem invalid = new LibraryItem("invalid", "Invalid") {
            @Override
            public int getLoanPeriodDays() {
                return days;
            }
        };
        library.addItem(invalid);

        assertThrows(InvalidInputException.class,
                () -> library.borrowItem(invalid.getId(), student.getId(), DATE));
        assertEquals(List.of(existing), library.getLoanHistory());
        assertSame(invalid, library.getItemById(invalid.getId()));
    }

    @Test
    void acceptsDateAtMaximumSupportedDueDate() {
        registerRecords();

        Loan loan = library.borrowItem(book.getId(), student.getId(), LocalDate.MAX.minusDays(14));

        assertEquals(LocalDate.MAX, loan.getDueDate());
    }

    @Test
    void historyIsAnUnmodifiableSnapshotAndStandaloneLoansCannotBeInserted() {
        registerRecords();
        List<Loan> emptySnapshot = library.getLoanHistory();
        Loan standalone = new Loan(book, faculty.getId(), DATE);
        assertThrows(UnsupportedOperationException.class, () -> emptySnapshot.add(standalone));
        Loan loan = library.borrowItem(book.getId(), student.getId(), DATE);
        List<Loan> history = library.getLoanHistory();

        assertThrows(UnsupportedOperationException.class, () -> history.add(standalone));
        assertThrows(UnsupportedOperationException.class, () -> history.set(0, standalone));
        assertThrows(UnsupportedOperationException.class, () -> history.remove(0));
        assertThrows(UnsupportedOperationException.class, history::clear);
        assertEquals(List.of(), emptySnapshot);
        assertSame(loan, history.get(0));
        assertThrows(ItemUnavailableException.class,
                () -> library.borrowItem(book.getId(), faculty.getId(), DATE));

        Dvd dvd = new Dvd("dvd", "DVD");
        library.addItem(dvd);
        Loan second = library.borrowItem(dvd.getId(), faculty.getId(), DATE);
        assertEquals(List.of(loan), history);
        assertEquals(List.of(loan, second), library.getLoanHistory());
    }

    @Test
    void enforcesMaximumEvenIfCustomPolicyOverridesCapacityCheck() {
        PatronPolicy permissive = new PatronPolicy() {
            @Override
            public int getMaxActiveLoans() {
                return 1;
            }

            @Override
            public BigDecimal getDailyFineRate() {
                return new BigDecimal("1.00");
            }

            @Override
            public boolean canBorrow(int count) {
                return true;
            }
        };
        Patron patron = new Patron("custom", "Custom", permissive);
        library.registerPatron(patron);
        library.addItem(book);
        library.addItem(new Dvd("dvd", "DVD"));
        Loan original = library.borrowItem(book.getId(), patron.getId(), DATE);

        assertThrows(LoanLimitExceededException.class,
                () -> library.borrowItem("dvd", patron.getId(), DATE));
        assertEquals(List.of(original), library.getLoanHistory());
    }

    @Test
    void honorsPolicyThatDeniesBorrowingBelowItsMaximum() {
        PatronPolicy restrictive = new PatronPolicy() {
            @Override
            public int getMaxActiveLoans() {
                return 3;
            }

            @Override
            public BigDecimal getDailyFineRate() {
                return new BigDecimal("2.00");
            }

            @Override
            public boolean canBorrow(int count) {
                return false;
            }
        };
        library.addItem(book);
        library.registerPatron(new Patron("restricted", "Restricted", restrictive));

        assertInstanceOf(LibraryException.class, assertThrows(LoanLimitExceededException.class,
                () -> library.borrowItem(book.getId(), "restricted", DATE)));
        assertEquals(List.of(), library.getLoanHistory());
    }
}
