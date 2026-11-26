package com.example.library;

import java.math.BigDecimal;

/** Project-defined faculty limits and daily fine rate in TRY. */
public final class FacultyPolicy implements PatronPolicy {
    private static final BigDecimal DAILY_FINE_RATE = new BigDecimal("1.00");

    @Override
    public int getMaxActiveLoans() {
        return 5;
    }

    @Override
    public BigDecimal getDailyFineRate() {
        return DAILY_FINE_RATE;
    }
}
