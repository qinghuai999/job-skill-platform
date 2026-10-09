package com.jobskill.job.entity;

/** Stored in {@code job_postings.employment_type}; the codes are documented in that column's SQL comment. */
public enum EmploymentType implements CodedEnum {

    FULL_TIME(0),
    PART_TIME(1),
    CONTRACT(2),
    CASUAL(3);

    private final int code;

    EmploymentType(int code) {
        this.code = code;
    }

    @Override
    public int code() {
        return code;
    }

    public static EmploymentType fromCode(int code) {
        return CodedEnum.fromCode(EmploymentType.class, code);
    }
}
