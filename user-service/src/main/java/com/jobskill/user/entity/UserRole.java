package com.jobskill.user.entity;

/**
 * What an account is allowed to do.
 *
 * <p>{@code users.role} stores {@link #code()}, never the ordinal, so constants can be reordered or
 * added without changing the meaning of existing rows. The same mapping is written in the column's
 * SQL comment and in PROJECT_SPEC.md section 27.1; all three must change together.
 */
public enum UserRole {

    USER(0),
    ADMIN(1);

    private final int code;

    UserRole(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    /** @throws IllegalArgumentException for a code no constant declares, so corrupt data fails loudly */
    public static UserRole fromCode(int code) {
        for (UserRole role : values()) {
            if (role.code == code) {
                return role;
            }
        }
        throw new IllegalArgumentException("Unknown user role code: " + code);
    }
}
