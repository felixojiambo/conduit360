package com.conduit360.common.audit;

import java.util.Map;
import java.util.Objects;

/**
 * An immutable description of a material action taken on the platform.
 *
 * @param actor      who performed the action (a merchant id, an admin username, or "system")
 * @param action     dot-separated verb phrase, for example "application.started"
 * @param entityType the kind of thing acted on, for example "system", "merchant", "payment"
 * @param entityId   the identifier of the thing acted on
 * @param requestId  the correlating request id if known, otherwise null (the recorder
 *                   falls back to the MDC value when present)
 * @param details    free-form structured context, persisted as canonical JSON
 */
public record AuditEvent(
    String actor,
    String action,
    String entityType,
    String entityId,
    String requestId,
    Map<String, Object> details) {

    public AuditEvent {
        Objects.requireNonNull(actor, "actor is required");
        Objects.requireNonNull(action, "action is required");
        Objects.requireNonNull(entityType, "entityType is required");
        Objects.requireNonNull(entityId, "entityId is required");
        details = details == null ? Map.of() : Map.copyOf(details);
    }

    /**
     * Convenience factory for events with no explicit request id; the recorder will
     * pick up the current MDC request id when one exists.
     */
    public static AuditEvent of(String actor, String action, String entityType, String entityId,
                                Map<String, Object> details) {
        return new AuditEvent(actor, action, entityType, entityId, null, details);
    }
}
