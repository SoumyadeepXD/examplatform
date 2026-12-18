package com.clgexam.common.dto;

public record TimeSyncResponse(
        String type,
        String serverTime,
        String endTime,
        long remainingSeconds,
        long startsInSeconds,
        boolean started
) {
    public TimeSyncResponse(String type, String serverTime, String endTime, long remainingSeconds) {
        this(type, serverTime, endTime, remainingSeconds, 0L, true);
    }
}
