package com.jobskill.job.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A career direction such as "Backend Developer", not an individual vacancy.
 *
 * <p>Reference data created by migrations; the application only reads it, hence no setters.
 */
@Entity
@Table(name = "job_roles")
public class JobRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "category", nullable = false)
    private JobRoleCategory category;

    /** Required by JPA. */
    protected JobRole() {
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public JobRoleCategory getCategory() {
        return category;
    }
}
