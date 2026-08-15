package com.clgexam.server.service;

import com.clgexam.common.dto.ViolationRequest;
import com.clgexam.server.domain.ExamSessionEntity;
import com.clgexam.server.domain.ViolationEntity;
import com.clgexam.server.repository.ExamSessionRepository;
import com.clgexam.server.repository.ViolationRepository;
import com.clgexam.server.web.error.NotFoundException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;

@Service
public class ViolationService {

    private final ViolationRepository violationRepository;
    private final ExamSessionRepository examSessionRepository;
    private final com.clgexam.server.repository.ViolationFootageRepository violationFootageRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public ViolationService(ViolationRepository violationRepository,
                            ExamSessionRepository examSessionRepository,
                            com.clgexam.server.repository.ViolationFootageRepository violationFootageRepository,
                            SimpMessagingTemplate messagingTemplate) {
        this.violationRepository = violationRepository;
        this.examSessionRepository = examSessionRepository;
        this.violationFootageRepository = violationFootageRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public ViolationEntity recordViolation(ViolationRequest request) {
        ExamSessionEntity session = examSessionRepository.findById(request.sessionId())
                .orElseThrow(() -> new NotFoundException("Session not found: " + request.sessionId()));

        // 1. Classification
        String severity = "SOFT";
        String type = request.type();
        if ("CLOSE_ATTEMPT".equals(type) || "HOOK_TAMPER".equals(type) || "EXTRA_MONITOR".equals(type) || "ANOMALY_MULTIPLE_FACES".equals(type)) {
            severity = "HARD";
        }

        // Save violation
        ViolationEntity violation = new ViolationEntity(session, type, request.detail(), severity);
        violation = violationRepository.save(violation);
        System.out.println("Recorded " + severity + " violation " + type + " for session ID " + request.sessionId());

        // 2. Escalation logic
        boolean shouldEscalate = "HARD".equals(severity);
        if (!shouldEscalate && "FOCUS_LOST".equals(type)) {
            long focusLostCount = violationRepository.countBySession_IdAndType(request.sessionId(), "FOCUS_LOST");
            if (focusLostCount >= 3) {
                shouldEscalate = true;
                System.out.println("Session ID " + request.sessionId() + " escalated: 3rd FOCUS_LOST detected.");
            }
        }

        // 3. Perform escalation action
        if (shouldEscalate) {
            session.setStatus("VIOLATED");
            examSessionRepository.save(session);

            String destination = "/topic/exam/" + session.getExam().getId() + "/student/" + session.getStudent().getId();
            Map<String, String> payload = Map.of(
                    "type", "FORCE_SUBMIT_AND_SHUTDOWN",
                    "detail", type + ": " + (request.detail() != null ? request.detail() : "")
            );
            messagingTemplate.convertAndSend(destination, payload);
            System.out.println("Escalation triggered for session ID " + request.sessionId() + ". FORCE_SUBMIT_AND_SHUTDOWN pushed.");
        }

        return violation;
    }

    @Transactional
    public void saveFootage(Long violationId, String filePath, int durationSeconds) {
        ViolationEntity violation = violationRepository.findById(violationId)
                .orElseThrow(() -> new NotFoundException("Violation not found: " + violationId));
        com.clgexam.server.domain.ViolationFootageEntity footage =
                new com.clgexam.server.domain.ViolationFootageEntity(violation, filePath, durationSeconds);
        violationFootageRepository.save(footage);
        System.out.println("Saved violation footage for violation ID " + violationId + " at " + filePath);
    }
}
