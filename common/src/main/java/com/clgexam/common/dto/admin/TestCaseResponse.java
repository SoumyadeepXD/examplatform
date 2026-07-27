package com.clgexam.common.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TestCaseResponse(
        Long id,
        @JsonProperty("problem_id") Long problemId,
        String input,
        @JsonProperty("expected_output") String expectedOutput,
        @JsonProperty("is_sample") boolean sample
) {
}
