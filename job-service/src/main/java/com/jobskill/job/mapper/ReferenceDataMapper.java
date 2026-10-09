package com.jobskill.job.mapper;

import com.jobskill.job.dto.response.CompanyResponse;
import com.jobskill.job.dto.response.RoleResponse;
import com.jobskill.job.dto.response.SkillResponse;
import com.jobskill.job.entity.Company;
import com.jobskill.job.entity.JobRole;
import com.jobskill.job.entity.Skill;

public final class ReferenceDataMapper {

    private ReferenceDataMapper() {
    }

    public static RoleResponse toResponse(JobRole role) {
        return new RoleResponse(role.getId(), role.getName(), role.getCategory());
    }

    public static SkillResponse toResponse(Skill skill) {
        return new SkillResponse(skill.getId(), skill.getName(), skill.getCategory());
    }

    public static CompanyResponse toResponse(Company company) {
        return new CompanyResponse(company.getId(), company.getName(), company.getIndustry());
    }
}
