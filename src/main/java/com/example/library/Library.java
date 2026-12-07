package com.example.library;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Library {
    private final Map<String, LibraryItem> items = new HashMap<>();
    private final Map<String, Patron> patrons = new HashMap<>();
    private final List<Loan> loanHistory = new ArrayList<>();
    private static final BigDecimal ZERO_MONEY = new BigDecimal("0.00");
    private final Map<String, FineAccount> fineAccounts = new HashMap<>();

    private record FineAccount(LocalDate assessedThrough, BigDecimal assessed, BigDecimal paid) {
        BigDecimal outstanding() {
            return assessed.subtract(paid);
        }
    }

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
            } else if (loan.getItem().getId().equals(itemId) && borrowDate.isBefore(loan.getReturnDate())) {
                throw new InvalidInputException("Borrow date must not precede the item's previous return.");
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
                FineAccount account = assessedAccount(completed, returnDate);
                loanHistory.set(index, completed);
                fineAccounts.put(loanId, account);
                return completed;
            }
        }
        throw new LoanNotFoundException("Loan not found: " + loanId);
    }

    /** Calculates the total fine without changing the account or recording a charge. */
    public BigDecimal calculateFine(String loanId, LocalDate asOfDate) {
        return calculateFine(findLoan(loanId), asOfDate);
    }

    /** Records the cumulative fine, preserving payments, and returns the outstanding amount. */
    public BigDecimal assessFine(String loanId, LocalDate asOfDate) {
        FineAccount account = assessedAccount(findLoan(loanId), asOfDate);
        fineAccounts.put(loanId, account);
        return account.outstanding();
    }

    /** Returns the recorded balance; call assessFine to accrue an active loan through a date. */
    public BigDecimal getOutstandingFine(String loanId) {
        findLoan(loanId);
        FineAccount account = fineAccounts.get(loanId);
        return account == null ? ZERO_MONEY : account.outstanding();
    }

    public BigDecimal payFine(String loanId, BigDecimal amount) {
        findLoan(loanId);
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidPaymentException("Payment must be a positive TRY amount.");
        }
        BigDecimal payment;
        try {
            payment = amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new InvalidPaymentException("Payment must use whole kurus amounts.");
        }
        FineAccount account = fineAccounts.get(loanId);
        if (account == null || account.outstanding().signum() == 0) {
            throw new InvalidFineStateException("Loan has no assessed outstanding fine.");
        }
        if (payment.compareTo(account.outstanding()) > 0) {
            throw new OverpaymentException("Payment exceeds the outstanding fine.");
        }
        FineAccount updated = new FineAccount(account.assessedThrough(), account.assessed(),
                account.paid().add(payment));
        fineAccounts.put(loanId, updated);
        return updated.outstanding();
    }

    private Loan findLoan(String loanId) {
        validateId(loanId);
        for (Loan loan : loanHistory) {
            if (loan.getId().equals(loanId)) {
                return loan;
            }
        }
        throw new LoanNotFoundException("Loan not found: " + loanId);
    }

    private BigDecimal calculateFine(Loan loan, LocalDate asOfDate) {
        if (asOfDate == null || asOfDate.isBefore(loan.getBorrowDate())) {
            throw new InvalidInputException("Fine date must not be null or before borrowing.");
        }
        LocalDate end = loan.isReturned() ? loan.getReturnDate() : asOfDate;
        FineAccount frozen = fineAccounts.get(loan.getId());
        if (loan.isReturned() && frozen != null && end.equals(frozen.assessedThrough())) {
            return frozen.assessed();
        }
        BigDecimal rate = getPatronById(loan.getPatronId()).getDailyFineRate();
        if (rate == null || rate.signum() < 0) {
            throw new InvalidFineStateException("Daily fine rate must be non-null and non-negative.");
        }
        try {
            rate = rate.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new InvalidFineStateException("Daily fine rate must use whole kurus amounts.");
        }
        long days = Math.max(0, ChronoUnit.DAYS.between(loan.getDueDate(), end));
        return rate.multiply(BigDecimal.valueOf(days));
    }

    private FineAccount assessedAccount(Loan loan, LocalDate asOfDate) {
        BigDecimal total = calculateFine(loan, asOfDate);
        LocalDate through = loan.isReturned() ? loan.getReturnDate() : asOfDate;
        FineAccount previous = fineAccounts.get(loan.getId());
        if (previous != null && (through.isBefore(previous.assessedThrough())
                || total.compareTo(previous.assessed()) < 0)) {
            throw new InvalidFineStateException("Assessment cannot move backwards or reduce recorded charges.");
        }
        return new FineAccount(through, total, previous == null ? ZERO_MONEY : previous.paid());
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
