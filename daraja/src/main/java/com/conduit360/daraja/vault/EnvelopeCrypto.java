package com.conduit360.daraja.vault;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

/**
 * AES-256-GCM envelope encryption. Every secret gets its own random data key (DEK); the
 * DEK is wrapped by the master key. Both layers use a fresh random 12-byte IV and bind the
 * credential name as additional authenticated data, so an entry copied over another name
 * fails to open just like a tampered one. Thread-safe.
 */
public final class EnvelopeCrypto {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BYTES = 16;
    private static final int WRAPPED_DEK_BYTES = IV_BYTES + KEY_BYTES + TAG_BYTES;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec masterKey;

    /** @param masterKey exactly 32 bytes; copied, so the caller may zero its array */
    public EnvelopeCrypto(byte[] masterKey) {
        if (masterKey == null || masterKey.length != KEY_BYTES) {
            throw new IllegalArgumentException("master key must be exactly 32 bytes");
        }
        this.masterKey = new SecretKeySpec(masterKey, "AES");
    }

    /** @param encoded the base64 encoding of exactly 32 bytes */
    public static EnvelopeCrypto fromBase64Key(String encoded) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encoded.strip());
        } catch (IllegalArgumentException e) {
            // The cause is dropped on purpose: the decoder message quotes key characters.
            throw new IllegalArgumentException("master key must be valid base64");
        }
        try {
            return new EnvelopeCrypto(key);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    public SealedSecret encrypt(String name, byte[] plaintext) {
        Objects.requireNonNull(plaintext, "secret is required");
        byte[] aad = aad(name);
        byte[] dek = randomBytes(KEY_BYTES);
        try {
            byte[] iv = randomBytes(IV_BYTES);
            byte[] ciphertext =
                gcm(Cipher.ENCRYPT_MODE, new SecretKeySpec(dek, "AES"), iv, aad, plaintext);
            byte[] wrapIv = randomBytes(IV_BYTES);
            byte[] wrapped = gcm(Cipher.ENCRYPT_MODE, masterKey, wrapIv, aad, dek);
            byte[] dekWrapped = ByteBuffer.allocate(WRAPPED_DEK_BYTES)
                .put(wrapIv).put(wrapped).array();
            return new SealedSecret(ciphertext, dekWrapped, iv);
        } catch (GeneralSecurityException e) {
            throw new VaultException("credential could not be encrypted", e);
        } finally {
            Arrays.fill(dek, (byte) 0);
        }
    }

    /** @throws VaultException if either layer fails to authenticate; never returns garbage */
    public byte[] decrypt(String name, SealedSecret sealed) {
        if (sealed.iv().length != IV_BYTES || sealed.dekWrapped().length != WRAPPED_DEK_BYTES) {
            throw new VaultException("stored credential is malformed");
        }
        byte[] aad = aad(name);
        byte[] dek = null;
        try {
            byte[] wrapIv = Arrays.copyOfRange(sealed.dekWrapped(), 0, IV_BYTES);
            byte[] wrapped =
                Arrays.copyOfRange(sealed.dekWrapped(), IV_BYTES, WRAPPED_DEK_BYTES);
            dek = gcm(Cipher.DECRYPT_MODE, masterKey, wrapIv, aad, wrapped);
            return gcm(Cipher.DECRYPT_MODE, new SecretKeySpec(dek, "AES"), sealed.iv(), aad,
                sealed.ciphertext());
        } catch (GeneralSecurityException e) {
            throw new VaultException(
                "credential could not be decrypted: wrong master key or tampered entry", e);
        } finally {
            if (dek != null) {
                Arrays.fill(dek, (byte) 0);
            }
        }
    }

    @Override
    public String toString() {
        return "EnvelopeCrypto[redacted]";
    }

    private static byte[] gcm(int mode, SecretKeySpec key, byte[] iv, byte[] aad, byte[] input)
        throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(mode, key, new GCMParameterSpec(TAG_BYTES * Byte.SIZE, iv));
        cipher.updateAAD(aad);
        return cipher.doFinal(input);
    }

    private static byte[] aad(String name) {
        return CredentialNames.requireValid(name).getBytes(StandardCharsets.US_ASCII);
    }

    private byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        random.nextBytes(bytes);
        return bytes;
    }
}
