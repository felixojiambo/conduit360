package com.conduit360.daraja.vault;

/** A vault operation failed. Messages never contain plaintext or key material. */
public class VaultException extends RuntimeException {

    public VaultException(String message) {
        super(message);
    }

    public VaultException(String message, Throwable cause) {
        super(message, cause);
    }
}
