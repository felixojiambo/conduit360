package com.conduit360.daraja.vault;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CredentialNamesTest {

    @Test
    void acceptsLowercaseDotSeparatedNames() {
        assertEquals("daraja.consumer-key", CredentialNames.requireValid("daraja.consumer-key"));
        assertEquals("a".repeat(120), CredentialNames.requireValid("a".repeat(120)));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "Daraja.key", ".key", "key.", "a..b", "../a", "a/b", "a\\b", "a b",
        "a.b\n"})
    void rejectsEverythingElse(String name) {
        assertThrows(IllegalArgumentException.class, () -> CredentialNames.requireValid(name));
    }

    @Test
    void rejectsNamesLongerThanTheColumn() {
        assertThrows(IllegalArgumentException.class,
            () -> CredentialNames.requireValid("a".repeat(121)));
    }
}
