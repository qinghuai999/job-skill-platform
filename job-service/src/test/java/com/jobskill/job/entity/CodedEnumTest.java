package com.jobskill.job.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Pins every stored code to the mapping in the SQL column comments and PROJECT_SPEC section 27.1.
 * If this test has to change, existing rows change meaning and a data migration is needed.
 */
class CodedEnumTest {

    @Test
    void employmentTypeCodesMatchTheDocumentedMapping() {
        assertThat(codesOf(EmploymentType.values())).isEqualTo(Map.of(
                "FULL_TIME", 0, "PART_TIME", 1, "CONTRACT", 2, "CASUAL", 3));
    }

    @Test
    void jobRoleCategoryCodesMatchTheDocumentedMapping() {
        assertThat(codesOf(JobRoleCategory.values())).isEqualTo(Map.of(
                "SOFTWARE_DEVELOPMENT", 0, "DATA_AI", 1, "CLOUD_INFRASTRUCTURE", 2, "CYBER_SECURITY", 3,
                "BUSINESS_ANALYSIS", 4));
    }

    @Test
    void skillCategoryCodesMatchTheDocumentedMapping() {
        assertThat(codesOf(SkillCategory.values())).isEqualTo(Map.of(
                "PROGRAMMING_LANGUAGE", 0, "FRAMEWORK", 1, "DATABASE", 2, "CLOUD", 3, "DEVOPS", 4, "DATA", 5,
                "AI_ML", 6));
    }

    @Test
    void convertersMapBothWaysAndPassNullThrough() {
        EmploymentTypeConverter employmentType = new EmploymentTypeConverter();
        JobRoleCategoryConverter roleCategory = new JobRoleCategoryConverter();
        SkillCategoryConverter skillCategory = new SkillCategoryConverter();

        assertThat(employmentType.convertToDatabaseColumn(EmploymentType.CONTRACT)).isEqualTo((byte) 2);
        assertThat(employmentType.convertToEntityAttribute((byte) 2)).isEqualTo(EmploymentType.CONTRACT);
        assertThat(roleCategory.convertToDatabaseColumn(JobRoleCategory.CYBER_SECURITY)).isEqualTo((byte) 3);
        assertThat(roleCategory.convertToEntityAttribute((byte) 3)).isEqualTo(JobRoleCategory.CYBER_SECURITY);
        assertThat(skillCategory.convertToDatabaseColumn(SkillCategory.AI_ML)).isEqualTo((byte) 6);
        assertThat(skillCategory.convertToEntityAttribute((byte) 6)).isEqualTo(SkillCategory.AI_ML);

        assertThat(employmentType.convertToDatabaseColumn(null)).isNull();
        assertThat(employmentType.convertToEntityAttribute(null)).isNull();
    }

    @Test
    void aCodeThatNoConstantDeclaresIsRejectedInsteadOfBeingMappedToSomething() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new EmploymentTypeConverter().convertToEntityAttribute((byte) 4))
                .withMessageContaining("EmploymentType")
                .withMessageContaining("4");
        assertThatIllegalArgumentException().isThrownBy(() -> JobRoleCategory.fromCode(-1));
        assertThatIllegalArgumentException().isThrownBy(() -> SkillCategory.fromCode(7));
    }

    private static <E extends Enum<E> & CodedEnum> Map<String, Integer> codesOf(E[] constants) {
        return Arrays.stream(constants).collect(Collectors.toMap(Enum::name, CodedEnum::code));
    }
}
