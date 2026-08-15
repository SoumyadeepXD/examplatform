package com.clgexam.server.web;

import com.clgexam.common.dto.ViolationRequest;
import com.clgexam.server.service.ViolationService;
import com.clgexam.server.service.RateLimiterService;
import com.clgexam.server.web.error.TooManyRequestsException;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class ViolationController {

    private final ViolationService violationService;
    private final RateLimiterService rateLimiterService;

    public ViolationController(ViolationService violationService, RateLimiterService rateLimiterService) {
        this.violationService = violationService;
        this.rateLimiterService = rateLimiterService;
    }

    @PostMapping("/api/violations")
    public ResponseEntity<Map<String, Object>> recordViolation(@Valid @RequestBody ViolationRequest request) {
        if (!rateLimiterService.tryConsumeViolation(String.valueOf(request.sessionId()))) {
            throw new TooManyRequestsException("Violation report rate limit exceeded.");
        }
        var entity = violationService.recordViolation(request);
        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "violationId", entity.getId()
        ));
    }

    @PostMapping("/api/violations/{violationId}/footage")
    public ResponseEntity<Map<String, String>> uploadFootage(
            @PathVariable Long violationId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "0") int durationSeconds
    ) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Empty file payload"));
        }

        try {
            File uploadDir = new File("uploads/footage");
            if (!uploadDir.exists()) {
                uploadDir.mkdirs();
            }

            String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "clip.avi";
            String savedFilename = "violation_" + violationId + "_" + System.currentTimeMillis() + "_" + originalFilename;
            File dest = new File(uploadDir, savedFilename);

            file.transferTo(dest);

            violationService.saveFootage(violationId, dest.getAbsolutePath(), durationSeconds);

            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "status", "uploaded",
                    "filePath", dest.getAbsolutePath()
            ));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to store footage: " + e.getMessage()));
        }
    }
}
