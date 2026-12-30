package com.conduit360.app.vault;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface PlatformCredentialRepository extends JpaRepository<PlatformCredentialEntity, UUID> {

    Optional<PlatformCredentialEntity> findByName(String name);

    boolean existsByName(String name);

    long deleteByName(String name);
}
