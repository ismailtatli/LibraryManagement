package com.example.library;

import java.math.BigDecimal;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatronPolicyTest {
    static Stream<Arguments> policies() {
        return Stream.of(
                Arguments.of(new StudentPolicy(), 3, new BigDecimal("2.00")),
                Arguments.of(new FacultyPolicy(), 5, new BigDecimal("1.00")));
    }

    @ParameterizedTest
    @MethodSource("policies")
    void providesProjectDefinedLimitsAndExactDecimalRates(
            PatronPolicy policy, int expectedLimit, BigDecimal expectedRate) {
        assertEquals(expectedLimit, policy.getMaxActiveLoans());
        assertEquals(expectedRate, policy.getDailyFineRate());
    }

    @ParameterizedTest
    @MethodSource("policies")
    void checksCapacityBelowAtAndAboveLimit(
            PatronPolicy policy, int limit, BigDecimal ignoredRate) {
        for (int count = 0; count < limit; count++) {
            assertTrue(policy.canBorrow(count));
        }
        assertFalse(policy.canBorrow(limit));
        assertFalse(policy.canBorrow(limit + 1));
        assertFalse(policy.canBorrow(Integer.MAX_VALUE));
    }

    @ParameterizedTest
    @MethodSource("policies")
    void rejectsNegativeActiveLoanCounts(
            PatronPolicy policy, int ignoredLimit, BigDecimal ignoredRate) {
        assertThrows(InvalidInputException.class, () -> policy.canBorrow(-1));
        assertThrows(InvalidInputException.class, () -> policy.canBorrow(Integer.MIN_VALUE));
    }
}
