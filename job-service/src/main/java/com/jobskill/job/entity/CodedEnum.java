package com.jobskill.job.entity;

/**
 * An enum that is stored in the database as an explicit integer code instead of its name or ordinal.
 *
 * <p>The code is part of the stored data: reordering or renaming the constants is safe, changing a code
 * is not (see "Enums stored as integers" in docs/ENGINEERING_NOTES.md).
 */
public interface CodedEnum {

    int code();

    /** Resolves a stored code, rejecting values no constant declares rather than guessing a default. */
    static <E extends Enum<E> & CodedEnum> E fromCode(Class<E> type, int code) {
        for (E constant : type.getEnumConstants()) {
            if (constant.code() == code) {
                return constant;
            }
        }
        throw new IllegalArgumentException("Unknown " + type.getSimpleName() + " code: " + code);
    }
}
