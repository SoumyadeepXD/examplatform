package com.clgexam.common.dto.admin;

import com.clgexam.common.model.QuestionType;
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
        @JsonProperty("memory_limit_mb") int memoryLimitMb,
        @JsonProperty("question_type") QuestionType questionType,
        @JsonProperty("max_marks") int maxMarks,
        @JsonProperty("options_json") String optionsJson,
        @JsonProperty("word_limit") Integer wordLimit,
        String rubric
) {
    public ProblemResponse(
            Long id,
            Long examId,
            String title,
            String statement,
            String constraints,
            String starterCodeJava,
            String starterCodeCpp,
            String starterCodePython,
            int timeLimitMs,
            int memoryLimitMb
    ) {
        this(id, examId, title, statement, constraints, starterCodeJava, starterCodeCpp, starterCodePython,
                timeLimitMs, memoryLimitMb, QuestionType.CODING, 100, null, null, null);
    }
}
