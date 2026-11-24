package com.example.library;

public abstract class LibraryItem {
    private final String id;
    private final String title;

    protected LibraryItem(String id, String title) {
        if (id == null || id.isBlank()) {
            throw new InvalidInputException("Item ID must not be null or blank.");
        }
        if (title == null || title.isBlank()) {
            throw new InvalidInputException("Title must not be null or blank.");
        }
        this.id = id;
        this.title = title;
    }

    public final String getId() {
        return id;
    }

    public final String getTitle() {
        return title;
    }

    public abstract int getLoanPeriodDays();
}
