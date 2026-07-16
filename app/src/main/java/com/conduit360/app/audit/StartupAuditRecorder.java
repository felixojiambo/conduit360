package com.conduit360.app.audit;

import com.conduit360.common.audit.AuditEvent;
import com.conduit360.common.audit.AuditService;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * The phase's single business-free audit write: proves the API-to-persistence wire is
 * live on every boot and doubles as the integration-test target in a later slice.
 */
@Component
public class StartupAuditRecorder {

    private final AuditService auditService;

    public StartupAuditRecorder(AuditService auditService) {
        this.auditService = auditService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        auditService.record(AuditEvent.of(
            "system",
            "application.started",
            "system",
            "conduit360",
            Map.of("phase", "1")));
    }
}
