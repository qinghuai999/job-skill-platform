package com.jobskill.user.mapper;

import com.jobskill.user.dto.response.UserResponse;
import com.jobskill.user.entity.User;
import org.springframework.stereotype.Component;

/** The only place that decides which account fields leave the service; the password hash is not one of them. */
@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole().name());
    }
}
