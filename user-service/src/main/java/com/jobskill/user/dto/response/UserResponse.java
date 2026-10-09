package com.jobskill.user.dto.response;

/**
 * The public view of an account ("User" in docs/API_CONTRACT.md).
 *
 * @param role role name, {@code USER} or {@code ADMIN}; never the integer code stored in the database
 */
public record UserResponse(long id, String email, String displayName, String role) {
}
