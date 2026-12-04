package com.example.library;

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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReturnTest {
    private static final LocalDate BORROW_DATE = LocalDate.of(2024, 2, 27);
    private final Library library = new Library();
    private final Book book = new Book("book", "Book");
    private final Patron student = new Patron("student", "Ada", new StudentPolicy());
    private final Patron faculty = new Patron("faculty", "Grace", new FacultyPolicy());

    private Loan borrowBook() {
        library.addItem(book);
        library.registerPatron(student);
        library.registerPatron(faculty);
        return library.borrowItem(book.getId(), student.getId(), BORROW_DATE);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 14, 30})
    void acceptsSameDayEarlyDueDayAndOverdueReturns(int days) {
        Loan original = borrowBook();
        LocalDate date = BORROW_DATE.plusDays(days);

        Loan completed = library.returnItem(original.getId(), date);

        assertTrue(completed.isReturned());
        assertEquals(date, completed.getReturnDate());
        assertEquals(original.getId(), completed.getId());
        assertSame(book, completed.getItem());
        assertEquals(student.getId(), completed.getPatronId());
        assertEquals(original.getBorrowDate(), completed.getBorrowDate());
        assertEquals(original.getDueDate(), completed.getDueDate());
        assertEquals(List.of(completed), library.getLoanHistory());
        assertSame(book, library.getItemById(book.getId()));
        assertSame(student, library.getPatronById(student.getId()));
        assertFalse(original.isReturned());
        assertNull(original.getReturnDate());
    }

    @Test
    void rejectsDoubleReturnWithoutChangingCompletedState() {
        Loan original = borrowBook();
        Loan completed = library.returnItem(original.getId(), BORROW_DATE.plusDays(1));

        LibraryException exception = assertThrows(AlreadyReturnedException.class,
                () -> library.returnItem(original.getId(), BORROW_DATE.plusDays(2)));

        assertEquals("Loan is already returned: " + original.getId(), exception.getMessage());
        assertSame(completed, library.getLoanHistory().get(0));
        assertEquals(BORROW_DATE.plusDays(1), completed.getReturnDate());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rejectsInvalidLoanIdsAndKeepsItemUnavailable(String id) {
        Loan original = borrowBook();

        assertInstanceOf(LibraryException.class, assertThrows(InvalidReturnException.class,
                () -> library.returnItem(id, BORROW_DATE)));

        assertStillActive(original);
    }

    @Test
    void rejectsUnknownStandaloneAndForeignLibraryLoans() {
        Loan original = borrowBook();
        Loan standalone = new Loan(book, student.getId(), BORROW_DATE);
        Library other = new Library();
        other.addItem(book);
        other.registerPatron(student);
        Loan foreign = other.borrowItem(book.getId(), student.getId(), BORROW_DATE);

        for (String id : List.of("missing", book.getId(), standalone.getId(), foreign.getId())) {
            LibraryException exception = assertThrows(LoanNotFoundException.class,
                    () -> library.returnItem(id, BORROW_DATE));
            assertEquals("Loan not found: " + id, exception.getMessage());
            assertStillActive(original);
        }
        assertFalse(other.getLoanHistory().get(0).isReturned());
    }

    @Test
    void rejectsNullAndEarlierReturnDatesWithoutChangingState() {
        Loan original = borrowBook();
        for (LocalDate date : new LocalDate[] {null, BORROW_DATE.minusDays(1), LocalDate.MIN}) {
            assertThrows(InvalidReturnException.class,
                    () -> library.returnItem(original.getId(), date));
            assertStillActive(original);
        }

        assertTrue(library.returnItem(original.getId(), BORROW_DATE).isReturned());
    }

    private void assertStillActive(Loan original) {
        assertEquals(List.of(original), library.getLoanHistory());
        assertSame(original, library.getLoanHistory().get(0));
        assertFalse(original.isReturned());
        assertNull(original.getReturnDate());
        assertThrows(ItemUnavailableException.class,
                () -> library.borrowItem(book.getId(), faculty.getId(), BORROW_DATE.plusDays(1)));
    }

    @Test
    void allowsBorrowingAgainAndOldReturnCannotCompleteNewLoan() {
        Loan original = borrowBook();
        Loan completed = library.returnItem(original.getId(), BORROW_DATE.plusDays(1));
        Loan next = library.borrowItem(book.getId(), faculty.getId(), BORROW_DATE.plusDays(2));

        assertNotEquals(original.getId(), next.getId());
        assertEquals(List.of(completed, next), library.getLoanHistory());
        assertThrows(AlreadyReturnedException.class,
                () -> library.returnItem(original.getId(), BORROW_DATE.plusDays(3)));
        assertSame(next, library.getLoanHistory().get(1));
        assertFalse(next.isReturned());
        assertThrows(ItemUnavailableException.class,
                () -> library.borrowItem(book.getId(), student.getId(), BORROW_DATE.plusDays(3)));

        Loan nextCompleted = library.returnItem(next.getId(), BORROW_DATE.plusDays(3));
        assertEquals(List.of(completed, nextCompleted), library.getLoanHistory());
    }

    static Stream<Arguments> limits() {
        return Stream.of(Arguments.of(new StudentPolicy(), 3), Arguments.of(new FacultyPolicy(), 5));
    }

    @ParameterizedTest
    @MethodSource("limits")
    void failedReturnReleasesNoSlotAndSuccessfulReturnReleasesExactlyOne(PatronPolicy policy, int limit) {
        Patron patron = new Patron("patron", "Patron", policy);
        library.registerPatron(patron);
        for (int index = 0; index < limit + 2; index++) {
            library.addItem(new Book("item-" + index, "Book"));
        }
        for (int index = 0; index < limit; index++) {
            library.borrowItem("item-" + index, patron.getId(), BORROW_DATE);
        }
        List<Loan> before = library.getLoanHistory();
        Loan first = before.get(0);
        assertThrows(InvalidReturnException.class,
                () -> library.returnItem(first.getId(), BORROW_DATE.minusDays(1)));
        assertThrows(LoanLimitExceededException.class,
                () -> library.borrowItem("item-" + limit, patron.getId(), BORROW_DATE));
        assertEquals(before, library.getLoanHistory());

        Loan completed = library.returnItem(first.getId(), BORROW_DATE.plusDays(1));
        library.borrowItem("item-" + limit, patron.getId(), BORROW_DATE.plusDays(1));
        assertThrows(LoanLimitExceededException.class,
                () -> library.borrowItem("item-" + (limit + 1), patron.getId(), BORROW_DATE.plusDays(1)));
        assertSame(completed, library.getLoanHistory().get(0));
        assertEquals(before.subList(1, limit), library.getLoanHistory().subList(1, limit));
        assertEquals(limit + 1, library.getLoanHistory().size());
    }

    @Test
    void externalCompletedCopiesAndOldSnapshotsCannotModifyLibraryState() {
        Loan original = borrowBook();
        List<Loan> snapshot = library.getLoanHistory();
        // Even code in the domain package can only make a separate immutable copy.
        Loan externalCopy = original.returnedOn(BORROW_DATE);
        assertTrue(externalCopy.isReturned());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.set(0, externalCopy));
        assertStillActive(original);

        Loan completed = library.returnItem(original.getId(), BORROW_DATE);
        assertSame(original, snapshot.get(0));
        assertFalse(snapshot.get(0).isReturned());
        assertSame(completed, library.getLoanHistory().get(0));
        assertThrows(AlreadyReturnedException.class, () -> completed.returnedOn(BORROW_DATE));
    }

    @Test
    void acceptsLatestSupportedReturnDateWithoutClockOrDateArithmetic() {
        Loan original = borrowBook();

        Loan completed = library.returnItem(original.getId(), LocalDate.MAX);

        assertEquals(LocalDate.MAX, completed.getReturnDate());
    }
}
