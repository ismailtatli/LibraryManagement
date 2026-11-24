package com.example.library;

public final class Magazine extends LibraryItem {
    public Magazine(String id, String title) {
        super(id, title);
    }

    @Override
    public int getLoanPeriodDays() {
        return 3;
    }
}
