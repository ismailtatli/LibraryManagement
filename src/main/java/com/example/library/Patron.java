package com.example.library;

import java.math.BigDecimal;

public final class Patron {
    private final String id;
    private final String name;
    private final PatronPolicy policy;

    public Patron(String id, String name, PatronPolicy policy) {
        if (id == null || id.isBlank()) {
            throw new InvalidInputException("Patron ID must not be null or blank.");
        }
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Patron name must not be null or blank.");
        }
        if (policy == null) {
            throw new InvalidInputException("Patron policy must not be null.");
        }
        this.id = id;
        this.name = name;
        this.policy = policy;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getMaxActiveLoans() {
        return policy.getMaxActiveLoans();
    }

    public BigDecimal getDailyFineRate() {
        return policy.getDailyFineRate();
    }

    public boolean canBorrow(int activeLoanCount) {
        if (activeLoanCount < 0) {
            throw new InvalidInputException("Active loan count must not be negative.");
        }
        return policy.canBorrow(activeLoanCount);
    }
}
