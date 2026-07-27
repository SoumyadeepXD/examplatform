package com.clgexam.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record QrLoginRequest(
        @NotBlank String rawPayload,
        @NotNull Long examId
) {
}
