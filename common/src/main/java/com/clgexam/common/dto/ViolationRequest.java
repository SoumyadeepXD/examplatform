package com.clgexam.common.dto;

public record ViolationRequest(
        Long sessionId,
        String type,
        String detail
) {
}
