package com.clgexam.common.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record BatchSubmissionRequest(
        @NotNull Long studentId,
        @NotNull Long examId,
        boolean autosubmit,
        @NotNull @Valid List<AnswerItem> answers
) {
    public record AnswerItem(
            @NotNull Long problemId,
            @NotBlank String language,
            @NotNull String code
    ) {
    }
}
