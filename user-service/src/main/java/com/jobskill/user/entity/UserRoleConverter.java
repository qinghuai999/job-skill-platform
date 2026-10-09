package com.jobskill.user.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Persists a {@link UserRole} as its explicit integer code. */
@Converter
public class UserRoleConverter implements AttributeConverter<UserRole, Integer> {

    @Override
    public Integer convertToDatabaseColumn(UserRole role) {
        return role == null ? null : role.code();
    }

    @Override
    public UserRole convertToEntityAttribute(Integer code) {
        return code == null ? null : UserRole.fromCode(code);
    }
}
