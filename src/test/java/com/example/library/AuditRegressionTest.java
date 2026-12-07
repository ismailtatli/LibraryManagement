package com.example.library;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditRegressionTest {
    private static final LocalDate BORROW_DATE = LocalDate.of(2024, 2, 20);

    private Library registeredLibrary(PatronPolicy policy) {
        Library library = new Library();
        library.addItem(new Book("book", "Book"));
        library.registerPatron(new Patron("student", "Ada", policy));
        library.registerPatron(new Patron("faculty", "Grace", new FacultyPolicy()));
        return library;
    }

    @ParameterizedTest
    @ValueSource(strings = {"student", "faculty"})
    void backdatedReborrowCannotOverlapCompletedLoanOrChangeDebt(String patronId) {
        Library library = registeredLibrary(new StudentPolicy());
        Loan original = library.borrowItem("book", "student", BORROW_DATE);
        LocalDate returnedOn = original.getDueDate().plusDays(2);
        Loan completed = library.returnItem(original.getId(), returnedOn);
        library.payFine(original.getId(), new BigDecimal("1.00"));
        List<Loan> before = library.getLoanHistory();

        assertThrows(InvalidInputException.class,
                () -> library.borrowItem("book", patronId, returnedOn.minusDays(1)));

        assertEquals(before, library.getLoanHistory());
        assertSame(completed, library.getLoanHistory().get(0));
        assertEquals(new BigDecimal("3.00"), library.getOutstandingFine(original.getId()));
        Loan next = library.borrowItem("book", patronId, returnedOn);
        assertEquals(returnedOn, next.getBorrowDate());
        assertFalse(next.isReturned());
        assertEquals(List.of(completed, next), library.getLoanHistory());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, Integer.MIN_VALUE})
    void patronRejectsNegativeCountEvenWhenStrategyOverridesValidation(int count) {
        PatronPolicy permissive = new PatronPolicy() {
            @Override
            public int getMaxActiveLoans() {
                return 3;
            }

            @Override
            public BigDecimal getDailyFineRate() {
                return new BigDecimal("2.00");
            }

            @Override
            public boolean canBorrow(int activeLoanCount) {
                return true;
            }
        };
        Patron patron = new Patron("student", "Ada", permissive);

        assertThrows(InvalidInputException.class, () -> patron.canBorrow(count));
        assertTrue(patron.canBorrow(0));
    }

    @Test
    void reducedPositiveRateCannotReduceAssessedDebtOrCompleteReturn() {
        BigDecimal[] rate = {new BigDecimal("2.00")};
        PatronPolicy policy = new PatronPolicy() {
            @Override
            public int getMaxActiveLoans() {
                return 3;
            }

            @Override
            public BigDecimal getDailyFineRate() {
                return rate[0];
            }
        };
        Library library = registeredLibrary(policy);
        Loan loan = library.borrowItem("book", "student", BORROW_DATE);
        LocalDate day = loan.getDueDate().plusDays(3);
        library.assessFine(loan.getId(), day);
        library.payFine(loan.getId(), new BigDecimal("2.00"));
        rate[0] = BigDecimal.ONE;

        assertThrows(InvalidFineStateException.class, () -> library.assessFine(loan.getId(), day));
        assertThrows(InvalidFineStateException.class, () -> library.returnItem(loan.getId(), day.plusDays(1)));
        assertSame(loan, library.getLoanHistory().get(0));
        assertEquals(new BigDecimal("4.00"), library.getOutstandingFine(loan.getId()));
        assertThrows(ItemUnavailableException.class, () -> library.borrowItem("book", "faculty", day));

        rate[0] = new BigDecimal("2.00");
        assertEquals(new BigDecimal("4.00"), library.assessFine(loan.getId(), day));
        assertEquals(new BigDecimal("0.00"), library.payFine(loan.getId(), new BigDecimal("4.00")));
    }

    @Test
    void returnedLoanRejectsInvalidFineDatesWithoutChangingFrozenBalance() {
        Library library = registeredLibrary(new FacultyPolicy());
        Loan original = library.borrowItem("book", "faculty", BORROW_DATE);
        Loan completed = library.returnItem(original.getId(), original.getDueDate().plusDays(1));

        for (LocalDate date : new LocalDate[] {null, BORROW_DATE.minusDays(1)}) {
            assertThrows(InvalidInputException.class, () -> library.calculateFine(original.getId(), date));
            assertThrows(InvalidInputException.class, () -> library.assessFine(original.getId(), date));
        }
        assertEquals(new BigDecimal("1.00"), library.getOutstandingFine(original.getId()));
        assertSame(completed, library.getLoanHistory().get(0));
        assertEquals(new BigDecimal("0.00"), library.payFine(original.getId(), BigDecimal.ONE));
        assertEquals(new BigDecimal("0.00"), library.assessFine(original.getId(), LocalDate.MAX));
    }

    @Test
    void zeroRateNeverCreatesDebtOrAllowsPayment() {
        PatronPolicy free = new PatronPolicy() {
            @Override
            public int getMaxActiveLoans() {
                return 3;
            }

            @Override
            public BigDecimal getDailyFineRate() {
                return BigDecimal.ZERO;
            }
        };
        Library library = registeredLibrary(free);
        Loan loan = library.borrowItem("book", "student", BORROW_DATE);

        assertEquals(new BigDecimal("0.00"), library.assessFine(loan.getId(), LocalDate.MAX));
        assertTrue(library.returnItem(loan.getId(), LocalDate.MAX).isReturned());
        assertThrows(InvalidFineStateException.class, () -> library.payFine(loan.getId(), BigDecimal.ONE));
        assertEquals(new BigDecimal("0.00"), library.getOutstandingFine(loan.getId()));
    }
}
