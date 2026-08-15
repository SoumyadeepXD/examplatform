package com.clgexam.server.service;

import com.clgexam.common.dto.LeaderboardRow;
import com.clgexam.common.model.Verdict;
import com.clgexam.server.domain.ExamSessionEntity;
import com.clgexam.server.domain.SubmissionEntity;
import com.clgexam.server.repository.ExamSessionRepository;
import com.clgexam.server.repository.SubmissionRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import jakarta.annotation.PreDestroy;

@Service
public class LeaderboardService {

    private final ExamSessionRepository examSessionRepository;
    private final SubmissionRepository submissionRepository;
    private final SimpMessagingTemplate messagingTemplate;
    
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private final ConcurrentHashMap<Long, Boolean> pendingBroadcasts = new ConcurrentHashMap<>();

    public LeaderboardService(
            ExamSessionRepository examSessionRepository,
            SubmissionRepository submissionRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.examSessionRepository = examSessionRepository;
        this.submissionRepository = submissionRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional(readOnly = true)
    public List<LeaderboardRow> getLeaderboard(Long examId) {
        // 1. Get active student IDs from sessions
        List<ExamSessionEntity> activeSessions = examSessionRepository.findByExam_IdAndStatusIn(
                examId,
                List.of("ACTIVE", "SUBMITTED")
        );
        Set<Long> activeStudentIds = activeSessions.stream()
                .map(s -> s.getStudent().getId())
                .collect(Collectors.toSet());

        Map<Long, String> studentNames = activeSessions.stream()
                .collect(Collectors.toMap(s -> s.getStudent().getId(), s -> s.getStudent().getName(), (a, b) -> a));

        // 2. Fetch all non-draft submissions for the exam
        List<SubmissionEntity> allSubs = submissionRepository.findByExam_IdAndVerdictNot(examId, Verdict.DRAFT);

        // Map of Student ID -> Map of Problem ID -> Best Score Submission
        Map<Long, Map<Long, SubmissionEntity>> studentBestSubs = new HashMap<>();
        // Map of Student ID -> Total attempts count
        Map<Long, Integer> studentTotalAttempts = new HashMap<>();

        for (SubmissionEntity sub : allSubs) {
            Long studentId = sub.getStudent().getId();
            if (!activeStudentIds.contains(studentId)) {
                continue;
            }

            studentTotalAttempts.put(studentId, studentTotalAttempts.getOrDefault(studentId, 0) + 1);

            Long problemId = sub.getProblem().getId();
            Map<Long, SubmissionEntity> problemBest = studentBestSubs.computeIfAbsent(studentId, k -> new HashMap<>());
            SubmissionEntity currentBest = problemBest.get(problemId);

            if (currentBest == null || sub.getScore() > currentBest.getScore()) {
                problemBest.put(problemId, sub);
            }
        }

        // 3. Compile candidates
        List<Candidate> candidates = new ArrayList<>();
        DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

        for (Long studentId : activeStudentIds) {
            String name = studentNames.getOrDefault(studentId, "Unknown");
            Map<Long, SubmissionEntity> bests = studentBestSubs.getOrDefault(studentId, Collections.emptyMap());

            int totalScore = 0;
            int problemsSolved = 0;
            LocalDateTime lastSubmissionAt = null;

            for (SubmissionEntity sub : bests.values()) {
                totalScore += sub.getScore();
                if (sub.getVerdict() == Verdict.AC) {
                    problemsSolved++;
                }
                if (lastSubmissionAt == null || sub.getSubmittedAt().isAfter(lastSubmissionAt)) {
                    lastSubmissionAt = sub.getSubmittedAt();
                }
            }

            int attempts = studentTotalAttempts.getOrDefault(studentId, 0);
            candidates.add(new Candidate(studentId, name, totalScore, problemsSolved, lastSubmissionAt, attempts));
        }

        // 4. Sort candidates according to tie-break logic:
        //    a. totalScore (descending)
        //    b. totalAttempts (ascending)
        //    c. lastSubmissionAt (ascending - earlier completion first)
        candidates.sort((a, b) -> {
            if (b.totalScore != a.totalScore) {
                return Integer.compare(b.totalScore, a.totalScore);
            }
            if (a.attempts != b.attempts) {
                return Integer.compare(a.attempts, b.attempts);
            }
            if (a.lastSubmissionAt == null && b.lastSubmissionAt == null) return 0;
            if (a.lastSubmissionAt == null) return 1;
            if (b.lastSubmissionAt == null) return -1;
            return a.lastSubmissionAt.compareTo(b.lastSubmissionAt);
        });

        // 5. Build DTO list with ranks
        List<LeaderboardRow> rows = new ArrayList<>();
        int rank = 1;
        for (int i = 0; i < candidates.size(); i++) {
            Candidate c = candidates.get(i);
            if (i > 0) {
                Candidate prev = candidates.get(i - 1);
                boolean sameRank = prev.totalScore == c.totalScore
                        && prev.attempts == c.attempts
                        && Objects.equals(prev.lastSubmissionAt, c.lastSubmissionAt);
                if (!sameRank) {
                    rank = i + 1;
                }
            }
            String lastSubStr = c.lastSubmissionAt != null ? c.lastSubmissionAt.format(formatter) : "";
            rows.add(new LeaderboardRow(rank, c.studentId, c.name, c.totalScore, c.problemsSolved, lastSubStr));
        }

        return rows;
    }

    public void scheduleBroadcast(Long examId) {
        if (pendingBroadcasts.putIfAbsent(examId, true) == null) {
            scheduler.schedule(() -> {
                pendingBroadcasts.remove(examId);
                executeBroadcast(examId);
            }, 1, TimeUnit.SECONDS);
        }
    }

    @Transactional(readOnly = true)
    protected void executeBroadcast(Long examId) {
        try {
            List<LeaderboardRow> rows = getLeaderboard(examId);
            String destination = "/topic/exam/" + examId + "/leaderboard";
            messagingTemplate.convertAndSend(destination, rows);
            System.out.println("Broadcasted updated leaderboard for exam " + examId + " with " + rows.size() + " rows.");
        } catch (Exception e) {
            System.err.println("Failed to broadcast leaderboard: " + e.getMessage());
        }
    }

    @PreDestroy
    public void cleanup() {
        scheduler.shutdownNow();
    }

    private static class Candidate {
        final Long studentId;
        final String name;
        final int totalScore;
        final int problemsSolved;
        final LocalDateTime lastSubmissionAt;
        final int attempts;

        Candidate(Long studentId, String name, int totalScore, int problemsSolved, LocalDateTime lastSubmissionAt, int attempts) {
            this.studentId = studentId;
            this.name = name;
            this.totalScore = totalScore;
            this.problemsSolved = problemsSolved;
            this.lastSubmissionAt = lastSubmissionAt;
            this.attempts = attempts;
        }
    }
}
