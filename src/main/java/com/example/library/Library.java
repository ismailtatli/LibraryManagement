package com.example.library;

import java.util.HashMap;
import java.util.Map;

public final class Library {
    private final Map<String, LibraryItem> items = new HashMap<>();
    private final Map<String, Patron> patrons = new HashMap<>();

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

    private static void validateId(String id) {
        if (id == null || id.isBlank()) {
            throw new InvalidInputException("Lookup ID must not be null or blank.");
        }
    }
}
