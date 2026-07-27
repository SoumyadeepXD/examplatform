package com.clgexam.common.dto.admin;

import com.clgexam.common.model.ExamStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;

public record ExamResponse(
        Long id,
        String title,
        @JsonProperty("start_time") LocalDateTime startTime,
        @JsonProperty("end_time") LocalDateTime endTime,
        @JsonProperty("duration_minutes") int durationMinutes,
        ExamStatus status
) {
}
