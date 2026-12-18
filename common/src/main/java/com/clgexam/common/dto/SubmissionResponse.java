package com.clgexam.common.dto;

import com.clgexam.common.model.GradingStatus;
import com.clgexam.common.model.Verdict;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record SubmissionResponse(
        @JsonProperty("submission_id") Long submissionId,
        Verdict verdict,
        int score,
        String diagnostic,
        @JsonProperty("test_cases") List<TestCaseResult> testCases,
        @JsonProperty("grading_status") GradingStatus gradingStatus
) {

    public SubmissionResponse(
            Long submissionId,
            Verdict verdict,
            int score,
            String diagnostic,
            List<TestCaseResult> testCases
    ) {
        this(submissionId, verdict, score, diagnostic, testCases, GradingStatus.AUTO_GRADED);
    }

    public record TestCaseResult(
            @JsonProperty("case_index") int caseIndex,
            boolean passed,
            Verdict verdict
    ) {
    }
}
