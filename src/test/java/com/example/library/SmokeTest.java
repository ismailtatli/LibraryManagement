package com.example.library;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Temporary test verifying that Maven discovers and runs JUnit 5 tests.
class SmokeTest {
    @Test
    void runsOnJava17() {
        assertEquals(17, Runtime.version().feature());
    }
}
