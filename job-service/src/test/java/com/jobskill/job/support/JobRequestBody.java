package com.jobskill.job.support;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * Builds the JSON body of {@code POST /api/jobs} and {@code PUT /api/jobs/{id}}: starts valid, and a
 * test changes or removes the one field it wants to be wrong.
 */
public final class JobRequestBody {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final Map<String, Object> fields = new LinkedHashMap<>();

    private JobRequestBody() {
        fields.put("roleId", ReferenceData.ROLE_BACKEND);
        fields.put("title", "Backend Developer");
        fields.put("companyName", "ABC Technology");
        fields.put("location", "Sydney");
        fields.put("salaryMin", 110000);
        fields.put("salaryMax", 140000);
        fields.put("employmentType", "FULL_TIME");
        fields.put("postedDate", "2026-06-15");
        fields.put("description", "Build and run our APIs.");
        fields.put("skillIds", List.of(ReferenceData.SKILL_JAVA, ReferenceData.SKILL_SPRING_BOOT));
    }

    public static JobRequestBody valid() {
        return new JobRequestBody();
    }

    /** A {@code null} value is sent as JSON null. */
    public JobRequestBody with(String field, Object value) {
        fields.put(field, value);
        return this;
    }

    public JobRequestBody without(String field) {
        fields.remove(field);
        return this;
    }

    public String json() {
        return JSON.writeValueAsString(fields);
    }
}
