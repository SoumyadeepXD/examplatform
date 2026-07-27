package com.clgexam.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SubmissionRequest(
        @NotNull Long studentId,
        @NotNull Long problemId,
        @NotNull Long examId,
        @NotBlank String language,
        @NotBlank String code,
        boolean autosubmit
) {
}
