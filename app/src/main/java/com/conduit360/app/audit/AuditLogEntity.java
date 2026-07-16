package com.conduit360.app.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA mapping of the audit_log table created by V1__baseline.sql. Rows are append-only:
 * there is deliberately no update path anywhere in the codebase.
 */
@Entity
@Table(name = "audit_log")
public class AuditLogEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "actor", nullable = false, length = 120, updatable = false)
    private String actor;

    @Column(name = "action", nullable = false, length = 120, updatable = false)
    private String action;

    @Column(name = "entity_type", nullable = false, length = 120, updatable = false)
    private String entityType;

    @Column(name = "entity_id", nullable = false, length = 120, updatable = false)
    private String entityId;

    @Column(name = "request_id", length = 64, updatable = false)
    private String requestId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "details", updatable = false)
    private String details;

    protected AuditLogEntity() {
        // JPA
    }

    public AuditLogEntity(String actor, String action, String entityType, String entityId,
                          String requestId, String details) {
        this.actor = actor;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.requestId = requestId;
        this.details = details;
    }

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (occurredAt == null) {
            occurredAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getActor() {
        return actor;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getDetails() {
        return details;
    }
}
