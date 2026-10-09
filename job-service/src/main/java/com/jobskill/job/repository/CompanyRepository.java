package com.jobskill.job.repository;

import com.jobskill.job.entity.Company;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, Long> {

    List<Company> findAllByOrderByNameAsc();

    /**
     * The comparison runs in MySQL with the column's own collation, so it agrees with the unique key
     * on {@code companies.name}: a name this method does not find can always be inserted.
     */
    Optional<Company> findByNameIgnoreCase(String name);
}
