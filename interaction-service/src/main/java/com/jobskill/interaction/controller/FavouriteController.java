package com.jobskill.interaction.controller;

import com.jobskill.interaction.dto.response.FavouriteJobResponse;
import com.jobskill.interaction.dto.response.FavouriteResponse;
import com.jobskill.interaction.security.AuthenticatedUser;
import com.jobskill.interaction.service.FavouriteService;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Favourites of the caller. The user id is always the token's subject, never a request value, and
 * the verified token itself is handed on so the service can forward it to job-service.
 */
@RestController
@RequestMapping("/api/interactions/favourites")
public class FavouriteController {

    private final FavouriteService favouriteService;

    public FavouriteController(FavouriteService favouriteService) {
        this.favouriteService = favouriteService;
    }

    @PostMapping("/{jobId}")
    @ResponseStatus(HttpStatus.CREATED)
    public FavouriteResponse addFavourite(@PathVariable @Positive long jobId, @AuthenticationPrincipal Jwt jwt) {
        return favouriteService.addFavourite(AuthenticatedUser.from(jwt).id(), jobId, jwt.getTokenValue());
    }

    @GetMapping
    public List<FavouriteJobResponse> listFavourites(@AuthenticationPrincipal Jwt jwt) {
        return favouriteService.listFavourites(AuthenticatedUser.from(jwt).id(), jwt.getTokenValue());
    }

    @GetMapping("/ids")
    public List<Long> listFavouriteJobIds(@AuthenticationPrincipal Jwt jwt) {
        return favouriteService.listFavouriteJobIds(AuthenticatedUser.from(jwt).id());
    }

    @DeleteMapping("/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFavourite(@PathVariable @Positive long jobId, @AuthenticationPrincipal Jwt jwt) {
        favouriteService.removeFavourite(AuthenticatedUser.from(jwt).id(), jobId);
    }
}
