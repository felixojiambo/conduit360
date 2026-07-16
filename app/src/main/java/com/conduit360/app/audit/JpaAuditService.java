package com.conduit360.app.audit;

import com.conduit360.common.audit.AuditEvent;
import com.conduit360.common.audit.AuditService;
import com.conduit360.common.logging.Correlation;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * JPA-backed AuditService. Joins the caller's transaction when one is active, per the
 * platform law that audit happens at the time of the action, in the same transaction.
 * Details are serialized as canonical JSON (map keys ordered) so identical events
 * produce identical stored payloads.
 */
@Service
public class JpaAuditService implements AuditService {

    /**
     * Deliberately private and deterministic: canonical audit JSON must not drift with
     * application-level Jackson customization. Jackson 3 mappers are immutable.
     */
    private static final JsonMapper CANONICAL_JSON = JsonMapper.builder()
        .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
        .build();

    private final AuditLogRepository repository;

    public JpaAuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void record(AuditEvent event) {
        String requestId = event.requestId() != null
            ? event.requestId()
            : MDC.get(Correlation.MDC_REQUEST_ID);
        String details = event.details().isEmpty() ? null : writeCanonicalJson(event);
        repository.save(new AuditLogEntity(
            event.actor(),
            event.action(),
            event.entityType(),
            event.entityId(),
            requestId,
            details));
    }

    private String writeCanonicalJson(AuditEvent event) {
        try {
            return CANONICAL_JSON.writeValueAsString(event.details());
        } catch (JacksonException e) {
            throw new IllegalStateException("Audit details could not be serialized", e);
        }
    }
}
