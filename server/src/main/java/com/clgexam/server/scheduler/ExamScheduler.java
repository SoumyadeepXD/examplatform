package com.clgexam.server.scheduler;

import com.clgexam.common.dto.TimeSyncResponse;
import com.clgexam.server.domain.ExamEntity;
import com.clgexam.server.domain.ExamSessionEntity;
import com.clgexam.server.repository.ExamRepository;
import com.clgexam.server.repository.ExamSessionRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ExamScheduler {

    private final ExamRepository examRepository;
    private final ExamSessionRepository examSessionRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public ExamScheduler(
            ExamRepository examRepository,
            ExamSessionRepository examSessionRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.examRepository = examRepository;
        this.examSessionRepository = examSessionRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Scheduled(fixedRate = 15000)
    public void broadcastTime() {
        List<ExamEntity> exams = examRepository.findAll();
        LocalDateTime now = LocalDateTime.now();
        for (ExamEntity exam : exams) {
            boolean started = !now.isBefore(exam.getStartTime());
            long startsInSeconds = started ? 0 : Math.max(0, Duration.between(now, exam.getStartTime()).toSeconds());
            long remainingSeconds = 0;
            if (now.isBefore(exam.getEndTime())) {
                remainingSeconds = Duration.between(now, exam.getEndTime()).toSeconds();
            }
            TimeSyncResponse response = new TimeSyncResponse(
                    "TIME_SYNC",
                    now.toString(),
                    exam.getEndTime().toString(),
                    Math.max(0, remainingSeconds),
                    startsInSeconds,
                    started
            );
            messagingTemplate.convertAndSend("/topic/exam/" + exam.getId() + "/time", response);
        }
    }

    @Scheduled(fixedRate = 5000)
    @Transactional
    public void checkForcedSubmissions() {
        LocalDateTime now = LocalDateTime.now();
        List<ExamSessionEntity> activeSessions = examSessionRepository.findActiveSessionsAfterEndTime("ACTIVE", now);
        for (ExamSessionEntity session : activeSessions) {
            Map<String, String> payload = Map.of("type", "FORCE_SUBMIT");
            String destination = "/topic/exam/" + session.getExam().getId() + "/student/" + session.getStudent().getId();
            messagingTemplate.convertAndSend(destination, payload);

            session.setStatus("SUBMITTED");
            examSessionRepository.save(session);
        }
    }

    @Scheduled(fixedRate = 5000)
    @Transactional
    public void checkHeartbeats() {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(15);
        List<ExamSessionEntity> disconnectedSessions = examSessionRepository.findSessionsWithMissedHeartbeats("ACTIVE", threshold);
        for (ExamSessionEntity session : disconnectedSessions) {
            session.setStatus("DISCONNECTED");
            examSessionRepository.save(session);
            System.out.println("Session " + session.getId() + " marked DISCONNECTED due to missed heartbeats.");
        }
    }
}
