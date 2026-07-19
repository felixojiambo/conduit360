package com.conduit360.common.logging;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogSanitizerTest {

    @Test
    void nullBecomesEmptyString() {
        assertEquals("", LogSanitizer.sanitize(null));
    }

    @Test
    void trimsWhitespace() {
        assertEquals("hello", LogSanitizer.sanitize("  hello  "));
    }

    @Test
    void capsAtTwoThousandCharacters() {
        String longInput = "x".repeat(5000);
        String result = LogSanitizer.sanitize(longInput);
        assertEquals(2000, result.length());
        assertTrue(longInput.startsWith(result));
    }
}
