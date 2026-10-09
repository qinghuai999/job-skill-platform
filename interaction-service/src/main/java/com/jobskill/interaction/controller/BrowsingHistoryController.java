package com.jobskill.interaction.controller;

import com.jobskill.interaction.dto.response.HistoryJobResponse;
import com.jobskill.interaction.dto.response.HistoryResponse;
import com.jobskill.interaction.security.AuthenticatedUser;
import com.jobskill.interaction.service.BrowsingHistoryService;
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

/** Browsing history of the caller. As with favourites, the user id is always the token's subject. */
@RestController
@RequestMapping("/api/interactions/history")
public class BrowsingHistoryController {

    private final BrowsingHistoryService browsingHistoryService;

    public BrowsingHistoryController(BrowsingHistoryService browsingHistoryService) {
        this.browsingHistoryService = browsingHistoryService;
    }

    /** Answers 200, not 201: the same request either creates the entry or refreshes an existing one. */
    @PostMapping("/{jobId}")
    public HistoryResponse recordView(@PathVariable @Positive long jobId, @AuthenticationPrincipal Jwt jwt) {
        return browsingHistoryService.recordView(AuthenticatedUser.from(jwt).id(), jobId);
    }

    @GetMapping
    public List<HistoryJobResponse> listHistory(@AuthenticationPrincipal Jwt jwt) {
        return browsingHistoryService.listHistory(AuthenticatedUser.from(jwt).id(), jwt.getTokenValue());
    }

    @DeleteMapping("/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeEntry(@PathVariable @Positive long jobId, @AuthenticationPrincipal Jwt jwt) {
        browsingHistoryService.removeEntry(AuthenticatedUser.from(jwt).id(), jobId);
    }
}
