package com.jobskill.job.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Maps {@link SkillCategory} to its explicit integer code. The database type is {@code Byte} because the
 * column is a TINYINT and Hibernate's schema validation compares column types.
 */
@Converter(autoApply = true)
public class SkillCategoryConverter implements AttributeConverter<SkillCategory, Byte> {

    @Override
    public Byte convertToDatabaseColumn(SkillCategory attribute) {
        return attribute == null ? null : (byte) attribute.code();
    }

    @Override
    public SkillCategory convertToEntityAttribute(Byte code) {
        return code == null ? null : SkillCategory.fromCode(code);
    }
}
