package com.conduit360.app.vault;

import com.conduit360.common.audit.AuditService;
import com.conduit360.daraja.vault.CredentialVault;
import com.conduit360.daraja.vault.EnvelopeCrypto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import java.nio.file.Path;

/**
 * Selects the vault by profile: Postgres on sandbox and prod, files on local. Only sandbox
 * and prod require the master key variable. Without one of these profiles there is no vault.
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

    /** Never active next to sandbox or prod, so a stray local profile cannot displace them. */
    @Bean
    @Profile("local & !(sandbox | prod)")
    CredentialVault fileCredentialVault(
        @Value("${conduit360.vault.directory:./.vault}") Path directory,
        AuditService auditService) {
        return new FileCredentialVault(directory, auditService);
    }
}
