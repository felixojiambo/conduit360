package com.conduit360.app.vault;

import com.conduit360.common.audit.AuditEvent;
import com.conduit360.common.audit.AuditService;

import java.util.Map;

/** The two audited vault actions. Only the credential name is recorded, never a value. */
final class VaultAudit {

    private static final String ACTOR = "system";
    private static final String ENTITY_TYPE = "credential";

    private final AuditService auditService;

    VaultAudit(AuditService auditService) {
        this.auditService = auditService;
    }

    void stored(String name) {
        record("credential.stored", name);
    }

    void deleted(String name) {
        record("credential.deleted", name);
    }

    private void record(String action, String name) {
        auditService.record(AuditEvent.of(ACTOR, action, ENTITY_TYPE, name, Map.of()));
    }
}
