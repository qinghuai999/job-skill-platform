package com.jobskill.job.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Maps {@link JobRoleCategory} to its explicit integer code. The database type is {@code Byte} because the
 * column is a TINYINT and Hibernate's schema validation compares column types.
 */
@Converter(autoApply = true)
public class JobRoleCategoryConverter implements AttributeConverter<JobRoleCategory, Byte> {

    @Override
    public Byte convertToDatabaseColumn(JobRoleCategory attribute) {
        return attribute == null ? null : (byte) attribute.code();
    }

    @Override
    public JobRoleCategory convertToEntityAttribute(Byte code) {
        return code == null ? null : JobRoleCategory.fromCode(code);
    }
}
