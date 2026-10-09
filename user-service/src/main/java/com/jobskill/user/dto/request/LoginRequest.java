package com.jobskill.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/**
 * Body of {@code POST /api/auth/login}.
 *
 * <p>Only presence is validated. Applying the registration rules here would answer a malformed
 * email or an over-long password with 400 where the contract promises the same 401 as for any
 * other wrong credential.
 */
public record LoginRequest(@NotBlank String email, @NotEmpty String password) {

    /** Replaces the generated {@code toString()}, which would print the password if a request were ever logged. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + "]";
    }
}
