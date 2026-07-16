package com.conduit360.common.logging;

/**
 * Cross-cutting correlation contract. The request-id filter (web layer) writes this MDC
 * key; audit and logging read it. Defined here so both sides depend on common, not on
 * each other.
 */
public final class Correlation {

    public static final String MDC_REQUEST_ID = "requestId";

    private Correlation() {
    }
}
