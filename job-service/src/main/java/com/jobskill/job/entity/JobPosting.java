package com.jobskill.job.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * One advertised vacancy.
 *
 * <p>The required skills are deliberately not mapped as a collection here. They live in
 * {@link JobPostingSkill} and are always read for a whole page of postings with one query, which a
 * lazy collection on this entity would turn into one query per posting.
 */
@Entity
@Table(name = "job_postings")
public class JobPosting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    private JobRole role;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "location", nullable = false, length = 150)
    private String location;

    /** Annual amount; {@code null} when the vacancy does not advertise a salary. */
    @Column(name = "salary_min", precision = 12, scale = 2)
    private BigDecimal salaryMin;

    /** Annual amount; {@code null} when the vacancy does not advertise a salary. */
    @Column(name = "salary_max", precision = 12, scale = 2)
    private BigDecimal salaryMax;

    @Column(name = "employment_type", nullable = false)
    private EmploymentType employmentType;

    @Column(name = "posted_date", nullable = false)
    private LocalDate postedDate;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "description")
    private String description;

    /** Required by JPA. */
    protected JobPosting() {
    }

    public JobPosting(JobRole role, Company company, Content content) {
        replaceContent(role, company, content);
    }

    /** An update replaces every field; there is no partial update in the API. */
    public void replaceContent(JobRole role, Company company, Content content) {
        this.role = role;
        this.company = company;
        this.title = content.title();
        this.location = content.location();
        this.salaryMin = content.salaryMin();
        this.salaryMax = content.salaryMax();
        this.employmentType = content.employmentType();
        this.postedDate = content.postedDate();
        this.description = content.description();
    }

    public Long getId() {
        return id;
    }

    public JobRole getRole() {
        return role;
    }

    public String getTitle() {
        return title;
    }

    public Company getCompany() {
        return company;
    }

    public String getLocation() {
        return location;
    }

    public BigDecimal getSalaryMin() {
        return salaryMin;
    }

    public BigDecimal getSalaryMax() {
        return salaryMax;
    }

    public EmploymentType getEmploymentType() {
        return employmentType;
    }

    public LocalDate getPostedDate() {
        return postedDate;
    }

    public String getDescription() {
        return description;
    }

    /** The fields of a posting that are plain values rather than references to other rows. */
    public record Content(
            String title,
            String location,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            EmploymentType employmentType,
            LocalDate postedDate,
            String description) {
    }
}
