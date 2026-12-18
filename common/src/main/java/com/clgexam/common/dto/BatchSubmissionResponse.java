package com.clgexam.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record BatchSubmissionResponse(
        @JsonProperty("exam_id") Long examId,
        @JsonProperty("student_id") Long studentId,
        @JsonProperty("submitted_count") int submittedCount,
        String message,
        List<SubmissionResponse> results
) {
}
