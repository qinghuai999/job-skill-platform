package com.jobskill.job.mapper;

import com.jobskill.job.dto.response.PopularRoleResponse;
import com.jobskill.job.dto.response.PopularSkillResponse;
import com.jobskill.job.dto.response.TopSkillResponse;
import com.jobskill.job.repository.projection.RoleJobCount;
import com.jobskill.job.repository.projection.SkillJobCount;

public final class AnalyticsMapper {

    private AnalyticsMapper() {
    }

    public static PopularRoleResponse toPopularRole(RoleJobCount row) {
        return new PopularRoleResponse(row.roleId(), row.roleName(), row.jobCount());
    }

    public static PopularSkillResponse toPopularSkill(SkillJobCount row) {
        return new PopularSkillResponse(row.skillId(), row.skillName(), row.category(), row.jobCount());
    }

    public static TopSkillResponse toTopSkill(SkillJobCount row) {
        return new TopSkillResponse(row.skillId(), row.skillName(), row.jobCount());
    }
}
