package com.conduit360.app.vault;

import com.conduit360.common.audit.AuditService;
import com.conduit360.daraja.vault.CredentialVault;
import com.conduit360.daraja.vault.EnvelopeCrypto;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

/**
 * Selects the vault by profile: Postgres on sandbox and prod. Without one of these
 * profiles there is no vault and no master key requirement.
 */
@Configuration(proxyBeanMethods = false)
class VaultConfiguration {

    static final String MASTER_KEY_VARIABLE = "CONDUIT360_VAULT_MASTER_KEY";

    /** Fails startup when the master key is missing or malformed. Never echoes the value. */
    @Bean
    @Profile("sandbox | prod")
    EnvelopeCrypto envelopeCrypto(Environment environment) {
        String encoded = environment.getProperty(MASTER_KEY_VARIABLE);
        if (encoded == null || encoded.isBlank()) {
            throw new IllegalStateException(MASTER_KEY_VARIABLE + " is not set. The sandbox and"
                + " prod profiles require it: the base64 encoding of 32 random bytes.");
        }
        try {
            return EnvelopeCrypto.fromBase64Key(encoded);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(MASTER_KEY_VARIABLE + " is invalid: "
                + e.getMessage(), e);
        }
    }

    @Bean
    @Profile("sandbox | prod")
    CredentialVault jdbcCredentialVault(PlatformCredentialRepository repository,
                                        EnvelopeCrypto crypto, AuditService auditService) {
        return new JdbcCredentialVault(repository, crypto, auditService);
    }
}
