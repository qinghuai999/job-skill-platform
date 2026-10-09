package com.jobskill.interaction.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** The caller's identity as asserted by a verified access token. */
public record AuthenticatedUser(long id, String role) {

    public static AuthenticatedUser from(Jwt jwt) {
        return new AuthenticatedUser(Long.parseLong(jwt.getSubject()), jwt.getClaimAsString(JwtClaims.ROLE));
    }
}
