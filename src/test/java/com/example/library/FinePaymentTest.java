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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FinePaymentTest {
    private static final LocalDate BORROW_DATE = LocalDate.of(2024, 2, 20);
    private final Library library = new Library();

    private Loan borrow(PatronPolicy policy) {
        Patron patron = new Patron("patron", "Ada", policy);
        library.registerPatron(patron);
        library.addItem(new Book("book", "Book"));
        return library.borrowItem("book", "patron", BORROW_DATE);
    }

    private static BigDecimal money(String amount) {
        return new BigDecimal(amount);
    }

    static Stream<Arguments> boundaries() {
        return Stream.of(
                Arguments.of(new StudentPolicy(), -1, "0.00"),
                Arguments.of(new StudentPolicy(), 0, "0.00"),
                Arguments.of(new StudentPolicy(), 1, "2.00"),
                Arguments.of(new StudentPolicy(), 5, "10.00"),
                Arguments.of(new FacultyPolicy(), -1, "0.00"),
                Arguments.of(new FacultyPolicy(), 0, "0.00"),
                Arguments.of(new FacultyPolicy(), 1, "1.00"),
                Arguments.of(new FacultyPolicy(), 5, "5.00"));
    }

    @ParameterizedTest
    @MethodSource("boundaries")
    void calculatesPatronRatesAtDueDateBoundariesWithoutCharging(
            PatronPolicy policy, int daysAfterDue, String expected) {
        Loan loan = borrow(policy);

        assertEquals(money(expected), library.calculateFine(loan.getId(), loan.getDueDate().plusDays(daysAfterDue)));
        assertEquals(money("0.00"), library.getOutstandingFine(loan.getId()));
        assertSame(loan, library.getLoanHistory().get(0));
    }

    @Test
    void repeatedAssessmentChargesOnlyNewlyAccruedDaysAndPreservesPayments() {
        Loan loan = borrow(new StudentPolicy());
        LocalDate day = loan.getDueDate().plusDays(2);

        assertEquals(money("4.00"), library.assessFine(loan.getId(), day));
        assertEquals(money("4.00"), library.assessFine(loan.getId(), day));
        assertEquals(money("2.50"), library.payFine(loan.getId(), money("1.50")));
        assertEquals(money("2.50"), library.assessFine(loan.getId(), day));
        assertEquals(money("4.50"), library.assessFine(loan.getId(), day.plusDays(1)));
        assertEquals(money("4.50"), library.getOutstandingFine(loan.getId()));
    }

    @Test
    void supportsPartialAndFullPaymentsAndDoesNotRechargeSettledDays() {
        Loan loan = borrow(new FacultyPolicy());
        LocalDate day = loan.getDueDate().plusDays(5);
        library.assessFine(loan.getId(), day);

        assertEquals(money("2.75"), library.payFine(loan.getId(), money("2.250")));
        assertEquals(money("0.00"), library.payFine(loan.getId(), money("2.75")));
        assertEquals(money("0.00"), library.assessFine(loan.getId(), day));
        assertThrows(InvalidFineStateException.class, () -> library.payFine(loan.getId(), money("0.01")));
        assertEquals(money("1.00"), library.assessFine(loan.getId(), day.plusDays(1)));
        assertEquals(money("0.00"), library.payFine(loan.getId(), BigDecimal.ONE));
    }

    @Test
    void returnAssessesAndFreezesFineAndPreservesEarlierPayments() {
        Loan loan = borrow(new StudentPolicy());
        LocalDate day = loan.getDueDate().plusDays(2);
        library.assessFine(loan.getId(), day);
        library.payFine(loan.getId(), money("1.00"));

        Loan returned = library.returnItem(loan.getId(), day.plusDays(1));

        assertTrue(returned.isReturned());
        assertEquals(money("5.00"), library.getOutstandingFine(loan.getId()));
        assertEquals(money("6.00"), library.calculateFine(loan.getId(), LocalDate.MAX));
        assertEquals(money("6.00"), library.calculateFine(loan.getId(), BORROW_DATE));
        assertEquals(money("5.00"), library.assessFine(loan.getId(), LocalDate.MAX));
        assertEquals(money("0.00"), library.payFine(loan.getId(), money("5.00")));
        assertEquals(money("0.00"), library.assessFine(loan.getId(), day.plusYears(1)));
        assertSame(returned, library.getLoanHistory().get(0));
    }

    @Test
    void earlyReturnHasNoFineAndCannotBePaid() {
        Loan loan = borrow(new StudentPolicy());
        library.returnItem(loan.getId(), BORROW_DATE);

        assertEquals(money("0.00"), library.calculateFine(loan.getId(), LocalDate.MAX));
        assertEquals(money("0.00"), library.assessFine(loan.getId(), LocalDate.MAX));
        assertThrows(InvalidFineStateException.class, () -> library.payFine(loan.getId(), BigDecimal.ONE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "0.001", "1.999"})
    void rejectsInvalidPaymentAmountsWithoutChangingBalance(String value) {
        Loan loan = borrow(new StudentPolicy());
        library.assessFine(loan.getId(), loan.getDueDate().plusDays(2));
        List<Loan> history = library.getLoanHistory();

        assertInstanceOf(LibraryException.class, assertThrows(InvalidPaymentException.class,
                () -> library.payFine(loan.getId(), new BigDecimal(value))));

        assertEquals(money("4.00"), library.getOutstandingFine(loan.getId()));
        assertEquals(history, library.getLoanHistory());
        assertEquals(money("0.00"), library.payFine(loan.getId(), money("4.00")));
    }

    @Test
    void rejectsNullPaymentAndOverpaymentWithoutRecordingEither() {
        Loan loan = borrow(new FacultyPolicy());
        library.assessFine(loan.getId(), loan.getDueDate().plusDays(2));

        assertThrows(InvalidPaymentException.class, () -> library.payFine(loan.getId(), null));
        LibraryException exception = assertThrows(OverpaymentException.class,
                () -> library.payFine(loan.getId(), money("2.01")));
        assertEquals("Payment exceeds the outstanding fine.", exception.getMessage());
        assertEquals(money("2.00"), library.getOutstandingFine(loan.getId()));
        assertEquals(money("0.00"), library.payFine(loan.getId(), money("2.00")));
    }

    @Test
    void paymentRequiresAnAssessedPositiveBalance() {
        Loan loan = borrow(new StudentPolicy());
        library.calculateFine(loan.getId(), loan.getDueDate().plusDays(5));

        assertThrows(InvalidFineStateException.class, () -> library.payFine(loan.getId(), BigDecimal.ONE));
        assertEquals(money("0.00"), library.getOutstandingFine(loan.getId()));
        library.assessFine(loan.getId(), loan.getDueDate());
        assertThrows(InvalidFineStateException.class, () -> library.payFine(loan.getId(), BigDecimal.ONE));
    }

    @Test
    void invalidFineDatesAndBackwardsAssessmentPreserveLedgerAndLoanState() {
        Loan loan = borrow(new StudentPolicy());
        LocalDate day = loan.getDueDate().plusDays(2);
        library.assessFine(loan.getId(), day);
        library.payFine(loan.getId(), BigDecimal.ONE);

        for (LocalDate invalid : new LocalDate[] {null, BORROW_DATE.minusDays(1)}) {
            assertThrows(InvalidInputException.class, () -> library.calculateFine(loan.getId(), invalid));
            assertThrows(InvalidInputException.class, () -> library.assessFine(loan.getId(), invalid));
        }
        assertThrows(InvalidFineStateException.class, () -> library.assessFine(loan.getId(), day.minusDays(1)));
        assertThrows(InvalidFineStateException.class, () -> library.returnItem(loan.getId(), day.minusDays(1)));
        assertEquals(money("3.00"), library.getOutstandingFine(loan.getId()));
        assertSame(loan, library.getLoanHistory().get(0));
        assertFalse(loan.isReturned());
        assertThrows(ItemUnavailableException.class,
                () -> library.borrowItem("book", "patron", day));
        // Historical calculation is a query and does not roll the ledger backwards.
        assertEquals(money("2.00"), library.calculateFine(loan.getId(), day.minusDays(1)));
        assertEquals(money("3.00"), library.getOutstandingFine(loan.getId()));
        library.returnItem(loan.getId(), day);
        assertEquals(money("3.00"), library.getOutstandingFine(loan.getId()));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rejectsInvalidLoanIdsForAllFineOperations(String id) {
        Loan loan = borrow(new StudentPolicy());

        assertThrows(InvalidInputException.class, () -> library.calculateFine(id, BORROW_DATE));
        assertThrows(InvalidInputException.class, () -> library.assessFine(id, BORROW_DATE));
        assertThrows(InvalidInputException.class, () -> library.getOutstandingFine(id));
        assertThrows(InvalidInputException.class, () -> library.payFine(id, BigDecimal.ONE));
        assertEquals(money("0.00"), library.getOutstandingFine(loan.getId()));
    }

    @Test
    void rejectsUnknownAndStandaloneLoansForAllFineOperations() {
        Loan loan = borrow(new StudentPolicy());
        Loan standalone = new Loan(loan.getItem(), loan.getPatronId(), BORROW_DATE);
        for (String id : List.of("missing", standalone.getId())) {
            assertThrows(LoanNotFoundException.class, () -> library.calculateFine(id, BORROW_DATE));
            assertThrows(LoanNotFoundException.class, () -> library.assessFine(id, BORROW_DATE));
            assertThrows(LoanNotFoundException.class, () -> library.getOutstandingFine(id));
            assertThrows(LoanNotFoundException.class, () -> library.payFine(id, BigDecimal.ONE));
        }
        assertEquals(money("0.00"), library.getOutstandingFine(loan.getId()));
        assertEquals(List.of(loan), library.getLoanHistory());
    }

    @Test
    void reborrowingHasASeparateBalanceAndPreservesOldDebtAndPayments() {
        Loan first = borrow(new FacultyPolicy());
        LocalDate returnedOn = first.getDueDate().plusDays(2);
        library.returnItem(first.getId(), returnedOn);
        library.payFine(first.getId(), BigDecimal.ONE);
        Loan second = library.borrowItem("book", "patron", returnedOn);

        assertEquals(money("1.00"), library.getOutstandingFine(first.getId()));
        assertEquals(money("0.00"), library.getOutstandingFine(second.getId()));
        library.assessFine(second.getId(), second.getDueDate().plusDays(3));
        library.payFine(first.getId(), BigDecimal.ONE);
        assertEquals(money("0.00"), library.getOutstandingFine(first.getId()));
        assertEquals(money("3.00"), library.getOutstandingFine(second.getId()));
        assertEquals(2, library.getLoanHistory().size());
    }

    @Test
    void usesLongDayCountsAndExactDecimalArithmeticForExtremeDates() {
        Loan loan = borrow(new FacultyPolicy());
        BigDecimal expected = BigDecimal.valueOf(
                java.time.temporal.ChronoUnit.DAYS.between(loan.getDueDate(), LocalDate.MAX)).setScale(2);

        assertEquals(expected, library.assessFine(loan.getId(), LocalDate.MAX));
        assertEquals(money("0.00"), library.payFine(loan.getId(), expected));
    }

    private static PatronPolicy ratePolicy(BigDecimal[] rate) {
        return new PatronPolicy() {
            @Override
            public int getMaxActiveLoans() {
                return 3;
            }

            @Override
            public BigDecimal getDailyFineRate() {
                return rate[0];
            }
        };
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "-1.00", "0.001"})
    void invalidPolicyRatesCannotChangeLedgerOrCompleteReturn(String value) {
        BigDecimal[] rate = {money("2.00")};
        Loan loan = borrow(ratePolicy(rate));
        LocalDate day = loan.getDueDate().plusDays(1);
        library.assessFine(loan.getId(), day);
        rate[0] = value.equals("null") ? null : new BigDecimal(value);

        assertThrows(InvalidFineStateException.class, () -> library.calculateFine(loan.getId(), day));
        assertThrows(InvalidFineStateException.class, () -> library.assessFine(loan.getId(), day));
        assertThrows(InvalidFineStateException.class, () -> library.returnItem(loan.getId(), day.plusDays(1)));
        assertSame(loan, library.getLoanHistory().get(0));
        assertEquals(money("2.00"), library.getOutstandingFine(loan.getId()));
    }

    @Test
    void returnedFineRemainsFrozenEvenIfCustomPolicyLaterChanges() {
        BigDecimal[] rate = {money("2.00")};
        Loan loan = borrow(ratePolicy(rate));
        LocalDate returnedOn = loan.getDueDate().plusDays(2);
        library.returnItem(loan.getId(), returnedOn);
        rate[0] = money("10.00");

        assertEquals(money("4.00"), library.calculateFine(loan.getId(), LocalDate.MAX));
        assertEquals(money("4.00"), library.assessFine(loan.getId(), LocalDate.MAX));
        assertEquals(money("0.00"), library.payFine(loan.getId(), money("4.00")));
        assertEquals(money("0.00"), library.assessFine(loan.getId(), LocalDate.MAX));
    }
}
