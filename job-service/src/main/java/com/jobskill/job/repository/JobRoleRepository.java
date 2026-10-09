package com.jobskill.job.repository;

import com.jobskill.job.entity.JobRole;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobRoleRepository extends JpaRepository<JobRole, Long> {

    List<JobRole> findAllByOrderByNameAsc();
}
