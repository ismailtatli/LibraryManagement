package com.example.library;

import java.math.BigDecimal;

/** Patron-type rules. Fine rates are expressed in TRY per day. */
public interface PatronPolicy {
    int getMaxActiveLoans();

    BigDecimal getDailyFineRate();

    /** Checks capacity only; does not create a loan or track active loans. */
    default boolean canBorrow(int activeLoanCount) {
        if (activeLoanCount < 0) {
            throw new InvalidInputException("Active loan count must not be negative.");
        }
        return activeLoanCount < getMaxActiveLoans();
    }
}
