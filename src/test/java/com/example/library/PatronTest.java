package com.example.library;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatronTest {
    static Stream<PatronPolicy> policies() {
        return Stream.of(new StudentPolicy(), new FacultyPolicy());
    }

    @ParameterizedTest
    @MethodSource("policies")
    void preservesIdentityAndDelegatesPolicyRules(PatronPolicy policy) {
        Patron patron = new Patron(" patron-1 ", " Ada Lovelace ", policy);

        assertEquals(" patron-1 ", patron.getId());
        assertEquals(" Ada Lovelace ", patron.getName());
        assertEquals(policy.getMaxActiveLoans(), patron.getMaxActiveLoans());
        assertEquals(policy.getDailyFineRate(), patron.getDailyFineRate());
        assertTrue(patron.canBorrow(policy.getMaxActiveLoans() - 1));
        assertFalse(patron.canBorrow(policy.getMaxActiveLoans()));
        assertThrows(InvalidInputException.class, () -> patron.canBorrow(-1));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rejectsInvalidId(String id) {
        assertThrows(InvalidInputException.class,
                () -> new Patron(id, "Ada", new StudentPolicy()));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rejectsInvalidName(String name) {
        assertThrows(InvalidInputException.class,
                () -> new Patron("patron-1", name, new FacultyPolicy()));
    }

    @Test
    void rejectsNullPolicy() {
        assertThrows(InvalidInputException.class, () -> new Patron("patron-1", "Ada", null));
    }

    @Test
    void delegatesToSuppliedStrategyWithoutDependingOnConcreteType() {
        PatronPolicy customPolicy = new PatronPolicy() {
            @Override
            public int getMaxActiveLoans() {
                return 2;
            }

            @Override
            public BigDecimal getDailyFineRate() {
                return new BigDecimal("0.50");
            }

            @Override
            public boolean canBorrow(int activeLoanCount) {
                return false;
            }
        };
        Patron patron = new Patron("patron-1", "Ada", customPolicy);

        assertEquals(2, patron.getMaxActiveLoans());
        assertEquals(new BigDecimal("0.50"), patron.getDailyFineRate());
        assertFalse(patron.canBorrow(0));
    }

    @ParameterizedTest
    @MethodSource("policies")
    void providesIdCompatibleWithExistingLoanModel(PatronPolicy policy) {
        Patron patron = new Patron("patron-1", "Ada", policy);
        Book book = new Book("book-1", "A Book");
        Loan loan = new Loan(book, patron.getId(), LocalDate.of(2026, 11, 26));

        assertEquals(patron.getId(), loan.getPatronId());
        assertSame(book, loan.getItem());
        assertEquals(LocalDate.of(2026, 12, 10), loan.getDueDate());
    }
}
