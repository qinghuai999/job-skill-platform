package com.jobskill.job.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Body of the service-to-service batch lookup. The upper bound keeps the IN list of the two queries
 * it triggers small; interaction-service never asks for more than 100 ids at a time.
 */
public record JobBatchRequest(
        @NotNull @Size(min = 1, max = MAX_IDS) List<@NotNull Long> ids) {

    public static final int MAX_IDS = 200;
}
