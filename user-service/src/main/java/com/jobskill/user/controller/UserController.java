package com.jobskill.user.controller;

import com.jobskill.user.dto.response.UserResponse;
import com.jobskill.user.security.AuthenticatedUser;
import com.jobskill.user.service.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Read from the database rather than echoed from the token, so the caller sees the account as
     * it is now, and learns through a 404 if it was removed after the token was issued.
     */
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return userService.getById(AuthenticatedUser.from(jwt).id());
    }
}
