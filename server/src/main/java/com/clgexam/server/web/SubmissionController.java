package com.clgexam.server.web;

import com.clgexam.common.dto.BatchSubmissionRequest;
import com.clgexam.common.dto.BatchSubmissionResponse;
import com.clgexam.common.dto.SubmissionRequest;
import com.clgexam.common.dto.SubmissionResponse;
import com.clgexam.server.service.SubmissionService;
import com.clgexam.server.service.RateLimiterService;
import com.clgexam.server.web.error.TooManyRequestsException;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SubmissionController {

    private final SubmissionService submissionService;
    private final RateLimiterService rateLimiterService;

    public SubmissionController(SubmissionService submissionService, RateLimiterService rateLimiterService) {
        this.submissionService = submissionService;
        this.rateLimiterService = rateLimiterService;
    }

    @PostMapping("/api/submissions")
    public ResponseEntity<SubmissionResponse> submit(@Valid @RequestBody SubmissionRequest request) {
        if (!rateLimiterService.tryConsumeSubmission(request.studentId())) {
            throw new TooManyRequestsException("Submission rate limit exceeded. Please wait before retrying.");
        }
        return ResponseEntity.accepted().body(submissionService.submit(request));
    }

    @PostMapping("/api/submissions/batch")
    public ResponseEntity<BatchSubmissionResponse> submitBatch(@Valid @RequestBody BatchSubmissionRequest request) {
        return ResponseEntity.accepted().body(submissionService.submitBatch(request));
    }

    @PostMapping("/api/submissions/autosave")
    public ResponseEntity<Void> autosave(@Valid @RequestBody SubmissionRequest request) {
        submissionService.autosave(request);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/api/submissions/draft")
    public ResponseEntity<Map<String, String>> getDraft(
            @RequestParam Long studentId,
            @RequestParam Long examId,
            @RequestParam Long problemId
    ) {
        String code = submissionService.getDraft(studentId, examId, problemId);
        return ResponseEntity.ok(Map.of("code", code));
    }
}
