package com.clgexam.common.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record GradeSubmissionRequest(
        @NotNull @Min(0) Integer marks,
        @JsonProperty("teacher_feedback") String teacherFeedback
) {
}
