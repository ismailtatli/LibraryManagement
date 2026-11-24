package com.example.library;

import java.time.DateTimeException;
import java.time.LocalDate;

public final class Loan {
    private final LibraryItem item;
    private final String patronId;
    private final LocalDate borrowDate;
    private final LocalDate dueDate;
    // Null means outstanding. Return behavior will be added in a later stage.
    private LocalDate returnDate;

    public Loan(LibraryItem item, String patronId, LocalDate borrowDate) {
        if (item == null) {
            throw new InvalidInputException("Item must not be null.");
        }
        if (patronId == null || patronId.isBlank()) {
            throw new InvalidInputException("Patron ID must not be null or blank.");
        }
        if (borrowDate == null) {
            throw new InvalidInputException("Borrow date must not be null.");
        }
        int loanPeriodDays = item.getLoanPeriodDays();
        if (loanPeriodDays <= 0) {
            throw new InvalidInputException("Loan period must be positive.");
        }
        this.item = item;
        this.patronId = patronId;
        this.borrowDate = borrowDate;
        try {
            this.dueDate = borrowDate.plusDays(loanPeriodDays);
        } catch (DateTimeException exception) {
            throw new InvalidInputException("Borrow date produces a due date outside the supported range.");
        }
    }

    public LibraryItem getItem() {
        return item;
    }

    public String getPatronId() {
        return patronId;
    }

    public LocalDate getBorrowDate() {
        return borrowDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    /** Returns null while the loan is outstanding. */
    public LocalDate getReturnDate() {
        return returnDate;
    }

    public boolean isReturned() {
        return returnDate != null;
    }
}
