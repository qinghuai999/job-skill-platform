package com.jobskill.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A registered account.
 *
 * <p>{@code created_at} and {@code updated_at} are deliberately not mapped: MySQL maintains them
 * through column defaults and nothing in the service reads them.
 *
 * <p>There is no {@code toString()} on purpose, so logging a user can never print the password hash.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Always in the canonical form produced by the service layer (trimmed, lower-case). */
    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    // The column is a TINYINT; without the explicit JDBC type Hibernate's schema validation expects INTEGER.
    @Convert(converter = UserRoleConverter.class)
    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "role", nullable = false)
    private UserRole role;

    protected User() {
        // Required by JPA.
    }

    public User(String email, String passwordHash, String displayName, UserRole role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.role = role;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getDisplayName() {
        return displayName;
    }

    public UserRole getRole() {
        return role;
    }
}
