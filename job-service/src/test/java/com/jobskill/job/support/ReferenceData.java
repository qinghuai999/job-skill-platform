package com.jobskill.job.support;

/** Ids of a few rows inserted by V2__insert_reference_data.sql, named for readable tests. */
public final class ReferenceData {

    public static final long ROLE_BACKEND = 1;
    public static final long ROLE_FRONTEND = 2;
    public static final long ROLE_DATA_ENGINEER = 3;
    public static final long ROLE_DATA_SCIENTIST = 4;
    public static final long ROLE_DEVOPS = 5;
    public static final long ROLE_CLOUD = 6;
    public static final long ROLE_SOFTWARE_ENGINEER = 7;
    public static final long ROLE_ML_ENGINEER = 8;
    public static final long ROLE_CYBERSECURITY = 9;
    public static final long ROLE_BUSINESS_ANALYST = 10;

    public static final long SKILL_JAVA = 1;
    public static final long SKILL_PYTHON = 2;
    public static final long SKILL_JAVASCRIPT = 3;
    public static final long SKILL_SQL = 5;
    public static final long SKILL_SPRING_BOOT = 11;
    public static final long SKILL_REACT = 12;
    public static final long SKILL_MYSQL = 18;
    public static final long SKILL_AWS = 22;
    public static final long SKILL_DOCKER = 25;
    public static final long SKILL_SPARK = 31;

    /** An id no migration creates. */
    public static final long UNKNOWN_ID = 999_999;

    private ReferenceData() {
    }
}
