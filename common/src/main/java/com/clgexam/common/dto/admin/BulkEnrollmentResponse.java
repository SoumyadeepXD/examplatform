package com.clgexam.common.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BulkEnrollmentResponse(
        @JsonProperty("exam_id") Long examId,
        @JsonProperty("assigned_count") int assignedCount,
        @JsonProperty("skipped_duplicates") int skippedDuplicates,
        @JsonProperty("missing_students") int missingStudents,
        @JsonProperty("total_rows") int totalRows
) {
}
