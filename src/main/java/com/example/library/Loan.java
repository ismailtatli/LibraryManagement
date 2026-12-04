package com.example.library;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.UUID;

public final class Loan {
    private final String id;
    private final LibraryItem item;
    private final String patronId;
    private final LocalDate borrowDate;
    private final LocalDate dueDate;
    private final LocalDate returnDate;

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
        this.id = UUID.randomUUID().toString();
        this.returnDate = null;
        this.item = item;
        this.patronId = patronId;
        this.borrowDate = borrowDate;
        try {
            this.dueDate = borrowDate.plusDays(loanPeriodDays);
        } catch (DateTimeException exception) {
            throw new InvalidInputException("Borrow date produces a due date outside the supported range.");
        }
    }

    private Loan(Loan original, LocalDate returnDate) {
        this.id = original.id;
        this.item = original.item;
        this.patronId = original.patronId;
        this.borrowDate = original.borrowDate;
        this.dueDate = original.dueDate;
        this.returnDate = returnDate;
    }

    /** Creates a completed snapshot without modifying this loan. */
    Loan returnedOn(LocalDate date) {
        if (isReturned()) {
            throw new AlreadyReturnedException("Loan is already returned: " + id);
        }
        if (date == null || date.isBefore(borrowDate)) {
            throw new InvalidReturnException("Return date must not be null or before the borrow date.");
        }
        return new Loan(this, date);
    }

    public String getId() {
        return id;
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
