package com.example.library;

import java.util.function.BiFunction;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LibraryItemTest {
    static Stream<Arguments> itemTypes() {
        return Stream.of(
                Arguments.of((BiFunction<String, String, LibraryItem>) Book::new, 14),
                Arguments.of((BiFunction<String, String, LibraryItem>) Dvd::new, 7),
                Arguments.of((BiFunction<String, String, LibraryItem>) Magazine::new, 3));
    }

    @ParameterizedTest
    @MethodSource("itemTypes")
    void preservesIdentityAndProvidesProjectDefinedPeriod(
            BiFunction<String, String, LibraryItem> factory, int expectedDays) {
        LibraryItem item = factory.apply("item-1", "A Title");

        assertEquals("item-1", item.getId());
        assertEquals("A Title", item.getTitle());
        assertEquals(expectedDays, item.getLoanPeriodDays());
    }

    @ParameterizedTest
    @MethodSource("itemTypes")
    void rejectsNullEmptyAndWhitespaceIdentityFields(
            BiFunction<String, String, LibraryItem> factory, int ignoredDays) {
        for (String invalid : new String[] {null, "", " ", "\t\n"}) {
            assertThrows(InvalidInputException.class, () -> factory.apply(invalid, "Title"));
            assertThrows(InvalidInputException.class, () -> factory.apply("item-1", invalid));
        }
    }
}
