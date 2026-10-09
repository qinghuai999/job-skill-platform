package com.jobskill.job.dto.response;

import java.util.List;

/**
 * The contract's pagination envelope. Spring's own {@code Page} is not returned directly because its
 * JSON shape is an implementation detail of the framework and has changed between versions.
 *
 * @param page zero-based page index
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> empty(int page, int size) {
        return new PageResponse<>(List.of(), page, size, 0, 0);
    }
}
