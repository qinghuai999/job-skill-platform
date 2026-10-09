package com.jobskill.user.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/auth/register}. The limits mirror the column sizes in {@code users}
 * and the rules in docs/API_CONTRACT.md.
 *
 * @param password not {@code @NotBlank}: the contract only fixes the length, and a password may
 *                 legitimately consist of or end in spaces
 */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotNull @Size(min = 8, max = 72) @FitsBcrypt String password,
        @NotBlank @Size(max = 100) String displayName) {

    public RegisterRequest {
        // Surrounding whitespace is never part of an address. Dropping it here, before validation runs,
        // lets @Email judge the value that will actually be stored instead of rejecting a stray space.
        email = email == null ? null : email.strip();
    }

    /** Replaces the generated {@code toString()}, which would print the password if a request were ever logged. */
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", displayName=" + displayName + "]";
    }
}
