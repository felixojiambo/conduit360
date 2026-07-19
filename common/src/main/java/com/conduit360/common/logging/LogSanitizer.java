package com.conduit360.common.logging;

/**
 * The single choke point through which free-form text destined for logs must pass.
 *
 * <p>Phase 1 behavior is deliberately minimal: trim and cap length. Phase 2 wires real
 * secret redaction here (consumer keys, passkeys, initiator credentials, tokens) when the
 * Daraja module introduces secrets into the process. Do not add logging paths that bypass
 * this class for externally-supplied or secret-adjacent strings.</p>
 */
public final class LogSanitizer {

    private static final int MAX_LENGTH = 2000;

    private LogSanitizer() {
    }

    /**
     * @param value any string, possibly null
     * @return never null; trimmed and capped at {@value #MAX_LENGTH} characters
     */
    public static String sanitize(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.length() <= MAX_LENGTH) {
            return trimmed;
        }
        return trimmed.substring(0, MAX_LENGTH);
    }
}
