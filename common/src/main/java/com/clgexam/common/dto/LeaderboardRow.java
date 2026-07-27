package com.clgexam.common.dto;

public record LeaderboardRow(
        int rank,
        Long studentId,
        String studentName,
        int totalScore,
        int problemsSolved,
        String lastSubmissionAt
) {
}
