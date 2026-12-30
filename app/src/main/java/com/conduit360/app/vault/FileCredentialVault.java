package com.conduit360.app.vault;

import com.conduit360.common.audit.AuditService;
import com.conduit360.daraja.vault.CredentialNames;
import com.conduit360.daraja.vault.CredentialVault;
import com.conduit360.daraja.vault.EnvelopeCrypto;
import com.conduit360.daraja.vault.SealedSecret;
import com.conduit360.daraja.vault.VaultException;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * File-backed vault for the local profile only: one {@code <name>.enc} file per credential
 * holding the base64 ciphertext, wrapped data key and IV on three lines. The dev master
 * key is generated into {@code master.key} on first use.
 *
 * <p>The audit row is written before the file, so a failed audit leaves the file alone and
 * a failed file write rolls the audit row back. A database commit failing after the file
 * write is the one gap, inherent to files and accepted for local development.</p>
 */
class FileCredentialVault implements CredentialVault {

    private static final String MASTER_KEY_FILE = "master.key";
    private static final String ENTRY_SUFFIX = ".enc";

    private final Path directory;
    private final VaultAudit audit;
    private EnvelopeCrypto crypto;

    FileCredentialVault(Path directory, AuditService auditService) {
        this.directory = directory;
        this.audit = new VaultAudit(auditService);
    }

    @Override
    @Transactional
    public synchronized void store(String name, byte[] secret) {
        Path entry = entry(name);
        try {
            SealedSecret sealed = crypto().encrypt(name, secret);
            audit.stored(name);
            Base64.Encoder base64 = Base64.getEncoder();
            Path temp = directory.resolve(name + ".tmp");
            Files.write(temp, List.of(
                base64.encodeToString(sealed.ciphertext()),
                base64.encodeToString(sealed.dekWrapped()),
                base64.encodeToString(sealed.iv())), StandardCharsets.US_ASCII);
            Files.move(temp, entry, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new VaultException("credential file could not be written", e);
        }
    }

    @Override
    public synchronized Optional<byte[]> retrieve(String name) {
        try {
            List<String> lines = Files.readAllLines(entry(name), StandardCharsets.US_ASCII);
            return Optional.of(crypto().decrypt(name, parse(lines)));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        } catch (IOException e) {
            throw new VaultException("credential file could not be read", e);
        }
    }

    @Override
    public synchronized boolean exists(String name) {
        return Files.isRegularFile(entry(name));
    }

    @Override
    @Transactional
    public synchronized boolean delete(String name) {
        if (!exists(name)) {
            return false;
        }
        audit.deleted(name);
        try {
            Files.delete(entry(name));
            return true;
        } catch (IOException e) {
            throw new VaultException("credential file could not be deleted", e);
        }
    }

    private Path entry(String name) {
        return directory.resolve(CredentialNames.requireValid(name) + ENTRY_SUFFIX);
    }

    private static SealedSecret parse(List<String> lines) {
        if (lines.size() != 3) {
            throw new VaultException("stored credential is malformed");
        }
        try {
            Base64.Decoder base64 = Base64.getDecoder();
            return new SealedSecret(base64.decode(lines.get(0)), base64.decode(lines.get(1)),
                base64.decode(lines.get(2)));
        } catch (IllegalArgumentException e) {
            throw new VaultException("stored credential is malformed", e);
        }
    }

    private EnvelopeCrypto crypto() throws IOException {
        if (crypto == null) {
            Path keyFile = directory.resolve(MASTER_KEY_FILE);
            if (Files.notExists(keyFile)) {
                Files.createDirectories(directory);
                writeNewMasterKey(keyFile);
            }
            crypto = EnvelopeCrypto.fromBase64Key(
                Files.readString(keyFile, StandardCharsets.US_ASCII));
        }
        return crypto;
    }

    private static void writeNewMasterKey(Path keyFile) throws IOException {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        try {
            Files.writeString(keyFile, Base64.getEncoder().encodeToString(key),
                StandardCharsets.US_ASCII, StandardOpenOption.CREATE_NEW);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }
}
