package com.example.library;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Library {
    private final Map<String, LibraryItem> items = new HashMap<>();
    private final Map<String, Patron> patrons = new HashMap<>();
    private final List<Loan> loanHistory = new ArrayList<>();

    public void addItem(LibraryItem item) {
        if (item == null) {
            throw new InvalidInputException("Item must not be null.");
        }
        if (items.putIfAbsent(item.getId(), item) != null) {
            throw new DuplicateIdException("Item ID is already registered: " + item.getId());
        }
    }

    public void registerPatron(Patron patron) {
        if (patron == null) {
            throw new InvalidInputException("Patron must not be null.");
        }
        if (patrons.putIfAbsent(patron.getId(), patron) != null) {
            throw new DuplicateIdException("Patron ID is already registered: " + patron.getId());
        }
    }

    public LibraryItem getItemById(String id) {
        validateId(id);
        LibraryItem item = items.get(id);
        if (item == null) {
            throw new RecordNotFoundException("Item not found: " + id);
        }
        return item;
    }

    public Patron getPatronById(String id) {
        validateId(id);
        Patron patron = patrons.get(id);
        if (patron == null) {
            throw new RecordNotFoundException("Patron not found: " + id);
        }
        return patron;
    }

    public Loan borrowItem(String itemId, String patronId, LocalDate borrowDate) {
        LibraryItem item = getItemById(itemId);
        Patron patron = getPatronById(patronId);
        validateBorrowDate(item, borrowDate);

        int activeLoanCount = 0;
        for (Loan loan : loanHistory) {
            if (!loan.isReturned()) {
                if (loan.getItem().getId().equals(itemId)) {
                    throw new ItemUnavailableException("Item is already on loan: " + itemId);
                }
                if (loan.getPatronId().equals(patronId)) {
                    activeLoanCount++;
                }
            }
        }
        if (activeLoanCount >= patron.getMaxActiveLoans() || !patron.canBorrow(activeLoanCount)) {
            throw new LoanLimitExceededException("Active loan limit reached for patron: " + patronId);
        }

        Loan loan = new Loan(item, patronId, borrowDate);
        loanHistory.add(loan);
        return loan;
    }

    /** Completes the identified loan and returns its immutable completed snapshot. */
    public Loan returnItem(String loanId, LocalDate returnDate) {
        if (loanId == null || loanId.isBlank()) {
            throw new InvalidReturnException("Loan ID must not be null or blank.");
        }
        for (int index = 0; index < loanHistory.size(); index++) {
            Loan loan = loanHistory.get(index);
            if (loan.getId().equals(loanId)) {
                Loan completed = loan.returnedOn(returnDate);
                loanHistory.set(index, completed);
                return completed;
            }
        }
        throw new LoanNotFoundException("Loan not found: " + loanId);
    }

    /** Returns an unmodifiable snapshot; creating a standalone Loan does not register it. */
    public List<Loan> getLoanHistory() {
        return List.copyOf(loanHistory);
    }

    private static void validateBorrowDate(LibraryItem item, LocalDate borrowDate) {
        if (borrowDate == null) {
            throw new InvalidInputException("Borrow date must not be null.");
        }
        int days = item.getLoanPeriodDays();
        if (days <= 0) {
            throw new InvalidInputException("Loan period must be positive.");
        }
        try {
            borrowDate.plusDays(days);
        } catch (DateTimeException exception) {
            throw new InvalidInputException("Borrow date produces a due date outside the supported range.");
        }
    }

    private static void validateId(String id) {
        if (id == null || id.isBlank()) {
            throw new InvalidInputException("Lookup ID must not be null or blank.");
        }
    }
}
