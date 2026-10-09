package com.jobskill.job.entity;

/** Stored in {@code job_roles.category}; the codes are documented in that column's SQL comment. */
public enum JobRoleCategory implements CodedEnum {

    SOFTWARE_DEVELOPMENT(0),
    DATA_AI(1),
    CLOUD_INFRASTRUCTURE(2),
    CYBER_SECURITY(3),
    BUSINESS_ANALYSIS(4);

    private final int code;

    JobRoleCategory(int code) {
        this.code = code;
    }

    @Override
    public int code() {
        return code;
    }

    public static JobRoleCategory fromCode(int code) {
        return CodedEnum.fromCode(JobRoleCategory.class, code);
    }
}
