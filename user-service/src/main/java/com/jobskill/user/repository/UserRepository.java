package com.jobskill.user.repository;

import com.jobskill.user.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Callers pass emails in canonical form (trimmed, lower-case); this layer does not normalise. */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
