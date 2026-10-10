package com.jobskill.job.repository;

import com.jobskill.job.entity.Skill;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    List<Skill> findAllByOrderByNameAsc();

    Optional<Skill> findByNameIgnoreCase(String name);

    /**
     * Ids of the skills whose name contains the pattern's text as whole words, so "java" finds Java
     * but not JavaScript, and "spring" finds Spring Boot.
     *
     * @param wholeWordsPattern built by {@link LikePattern#wholeWordsIgnoreCase(String)}
     */
    @Query("SELECT skill.id FROM Skill skill "
            + "WHERE CONCAT(' ', LOWER(skill.name), ' ') LIKE :wholeWordsPattern ESCAPE '!'")
    List<Long> findIdsByNameContainingWords(@Param("wholeWordsPattern") String wholeWordsPattern);
}
