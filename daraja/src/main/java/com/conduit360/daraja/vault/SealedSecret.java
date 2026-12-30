package com.conduit360.daraja.vault;

import java.util.Objects;

/**
 * One envelope-encrypted secret as stored at rest.
 *
 * @param ciphertext the secret encrypted under its data key, GCM tag appended
 * @param dekWrapped the data key encrypted under the master key: 12-byte wrap IV, then the
 *                   encrypted key, then the GCM tag
 * @param iv         the 12-byte IV used for {@code ciphertext}
 */
public record SealedSecret(byte[] ciphertext, byte[] dekWrapped, byte[] iv) {

    public SealedSecret {
        Objects.requireNonNull(ciphertext, "ciphertext is required");
        Objects.requireNonNull(dekWrapped, "dekWrapped is required");
        Objects.requireNonNull(iv, "iv is required");
    }

    @Override
    public String toString() {
        return "SealedSecret[redacted]";
    }
}
