package com.clgexam.common.dto;

public record TimeSyncResponse(
        String type,
        String serverTime,
        String endTime,
        long remainingSeconds
) {
}
