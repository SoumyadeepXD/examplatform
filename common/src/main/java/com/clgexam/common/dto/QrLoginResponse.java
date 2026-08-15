package com.clgexam.common.dto;

public record QrLoginResponse(
        String token,
        Long studentId,
        Long examId,
        Long sessionId
) {
}
