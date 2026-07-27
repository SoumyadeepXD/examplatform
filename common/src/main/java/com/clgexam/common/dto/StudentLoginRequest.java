package com.clgexam.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record StudentLoginRequest(
        @NotBlank String enrollmentNo,
        @NotBlank String registrationNo,
        @NotNull Long examId
) {
}
