package com.jobskill.job.service;

import com.jobskill.job.dto.response.CompanyResponse;
import com.jobskill.job.dto.response.RoleResponse;
import com.jobskill.job.dto.response.SkillResponse;
import com.jobskill.job.mapper.ReferenceDataMapper;
import com.jobskill.job.repository.CompanyRepository;
import com.jobskill.job.repository.JobRoleRepository;
import com.jobskill.job.repository.SkillRepository;
import java.util.List;
import org.springframework.stereotype.Service;

/** The lists the comparison page and the admin job form choose from. Each is sorted by name in SQL. */
@Service
public class ReferenceDataService {

    private final JobRoleRepository jobRoleRepository;
    private final SkillRepository skillRepository;
    private final CompanyRepository companyRepository;

    public ReferenceDataService(JobRoleRepository jobRoleRepository, SkillRepository skillRepository,
            CompanyRepository companyRepository) {
        this.jobRoleRepository = jobRoleRepository;
        this.skillRepository = skillRepository;
        this.companyRepository = companyRepository;
    }

    public List<RoleResponse> listRoles() {
        return jobRoleRepository.findAllByOrderByNameAsc().stream().map(ReferenceDataMapper::toResponse).toList();
    }

    public List<SkillResponse> listSkills() {
        return skillRepository.findAllByOrderByNameAsc().stream().map(ReferenceDataMapper::toResponse).toList();
    }

    public List<CompanyResponse> listCompanies() {
        return companyRepository.findAllByOrderByNameAsc().stream().map(ReferenceDataMapper::toResponse).toList();
    }
}
