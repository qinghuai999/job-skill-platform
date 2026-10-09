package com.jobskill.user.service;

import com.jobskill.user.dto.request.RegisterRequest;
import com.jobskill.user.dto.response.UserResponse;
import com.jobskill.user.entity.User;
import com.jobskill.user.entity.UserRole;
import com.jobskill.user.exception.ApiException;
import com.jobskill.user.exception.ErrorCode;
import com.jobskill.user.mapper.UserMapper;
import com.jobskill.user.repository.UserRepository;
import java.util.Locale;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Owns the accounts: creating them and looking them up.
 *
 * <p>Every email is normalised here (trimmed, lower-cased) before it is stored or compared, so no
 * caller has to remember to do it.
 *
 * <p>No method opens a transaction of its own. Each performs at most one write, and BCrypt is
 * slow by design: hashing inside a transaction would hold a pooled connection for the duration.
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    /** Name of the unique key on {@code users.email} in V1__create_users.sql. */
    private static final String EMAIL_UNIQUE_KEY = "uk_users_email";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    /** Self-registration always yields a {@code USER}; the role is never taken from the request. */
    public UserResponse register(RegisterRequest request) {
        User user = create(request.email(), request.password(), request.displayName(), UserRole.USER)
                .orElseThrow(() -> new ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED,
                        "An account with this email already exists"));
        log.info("Registered user {}", user.getId());
        return userMapper.toResponse(user);
    }

    /**
     * Creates an administrator unless the email already belongs to an account, which is then left
     * exactly as it is: neither its password nor its role changes.
     *
     * @return {@code true} if the account was created by this call
     */
    public boolean createAdministratorIfAbsent(String email, String rawPassword, String displayName) {
        return create(email, rawPassword, displayName, UserRole.ADMIN).isPresent();
    }

    public UserResponse getById(long userId) {
        return userRepository.findById(userId)
                .map(userMapper::toResponse)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND, "User " + userId + " does not exist"));
    }

    /** For credential checks inside the service layer; the entity must not travel further out. */
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(normalizeEmail(email));
    }

    /** @return the stored account, or empty if the email is already taken */
    private Optional<User> create(String email, String rawPassword, String displayName, UserRole role) {
        String normalizedEmail = normalizeEmail(email);
        // Answers the ordinary duplicate without hashing a password or provoking a database error.
        // It cannot be the only guard: two requests can both pass it before either inserts.
        if (userRepository.existsByEmail(normalizedEmail)) {
            return Optional.empty();
        }
        User user = new User(normalizedEmail, passwordEncoder.encode(rawPassword), displayName, role);
        try {
            // Flushed here so that a violation of the unique key surfaces inside this try block.
            return Optional.of(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateEmail(ex)) {
                log.debug("Lost a race to create an account; the email was taken between the check and the insert");
                return Optional.empty();
            }
            throw ex;
        }
    }

    /**
     * Tells a duplicate email apart from every other integrity failure (for instance a value too
     * long for its column), which must not be reported to the caller as a conflict.
     */
    private static boolean isDuplicateEmail(DataIntegrityViolationException ex) {
        // MySQL 8 qualifies the key with its table ("users.uk_users_email"), hence the suffix match.
        return ex.getCause() instanceof ConstraintViolationException violation
                && violation.getConstraintName() != null
                && violation.getConstraintName().endsWith(EMAIL_UNIQUE_KEY);
    }

    private static String normalizeEmail(String email) {
        // Locale.ROOT keeps the result independent of the server's locale: with a Turkish default locale "I"
        // lower-cases to a dotless i, and "INFO@..." would no longer match "info@...".
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
