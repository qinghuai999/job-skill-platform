package com.jobskill.job.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Maps {@link EmploymentType} to its explicit integer code. The database type is {@code Byte} because the
 * column is a TINYINT and Hibernate's schema validation compares column types.
 */
@Converter(autoApply = true)
public class EmploymentTypeConverter implements AttributeConverter<EmploymentType, Byte> {

    @Override
    public Byte convertToDatabaseColumn(EmploymentType attribute) {
        return attribute == null ? null : (byte) attribute.code();
    }

    @Override
    public EmploymentType convertToEntityAttribute(Byte code) {
        return code == null ? null : EmploymentType.fromCode(code);
    }
}
