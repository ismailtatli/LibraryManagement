package com.example.library;

import java.math.BigDecimal;

/** Project-defined student limits and daily fine rate in TRY. */
public final class StudentPolicy implements PatronPolicy {
    private static final BigDecimal DAILY_FINE_RATE = new BigDecimal("2.00");

    @Override
    public int getMaxActiveLoans() {
        return 3;
    }

    @Override
    public BigDecimal getDailyFineRate() {
        return DAILY_FINE_RATE;
    }
}
