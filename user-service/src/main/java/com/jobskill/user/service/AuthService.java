package com.jobskill.user.service;

import com.jobskill.user.dto.request.LoginRequest;
import com.jobskill.user.dto.response.LoginResponse;
import com.jobskill.user.entity.User;
import com.jobskill.user.exception.ApiException;
import com.jobskill.user.exception.ErrorCode;
import com.jobskill.user.mapper.UserMapper;
import com.jobskill.user.security.AccessToken;
import com.jobskill.user.security.AccessTokenIssuer;
import com.jobskill.user.security.BcryptLimits;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Checks credentials and hands out access tokens. */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokenIssuer;
    private final UserMapper userMapper;

    /**
     * Hash of a password nobody knows, checked when the email is unknown so that this case costs
     * one BCrypt comparison exactly like a wrong password does. Without it the response time would
     * reveal which emails are registered even though the response body does not.
     */
    private final String unknownAccountPasswordHash;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder,
            AccessTokenIssuer accessTokenIssuer, UserMapper userMapper) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenIssuer = accessTokenIssuer;
        this.userMapper = userMapper;
        this.unknownAccountPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public LoginResponse login(LoginRequest request) {
        Optional<User> account = userService.findByEmail(request.email());
        String storedHash = account.map(User::getPasswordHash).orElse(unknownAccountPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), storedHash)
                // BCrypt ignores input past its limit, so a correct password with anything appended would match too.
                && BcryptLimits.fits(request.password());

        if (account.isEmpty() || !passwordMatches) {
            // The reason goes to the log only, and without the submitted email (people mistype passwords
            // into that field). The caller gets one and the same answer for both cases.
            if (account.isPresent()) {
                log.info("Rejected login: wrong password for user {}", account.get().getId());
            } else {
                log.info("Rejected login: unknown email");
            }
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Invalid email or password");
        }

        User user = account.get();
        AccessToken token = accessTokenIssuer.issue(user.getId(), user.getRole());
        return new LoginResponse(token.value(), token.expiresInSeconds(), userMapper.toResponse(user));
    }
}
