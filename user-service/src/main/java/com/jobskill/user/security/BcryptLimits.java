package com.jobskill.user.security;

import java.nio.charset.StandardCharsets;

/**
 * BCrypt reads only the first 72 bytes of a password. Spring's encoder refuses to hash anything
 * longer and, when verifying, silently ignores the excess. Both ends therefore need the limit:
 * registration to answer with a validation error instead of a failed hash, and login so that a
 * password with extra characters appended is not accepted as the original.
 */
public final class BcryptLimits {

    /** Counted in UTF-8 bytes, not characters: 72 ASCII characters fit, 25 Chinese characters do not. */
    public static final int MAX_PASSWORD_BYTES = 72;

    private BcryptLimits() {
    }

    public static boolean fits(CharSequence rawPassword) {
        return rawPassword.toString().getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
    }
}
