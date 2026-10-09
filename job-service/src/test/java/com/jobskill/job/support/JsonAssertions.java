package com.jobskill.job.support;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.test.web.servlet.ResultMatcher;

/** Assertions on lists of jobs in a JSON response. */
public final class JsonAssertions {

    private JsonAssertions() {
    }

    /** The response is 200 and the array at {@code arrayPath} holds exactly these jobs, in this order. */
    public static ResultMatcher jobIds(String arrayPath, long... expectedIds) {
        return result -> {
            status().isOk().match(result);
            if (expectedIds.length == 0) {
                jsonPath(arrayPath, hasSize(0)).match(result);
            } else {
                jsonPath(arrayPath + "[*].id", contains(ints(expectedIds))).match(result);
            }
        };
    }

    /** Ids as the JSON parser of the tests reads them back: numbers of this size become Integer. */
    public static Integer[] ints(long... values) {
        Integer[] result = new Integer[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = Math.toIntExact(values[i]);
        }
        return result;
    }
}
