package com.conduit360.app.vault;

import com.conduit360.daraja.vault.SealedSecret;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** JPA mapping of platform_credentials (V2). Holds sealed bytes only, never plaintext. */
@Entity
@Table(name = "platform_credentials")
class PlatformCredentialEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, unique = true, length = 120, updatable = false)
    private String name;

    @Column(name = "ciphertext", nullable = false)
    private byte[] ciphertext;

    @Column(name = "dek_wrapped", nullable = false)
    private byte[] dekWrapped;

    @Column(name = "iv", nullable = false)
    private byte[] iv;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    protected PlatformCredentialEntity() {
        // JPA
    }

    PlatformCredentialEntity(String name, SealedSecret sealed) {
        this.name = name;
        seal(sealed);
    }

    void replace(SealedSecret sealed) {
        seal(sealed);
        this.updatedAt = Instant.now();
    }

    SealedSecret sealed() {
        return new SealedSecret(ciphertext, dekWrapped, iv);
    }

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    @Override
    public String toString() {
        return "PlatformCredentialEntity[name=" + name + ", redacted]";
    }

    private void seal(SealedSecret sealed) {
        this.ciphertext = sealed.ciphertext();
        this.dekWrapped = sealed.dekWrapped();
        this.iv = sealed.iv();
    }
}
