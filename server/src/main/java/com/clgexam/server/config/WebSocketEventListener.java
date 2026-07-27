package com.clgexam.server.config;

import com.clgexam.common.dto.TimeSyncResponse;
import com.clgexam.server.domain.ExamEntity;
import com.clgexam.server.repository.ExamRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;

@Component
public class WebSocketEventListener {

    private final SimpMessagingTemplate messagingTemplate;
    private final ExamRepository examRepository;

    public WebSocketEventListener(SimpMessagingTemplate messagingTemplate, ExamRepository examRepository) {
        this.messagingTemplate = messagingTemplate;
        this.examRepository = examRepository;
    }

    @EventListener
    public void handleSessionSubscribe(SessionSubscribeEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String destination = headerAccessor.getDestination();
        if (destination != null && destination.startsWith("/topic/exam/") && destination.endsWith("/time")) {
            // Destination looks like /topic/exam/{examId}/time
            String[] segments = destination.split("/");
            if (segments.length >= 4) {
                try {
                    Long examId = Long.parseLong(segments[3]);
                    examRepository.findById(examId).ifPresent(exam -> {
                        LocalDateTime now = LocalDateTime.now();
                        long remainingSeconds = 0;
                        if (now.isBefore(exam.getEndTime())) {
                            remainingSeconds = Duration.between(now, exam.getEndTime()).toSeconds();
                        }
                        TimeSyncResponse response = new TimeSyncResponse(
                                "TIME_SYNC",
                                now.toString(),
                                exam.getEndTime().toString(),
                                Math.max(0, remainingSeconds)
                        );
                        messagingTemplate.convertAndSend(destination, response);
                    });
                } catch (NumberFormatException e) {
                    // Ignore
                }
            }
        }
    }
}
