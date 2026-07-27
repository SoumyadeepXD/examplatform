package com.clgexam.common.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record EnrollStudentsRequest(
        @NotEmpty @JsonProperty("student_ids") List<@Positive Long> studentIds
) {
}
