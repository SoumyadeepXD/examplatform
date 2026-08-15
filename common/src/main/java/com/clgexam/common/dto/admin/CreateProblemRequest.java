package com.clgexam.common.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record CreateProblemRequest(
        @NotBlank String title,
        @NotBlank String statement,
        String constraints,
        @JsonProperty("starter_code_java") String starterCodeJava,
        @JsonProperty("starter_code_cpp") String starterCodeCpp,
        @JsonProperty("starter_code_python") String starterCodePython,
        @Positive @JsonProperty("time_limit_ms") Integer timeLimitMs,
        @Positive @JsonProperty("memory_limit_mb") Integer memoryLimitMb
) {
}
