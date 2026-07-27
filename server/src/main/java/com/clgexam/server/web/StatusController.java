package com.clgexam.server.web;

import java.time.Instant;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StatusController {

    @GetMapping("/api/status")
    Map<String, Object> status() {
        return Map.of(
                "status", "ok",
                "service", "coding-exam-server",
                "timestamp", Instant.now().toString()
        );
    }
}
