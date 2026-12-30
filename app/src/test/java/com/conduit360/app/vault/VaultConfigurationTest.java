package com.conduit360.app.vault;

import com.conduit360.common.audit.AuditService;
import com.conduit360.daraja.vault.CredentialVault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.nio.file.Path;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Profile selection and the master key fail-fast contract, without a database. */
class VaultConfigurationTest {

    private static final String KEY = VaultConfiguration.MASTER_KEY_VARIABLE + "=";

    // The explicit empty key shadows any real variable on the developer's machine.
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(VaultConfiguration.class)
        .withBean(PlatformCredentialRepository.class,
            () -> mock(PlatformCredentialRepository.class))
        .withBean(AuditService.class, () -> mock(AuditService.class))
        .withPropertyValues(KEY);

    @ParameterizedTest
    @ValueSource(strings = {"sandbox", "prod"})
    void vaultBackedProfilesFailFastWithoutAMasterKey(String profile) {
        runner.withPropertyValues("spring.profiles.active=" + profile).run(context ->
            assertThat(context).getFailure().rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CONDUIT360_VAULT_MASTER_KEY is not set"));
    }

    @Test
    void invalidMasterKeyFailsWithoutEchoingIt() {
        runner.withPropertyValues("spring.profiles.active=prod", KEY + "too*short").run(context ->
            assertThat(context).getFailure().hasStackTraceContaining(
                    "CONDUIT360_VAULT_MASTER_KEY is invalid")
                .satisfies(failure -> {
                    for (Throwable t = failure; t != null; t = t.getCause()) {
                        assertThat(t.getMessage()).doesNotContain("too*short");
                    }
                }));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sandbox", "prod", "local,prod"})
    void vaultBackedProfilesUseTheJdbcVault(String profiles) {
        String encoded = Base64.getEncoder().encodeToString(new byte[32]);
        runner.withPropertyValues("spring.profiles.active=" + profiles, KEY + encoded)
            .run(context -> assertThat(context).getBean(CredentialVault.class)
                .isInstanceOf(JdbcCredentialVault.class));
    }

    @Test
    void localProfileNeedsNoKeyAndTouchesNothingAtStartup(@TempDir Path temp) {
        Path directory = temp.resolve("vault");
        runner.withPropertyValues("spring.profiles.active=local",
            "conduit360.vault.directory=" + directory).run(context -> {
                assertThat(context).getBean(CredentialVault.class)
                    .isInstanceOf(FileCredentialVault.class);
                assertThat(directory).doesNotExist();
            });
    }

    @Test
    void noProfileMeansNoVaultAndNoKeyRequirement() {
        runner.run(context ->
            assertThat(context).hasNotFailed().doesNotHaveBean(CredentialVault.class));
    }
}
