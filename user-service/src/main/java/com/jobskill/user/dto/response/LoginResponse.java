package com.jobskill.user.dto.response;

/**
 * Body of a successful {@code POST /api/auth/login}.
 *
 * @param expiresIn lifetime of {@code accessToken} in seconds, counted from when it was issued
 */
public record LoginResponse(String accessToken, long expiresIn, UserResponse user) {

    /** Replaces the generated {@code toString()} so a token can never be written to a log by accident. */
    @Override
    public String toString() {
        return "LoginResponse[expiresIn=" + expiresIn + ", user=" + user + "]";
    }
}
