package com.clgexam.common.dto;

public record QrLoginResponse(
        String token,
        Long studentId,
        Long examId,
        Long sessionId,
        String examTitle,
        String startTime,
        String endTime,
        long startsInSeconds,
        long remainingSeconds
) {
    public QrLoginResponse(String token, Long studentId, Long examId, Long sessionId) {
        this(token, studentId, examId, sessionId, "", "", "", 0L, 0L);
    }
}
