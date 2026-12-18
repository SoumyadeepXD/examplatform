package com.clgexam.common.dto.admin;

import com.clgexam.common.model.QuestionType;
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
        @Positive @JsonProperty("memory_limit_mb") Integer memoryLimitMb,
        @JsonProperty("question_type") QuestionType questionType,
        @Positive @JsonProperty("max_marks") Integer maxMarks,
        @JsonProperty("options_json") String optionsJson,
        @JsonProperty("correct_option") String correctOption,
        @Positive @JsonProperty("word_limit") Integer wordLimit,
        String rubric
) {
    public CreateProblemRequest(
            String title,
            String statement,
            String constraints,
            String starterCodeJava,
            String starterCodeCpp,
            String starterCodePython,
            Integer timeLimitMs,
            Integer memoryLimitMb
    ) {
        this(title, statement, constraints, starterCodeJava, starterCodeCpp, starterCodePython,
                timeLimitMs, memoryLimitMb, QuestionType.CODING, 100, null, null, null, null);
    }
}
