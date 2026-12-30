package com.conduit360.daraja.vault;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnvelopeCryptoTest {

    private static final String NAME = "test.secret";
    private static final byte[] PLAINTEXT =
        "throwaway-plaintext".getBytes(StandardCharsets.US_ASCII);

    private final byte[] masterKey = randomKey();
    private final EnvelopeCrypto crypto = new EnvelopeCrypto(masterKey);

    @Test
    void roundTripReturnsOriginalBytes() {
        assertArrayEquals(PLAINTEXT, crypto.decrypt(NAME, crypto.encrypt(NAME, PLAINTEXT)));
    }

    @Test
    void base64KeyOpensWhatTheRawKeySealed() {
        EnvelopeCrypto fromBase64 =
            EnvelopeCrypto.fromBase64Key(Base64.getEncoder().encodeToString(masterKey));
        assertArrayEquals(PLAINTEXT, fromBase64.decrypt(NAME, crypto.encrypt(NAME, PLAINTEXT)));
    }

    @Test
    void differentMasterKeyThrows() {
        SealedSecret sealed = crypto.encrypt(NAME, PLAINTEXT);
        EnvelopeCrypto other = new EnvelopeCrypto(randomKey());
        assertThrows(VaultException.class, () -> other.decrypt(NAME, sealed));
    }

    @Test
    void flippingAnyByteOfAnyPartThrows() {
        SealedSecret sealed = crypto.encrypt(NAME, PLAINTEXT);
        for (int i = 0; i < sealed.ciphertext().length; i++) {
            assertTampered(new SealedSecret(
                flip(sealed.ciphertext(), i), sealed.dekWrapped(), sealed.iv()));
        }
        for (int i = 0; i < sealed.dekWrapped().length; i++) {
            assertTampered(new SealedSecret(
                sealed.ciphertext(), flip(sealed.dekWrapped(), i), sealed.iv()));
        }
        for (int i = 0; i < sealed.iv().length; i++) {
            assertTampered(new SealedSecret(
                sealed.ciphertext(), sealed.dekWrapped(), flip(sealed.iv(), i)));
        }
    }

    @Test
    void truncatedPartsThrow() {
        SealedSecret sealed = crypto.encrypt(NAME, PLAINTEXT);
        assertTampered(new SealedSecret(new byte[0], sealed.dekWrapped(), sealed.iv()));
        assertTampered(new SealedSecret(sealed.ciphertext(), new byte[0], sealed.iv()));
        assertTampered(new SealedSecret(sealed.ciphertext(), sealed.dekWrapped(), new byte[0]));
    }

    @Test
    void entryMovedToAnotherNameThrows() {
        SealedSecret sealed = crypto.encrypt(NAME, PLAINTEXT);
        assertThrows(VaultException.class, () -> crypto.decrypt("test.other", sealed));
    }

    @Test
    void samePlaintextNeverSealsTheSameWay() {
        SealedSecret first = crypto.encrypt(NAME, PLAINTEXT);
        SealedSecret second = crypto.encrypt(NAME, PLAINTEXT);
        assertFalse(Arrays.equals(first.ciphertext(), second.ciphertext()));
        assertFalse(Arrays.equals(first.iv(), second.iv()));
        assertFalse(Arrays.equals(first.dekWrapped(), second.dekWrapped()));
    }

    @Test
    void badMasterKeysAreRejectedWithoutEchoingThem() {
        assertThrows(IllegalArgumentException.class, () -> new EnvelopeCrypto(new byte[16]));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> EnvelopeCrypto.fromBase64Key("not*base64"));
        assertFalse(e.getMessage().contains("*"));
    }

    private void assertTampered(SealedSecret sealed) {
        assertThrows(VaultException.class, () -> crypto.decrypt(NAME, sealed));
    }

    private static byte[] flip(byte[] source, int index) {
        byte[] copy = source.clone();
        copy[index] ^= 1;
        return copy;
    }

    private static byte[] randomKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return key;
    }
}
