package com.jobskill.user.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class UserRoleConverterTest {

    private final UserRoleConverter converter = new UserRoleConverter();

    /** Pins the mapping in the users.role column comment: changing it means migrating data, not editing this test. */
    @Test
    void convertsBetweenRolesAndTheCodesDocumentedOnTheColumn() {
        assertThat(converter.convertToDatabaseColumn(UserRole.USER)).isEqualTo(0);
        assertThat(converter.convertToDatabaseColumn(UserRole.ADMIN)).isEqualTo(1);
        assertThat(converter.convertToEntityAttribute(0)).isEqualTo(UserRole.USER);
        assertThat(converter.convertToEntityAttribute(1)).isEqualTo(UserRole.ADMIN);
    }

    @Test
    void codeThatNoRoleDeclaresIsRejectedInsteadOfGuessed() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> converter.convertToEntityAttribute(2))
                .withMessageContaining("2");
    }
}
