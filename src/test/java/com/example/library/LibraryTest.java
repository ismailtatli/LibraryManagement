package com.example.library;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LibraryTest {
    private final Library library = new Library();
    private final Book book = new Book("item-1", "A Book");
    private final Dvd dvd = new Dvd("item-2", "A DVD");
    private final Patron student = new Patron("patron-1", "Ada", new StudentPolicy());
    private final Patron faculty = new Patron("patron-2", "Grace", new FacultyPolicy());

    private void registerRecords() {
        library.addItem(book);
        library.addItem(dvd);
        library.registerPatron(student);
        library.registerPatron(faculty);
    }

    private void assertRecordsUnchanged() {
        assertSame(book, library.getItemById(book.getId()));
        assertSame(dvd, library.getItemById(dvd.getId()));
        assertSame(student, library.getPatronById(student.getId()));
        assertSame(faculty, library.getPatronById(faculty.getId()));
    }

    @Test
    void registersAndLooksUpAllItemTypesAndPatronPolicies() {
        registerRecords();
        Magazine magazine = new Magazine("item-3", "A Magazine");
        library.addItem(magazine);

        assertRecordsUnchanged();
        assertSame(magazine, library.getItemById(magazine.getId()));
    }

    static Stream<LibraryItem> duplicateItems() {
        return Stream.of(new Book("item-1", "Another Book"),
                new Dvd("item-1", "Another DVD"),
                new Magazine("item-1", "Another Magazine"));
    }

    @ParameterizedTest
    @MethodSource("duplicateItems")
    void rejectsDuplicateItemIdsAcrossTypesWithoutReplacingRecords(LibraryItem duplicate) {
        registerRecords();

        assertThrows(DuplicateIdException.class, () -> library.addItem(duplicate));

        assertRecordsUnchanged();
    }

    @Test
    void rejectsDuplicatePatronIdAcrossPoliciesWithoutReplacingRecords() {
        registerRecords();
        Patron duplicate = new Patron(student.getId(), "Another Patron", new FacultyPolicy());

        assertThrows(DuplicateIdException.class, () -> library.registerPatron(duplicate));

        assertRecordsUnchanged();
    }

    @Test
    void rejectsRegisteringTheSameObjectsTwice() {
        registerRecords();

        assertThrows(DuplicateIdException.class, () -> library.addItem(book));
        assertThrows(DuplicateIdException.class, () -> library.registerPatron(student));

        assertRecordsUnchanged();
    }

    @Test
    void rejectsNullRegistrationsAndPreservesRecords() {
        registerRecords();

        assertThrows(InvalidInputException.class, () -> library.addItem(null));
        assertThrows(InvalidInputException.class, () -> library.registerPatron(null));

        assertRecordsUnchanged();
        library.addItem(new Magazine("item-3", "A Magazine"));
        assertSame(book, library.getItemById(book.getId()));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rejectsInvalidLookupIdsAndPreservesRecords(String id) {
        registerRecords();

        assertThrows(InvalidInputException.class, () -> library.getItemById(id));
        assertThrows(InvalidInputException.class, () -> library.getPatronById(id));

        assertRecordsUnchanged();
    }

    @Test
    void missingLookupsThrowAndDoNotCreateRecords() {
        assertThrows(RecordNotFoundException.class, () -> library.getItemById("item-1"));
        assertThrows(RecordNotFoundException.class, () -> library.getPatronById("patron-1"));

        registerRecords();
        assertThrows(RecordNotFoundException.class, () -> library.getItemById("missing"));
        assertThrows(RecordNotFoundException.class, () -> library.getPatronById("missing"));
        assertRecordsUnchanged();

        Book newItem = new Book("missing", "New Book");
        Patron newPatron = new Patron("missing", "New Patron", new StudentPolicy());
        library.addItem(newItem);
        library.registerPatron(newPatron);
        assertSame(newItem, library.getItemById("missing"));
        assertSame(newPatron, library.getPatronById("missing"));
    }

    @Test
    void keepsItemAndPatronIdNamespacesSeparate() {
        library.addItem(book);
        assertThrows(RecordNotFoundException.class, () -> library.getPatronById(book.getId()));
        Patron patron = new Patron(book.getId(), "Ada", new StudentPolicy());
        library.registerPatron(patron);

        assertSame(book, library.getItemById(book.getId()));
        assertSame(patron, library.getPatronById(book.getId()));
    }

    @Test
    void preservesExactIdsWithoutTrimmingOrChangingCase() {
        Book plain = new Book("id", "Plain");
        Book uppercase = new Book("ID", "Uppercase");
        Book spaced = new Book(" id ", "Spaced");
        library.addItem(plain);
        library.addItem(uppercase);
        library.addItem(spaced);

        assertSame(plain, library.getItemById("id"));
        assertSame(uppercase, library.getItemById("ID"));
        assertSame(spaced, library.getItemById(" id "));
    }

    @Test
    void libraryInstancesHaveIndependentRecords() {
        registerRecords();
        Library otherLibrary = new Library();

        assertThrows(RecordNotFoundException.class, () -> otherLibrary.getItemById(book.getId()));
        assertThrows(RecordNotFoundException.class, () -> otherLibrary.getPatronById(student.getId()));
        assertRecordsUnchanged();
    }
}
