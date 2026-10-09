package com.jobskill.interaction.security;

/** Names of the custom claims carried in access tokens. The three services must agree on them. */
public final class JwtClaims {

    /** Role name, {@code USER} or {@code ADMIN}. The user id travels in the standard {@code sub} claim. */
    public static final String ROLE = "role";

    private JwtClaims() {
    }
}
