package com.jobskill.job.entity;

/** Stored in {@code skills.category}; the codes are documented in that column's SQL comment. */
public enum SkillCategory implements CodedEnum {

    PROGRAMMING_LANGUAGE(0),
    FRAMEWORK(1),
    DATABASE(2),
    CLOUD(3),
    DEVOPS(4),
    DATA(5),
    AI_ML(6);

    private final int code;

    SkillCategory(int code) {
        this.code = code;
    }

    @Override
    public int code() {
        return code;
    }

    public static SkillCategory fromCode(int code) {
        return CodedEnum.fromCode(SkillCategory.class, code);
    }
}
