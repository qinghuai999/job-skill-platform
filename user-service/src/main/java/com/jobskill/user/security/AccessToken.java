package com.jobskill.user.security;

/**
 * A freshly signed access token.
 *
 * @param value            the compact JWT to send as {@code Authorization: Bearer <value>}
 * @param expiresInSeconds lifetime counted from the moment of issue
 */
public record AccessToken(String value, long expiresInSeconds) {

    /** Replaces the generated {@code toString()} so a token can never be written to a log by accident. */
    @Override
    public String toString() {
        return "AccessToken[expiresInSeconds=" + expiresInSeconds + "]";
    }
}
