package com.example.library;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoanTest {
    private static final LocalDate BORROW_DATE = LocalDate.of(2024, 2, 27);
    private final Book book = new Book("book-1", "A Book");

    static Stream<Arguments> dueDates() {
        return Stream.of(
                Arguments.of(new Book("b", "Book"), LocalDate.of(2024, 3, 12)),
                Arguments.of(new Dvd("d", "DVD"), LocalDate.of(2024, 3, 5)),
                Arguments.of(new Magazine("m", "Magazine"), LocalDate.of(2024, 3, 1)));
    }

    @ParameterizedTest
    @MethodSource("dueDates")
    void calculatesDueDateAcrossLeapDayAndStartsOutstanding(LibraryItem item, LocalDate expectedDueDate) {
        Loan loan = new Loan(item, "patron-1", BORROW_DATE);

        assertSame(item, loan.getItem());
        assertEquals("patron-1", loan.getPatronId());
        assertEquals(BORROW_DATE, loan.getBorrowDate());
        assertEquals(expectedDueDate, loan.getDueDate());
        assertFalse(loan.isReturned());
        assertNull(loan.getReturnDate());
    }

    @Test
    void calculatesDueDateAcrossYearBoundary() {
        Loan loan = new Loan(book, "patron-1", LocalDate.of(2024, 12, 25));

        assertEquals(LocalDate.of(2025, 1, 8), loan.getDueDate());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rejectsInvalidPatronId(String patronId) {
        assertThrows(InvalidInputException.class, () -> new Loan(book, patronId, BORROW_DATE));
    }

    @Test
    void rejectsNullItemAndBorrowDate() {
        assertThrows(InvalidInputException.class, () -> new Loan(null, "patron-1", BORROW_DATE));
        assertThrows(InvalidInputException.class, () -> new Loan(book, "patron-1", null));
    }

    @Test
    void rejectsDueDateOverflowThroughLibraryExceptionHierarchy() {
        LibraryException exception = assertThrows(InvalidInputException.class,
                () -> new Loan(book, "patron-1", LocalDate.MAX));

        assertEquals("Borrow date produces a due date outside the supported range.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonPositiveLoanPeriods(int days) {
        LibraryItem invalidItem = new LibraryItem("custom-1", "Custom") {
            @Override
            public int getLoanPeriodDays() {
                return days;
            }
        };

        assertThrows(InvalidInputException.class, () -> new Loan(invalidItem, "patron-1", BORROW_DATE));
    }
}
