package com.conduit360.app.vault;

import com.conduit360.common.audit.AuditService;
import com.conduit360.daraja.vault.CredentialNames;
import com.conduit360.daraja.vault.CredentialVault;
import com.conduit360.daraja.vault.EnvelopeCrypto;
import com.conduit360.daraja.vault.SealedSecret;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Postgres-backed vault for the sandbox and prod profiles. Each write and its audit row
 * commit or roll back together.
 */
class JdbcCredentialVault implements CredentialVault {

    private final PlatformCredentialRepository repository;
    private final EnvelopeCrypto crypto;
    private final VaultAudit audit;

    JdbcCredentialVault(PlatformCredentialRepository repository, EnvelopeCrypto crypto,
                        AuditService auditService) {
        this.repository = repository;
        this.crypto = crypto;
        this.audit = new VaultAudit(auditService);
    }

    @Override
    @Transactional
    public void store(String name, byte[] secret) {
        SealedSecret sealed = crypto.encrypt(name, secret);
        repository.findByName(name).ifPresentOrElse(
            existing -> existing.replace(sealed),
            () -> repository.save(new PlatformCredentialEntity(name, sealed)));
        audit.stored(name);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<byte[]> retrieve(String name) {
        return repository.findByName(CredentialNames.requireValid(name))
            .map(entity -> crypto.decrypt(name, entity.sealed()));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(String name) {
        return repository.existsByName(CredentialNames.requireValid(name));
    }

    @Override
    @Transactional
    public boolean delete(String name) {
        if (repository.deleteByName(CredentialNames.requireValid(name)) == 0) {
            return false;
        }
        audit.deleted(name);
        return true;
    }
}
