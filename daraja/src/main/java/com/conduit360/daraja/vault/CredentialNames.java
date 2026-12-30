package com.conduit360.daraja.vault;

import java.util.regex.Pattern;

/**
 * The credential name contract: lowercase alphanumeric segments, inner hyphens allowed,
 * separated by single dots, at most 120 characters. The pattern admits no path
 * separators or "..", so a valid name is also a safe file name.
 */
public final class CredentialNames {

    private static final int MAX_LENGTH = 120;
    private static final Pattern VALID =
        Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*(\\.[a-z0-9]+(-[a-z0-9]+)*)*");

    private CredentialNames() {
    }

    /**
     * @return the name, unchanged, when valid
     * @throws IllegalArgumentException otherwise; the rejected text is not echoed, in case
     *                                  a secret was passed as the name by mistake
     */
    public static String requireValid(String name) {
        if (name == null || name.length() > MAX_LENGTH || !VALID.matcher(name).matches()) {
            throw new IllegalArgumentException("credential name must be lowercase dot-separated"
                + " segments, at most " + MAX_LENGTH + " characters");
        }
        return name;
    }
}
