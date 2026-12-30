package com.conduit360.app.vault;

import com.conduit360.daraja.vault.CredentialVault;
import com.conduit360.daraja.vault.EnvelopeCrypto;
import com.conduit360.daraja.vault.VaultException;
import com.conduit360.testing.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Drives the Postgres-backed vault as the sandbox profile wires it, with a throwaway
 * master key. SQL and bind logging are on so the leak test inspects the noisiest output
 * the persistence stack can produce, not an empty capture.
 */
@SpringBootTest(properties = {
    "logging.level.org.hibernate.SQL=debug",
    "logging.level.org.hibernate.orm.jdbc.bind=trace"
})
@ActiveProfiles("sandbox")
@ExtendWith(OutputCaptureExtension.class)
class CredentialVaultIT extends AbstractPostgresIT {

    private static final byte[] SECRET = "first-value".getBytes(StandardCharsets.US_ASCII);

    @DynamicPropertySource
    static void masterKey(DynamicPropertyRegistry registry) {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        String encoded = Base64.getEncoder().encodeToString(key);
        registry.add(VaultConfiguration.MASTER_KEY_VARIABLE, () -> encoded);
    }

    @Autowired
    private CredentialVault vault;

    @Autowired
    private PlatformCredentialRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void sandboxProfileSelectsTheJdbcVault() {
        assertThat(AopUtils.getTargetClass(vault)).isEqualTo(JdbcCredentialVault.class);
    }

    @Test
    void migrationCreatedTheSpecifiedColumns() {
        List<String> columns = jdbcTemplate.queryForList(
            "select column_name || ' ' || data_type || ' ' || is_nullable"
                + " from information_schema.columns where table_name = 'platform_credentials'",
            String.class);
        assertThat(columns).containsExactlyInAnyOrder(
            "id uuid NO",
            "name character varying NO",
            "ciphertext bytea NO",
            "dek_wrapped bytea NO",
            "iv bytea NO",
            "created_at timestamp with time zone NO",
            "updated_at timestamp with time zone YES");
    }

    @Test
    void storeRetrieveExistsDeleteRoundTripIsAudited() {
        String name = "test.round-trip";
        assertThat(vault.exists(name)).isFalse();
        assertThat(vault.retrieve(name)).isEmpty();

        vault.store(name, SECRET);
        assertThat(vault.exists(name)).isTrue();
        assertThat(vault.retrieve(name)).hasValueSatisfying(
            value -> assertThat(value).isEqualTo(SECRET));

        assertThat(vault.delete(name)).isTrue();
        assertThat(vault.exists(name)).isFalse();
        assertThat(vault.retrieve(name)).isEmpty();
        assertThat(vault.delete(name)).isFalse();

        assertThat(auditActions(name))
            .containsExactlyInAnyOrder("credential.stored", "credential.deleted");
    }

    @Test
    void storingAgainReplacesTheValueInPlace() {
        String name = "test.replace";
        byte[] second = "second-value".getBytes(StandardCharsets.US_ASCII);
        vault.store(name, SECRET);
        vault.store(name, second);

        assertThat(vault.retrieve(name)).hasValueSatisfying(
            value -> assertThat(value).isEqualTo(second));
        assertThat(jdbcTemplate.queryForObject(
            "select count(*) from platform_credentials where name = ? and updated_at is not null",
            Integer.class, name)).isEqualTo(1);
        assertThat(auditActions(name)).containsExactly("credential.stored", "credential.stored");
    }

    @Test
    void writeAndAuditRollBackTogether() {
        String name = "test.rollback";
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            vault.store(name, SECRET);
            repository.flush();
            assertThat(auditActions(name)).hasSize(1);
            status.setRollbackOnly();
        });
        assertThat(vault.exists(name)).isFalse();
        assertThat(auditActions(name)).isEmpty();
    }

    @Test
    void tamperedRowThrows() {
        String name = "test.tampered";
        vault.store(name, SECRET);
        jdbcTemplate.update("update platform_credentials"
            + " set ciphertext = set_byte(ciphertext, 0, get_byte(ciphertext, 0) # 1)"
            + " where name = ?", name);
        assertThatThrownBy(() -> vault.retrieve(name)).isInstanceOf(VaultException.class);
    }

    @Test
    void plaintextNeverReachesLogsEntityTextOrTheDatabase(CapturedOutput output) {
        String name = "test.leak-check";
        byte[] marker = "LEAK-MARKER-7f3a9c".getBytes(StandardCharsets.US_ASCII);
        vault.store(name, marker);
        assertThat(vault.retrieve(name)).isPresent();
        PlatformCredentialEntity entity = repository.findByName(name).orElseThrow();
        byte[] ciphertext = entity.sealed().ciphertext();
        vault.delete(name);

        // Proves the capture is live before absence is asserted on it.
        assertThat(output.getAll()).contains("insert into platform_credentials").contains(name);
        String hex = HexFormat.of().formatHex(marker);
        for (String text : List.of(output.getAll(), entity.toString(),
            entity.sealed().toString())) {
            assertThat(text)
                .doesNotContain(new String(marker, StandardCharsets.US_ASCII))
                .doesNotContain(Base64.getEncoder().encodeToString(marker))
                .doesNotContain(Arrays.toString(marker))
                .doesNotContainIgnoringCase(hex);
        }
        assertThat(HexFormat.of().formatHex(ciphertext)).doesNotContain(hex);
    }

    @Test
    void entrySealedUnderAnotherMasterKeyThrows() {
        String name = "test.wrong-key";
        repository.save(new PlatformCredentialEntity(name,
            new EnvelopeCrypto(new byte[32]).encrypt(name, SECRET)));
        assertThatThrownBy(() -> vault.retrieve(name)).isInstanceOf(VaultException.class);
    }

    private List<String> auditActions(String name) {
        return jdbcTemplate.queryForList(
            "select action from audit_log where entity_type = 'credential' and entity_id = ?",
            String.class, name);
    }
}
