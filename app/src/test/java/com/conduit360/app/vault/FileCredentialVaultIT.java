package com.conduit360.app.vault;

import com.conduit360.daraja.vault.CredentialVault;
import com.conduit360.daraja.vault.VaultException;
import com.conduit360.testing.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Drives the file-backed vault as the local profile wires it, in a temporary directory. */
@SpringBootTest
@ActiveProfiles("local")
class FileCredentialVaultIT extends AbstractPostgresIT {

    private static final byte[] SECRET = "LEAK-MARKER-file".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    static Path directory;

    @DynamicPropertySource
    static void vaultDirectory(DynamicPropertyRegistry registry) {
        registry.add("conduit360.vault.directory", () -> directory.toString());
    }

    @Autowired
    private CredentialVault vault;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void roundTripIsEncryptedOnDiskAndAudited() throws IOException {
        String name = "test.file-round-trip";
        assertThat(AopUtils.getTargetClass(vault)).isEqualTo(FileCredentialVault.class);
        assertThat(vault.retrieve(name)).isEmpty();

        vault.store(name, "older".getBytes(StandardCharsets.US_ASCII));
        vault.store(name, SECRET);
        assertThat(vault.exists(name)).isTrue();
        assertThat(vault.retrieve(name)).hasValueSatisfying(
            value -> assertThat(value).isEqualTo(SECRET));
        assertThat(directory.resolve("master.key")).isRegularFile();
        assertThat(directory.resolve(name + ".enc")).content()
            .doesNotContain(new String(SECRET, StandardCharsets.US_ASCII));

        assertThat(vault.delete(name)).isTrue();
        assertThat(vault.exists(name)).isFalse();
        assertThat(vault.delete(name)).isFalse();
        assertThat(auditActions(name)).containsExactlyInAnyOrder(
            "credential.stored", "credential.stored", "credential.deleted");
    }

    @Test
    void entriesSurviveARestart() {
        String name = "test.file-restart";
        vault.store(name, SECRET);
        CredentialVault restarted = new FileCredentialVault(directory, event -> { });
        assertThat(restarted.retrieve(name)).hasValueSatisfying(
            value -> assertThat(value).isEqualTo(SECRET));
    }

    @Test
    void failedFileWriteRollsTheAuditRowBack() throws IOException {
        String name = "test.file-blocked";
        // A non-empty directory where the entry file belongs makes the final move fail.
        Files.createDirectories(directory.resolve(name + ".enc").resolve("child"));
        assertThatThrownBy(() -> vault.store(name, SECRET)).isInstanceOf(VaultException.class);
        assertThat(auditActions(name)).isEmpty();
    }

    @Test
    void corruptEntryThrows() throws IOException {
        String name = "test.file-corrupt";
        Files.writeString(directory.resolve(name + ".enc"), "not a sealed secret");
        assertThatThrownBy(() -> vault.retrieve(name)).isInstanceOf(VaultException.class);
    }

    private List<String> auditActions(String name) {
        return jdbcTemplate.queryForList(
            "select action from audit_log where entity_type = 'credential' and entity_id = ?",
            String.class, name);
    }
}
