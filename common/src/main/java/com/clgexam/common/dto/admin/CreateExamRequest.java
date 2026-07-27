package com.clgexam.common.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDateTime;

public record CreateExamRequest(
        @NotBlank String title,
        @NotNull @JsonProperty("start_time") LocalDateTime startTime,
        @NotNull @JsonProperty("end_time") LocalDateTime endTime,
        @Positive @JsonProperty("duration_minutes") int durationMinutes
) {

    @AssertTrue(message = "start_time must be before end_time")
    public boolean isTimeWindowValid() {
        return startTime == null || endTime == null || startTime.isBefore(endTime);
    }
}
