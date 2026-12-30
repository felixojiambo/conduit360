package com.conduit360.daraja.vault;

import java.util.Optional;

/**
 * Named secrets, encrypted at rest. Names are lowercase and dot-separated, for example
 * "daraja.consumer-key" (see {@link CredentialNames}). Values are byte[] end to end so
 * that secrets are never interned as Strings; callers should zero arrays they are done
 * with.
 */
public interface CredentialVault {

    /** Encrypts and stores the secret, replacing any existing value of the same name. */
    void store(String name, byte[] secret);

    /**
     * @return the decrypted secret, or empty when no credential has this name
     * @throws VaultException if the stored entry does not authenticate (wrong master key
     *                        or tampering)
     */
    Optional<byte[]> retrieve(String name);

    boolean exists(String name);

    /** @return true if a credential was deleted, false if none had this name */
    boolean delete(String name);
}
