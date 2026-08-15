package com.clgexam.common.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

public record AddTestCaseRequest(
        @NotNull String input,
        @NotNull @JsonProperty("expected_output") String expectedOutput,
        @JsonProperty("is_sample") Boolean sample
) {
}
