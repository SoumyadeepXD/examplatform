package com.clgexam.common.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ProblemResponse(
        Long id,
        @JsonProperty("exam_id") Long examId,
        String title,
        String statement,
        String constraints,
        @JsonProperty("starter_code_java") String starterCodeJava,
        @JsonProperty("starter_code_cpp") String starterCodeCpp,
        @JsonProperty("starter_code_python") String starterCodePython,
        @JsonProperty("time_limit_ms") int timeLimitMs,
        @JsonProperty("memory_limit_mb") int memoryLimitMb
) {
}
