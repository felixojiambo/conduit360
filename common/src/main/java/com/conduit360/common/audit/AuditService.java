package com.conduit360.common.audit;

/**
 * Platform law: every material write on the platform calls this service AT THE TIME OF
 * THE ACTION, inside the same transaction as the write it describes. Audit is never
 * retrofitted, batched after the fact, or made best-effort.
 */
public interface AuditService {

    /**
     * Persist the given event. Participates in the caller's transaction when one is active.
     *
     * @param event the event to record, never null
     */
    void record(AuditEvent event);
}
