package com.clgexam.server.web;

import com.clgexam.common.dto.ViolationRequest;
import com.clgexam.server.service.ViolationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ViolationController {

    private final ViolationService violationService;

    public ViolationController(ViolationService violationService) {
        this.violationService = violationService;
    }

    @PostMapping("/api/violations")
    public ResponseEntity<Void> recordViolation(@Valid @RequestBody ViolationRequest request) {
        violationService.recordViolation(request);
        return ResponseEntity.ok().build();
    }
}
