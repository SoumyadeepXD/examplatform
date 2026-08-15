package com.clgexam.server.service;

import com.clgexam.common.dto.SubmissionResponse;
import com.clgexam.server.domain.ProblemEntity;
import com.clgexam.server.domain.SubmissionEntity;
import com.clgexam.server.domain.TestCaseEntity;
import com.clgexam.server.repository.SubmissionRepository;
import com.clgexam.server.repository.TestCaseRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class AsyncJudgeService {

    private static final Logger log = LoggerFactory.getLogger(AsyncJudgeService.class);

    private final SubmissionRepository submissionRepository;
    private final TestCaseRepository testCaseRepository;
    private final JavaDockerJudgeService javaDockerJudgeService;
    private final LeaderboardService leaderboardService;
    private final SimpMessagingTemplate messagingTemplate;

    public AsyncJudgeService(
            SubmissionRepository submissionRepository,
            TestCaseRepository testCaseRepository,
            JavaDockerJudgeService javaDockerJudgeService,
            LeaderboardService leaderboardService,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.submissionRepository = submissionRepository;
        this.testCaseRepository = testCaseRepository;
        this.javaDockerJudgeService = javaDockerJudgeService;
        this.leaderboardService = leaderboardService;
        this.messagingTemplate = messagingTemplate;
    }

    @Async("judgeExecutor")
    public void runJudgeAsync(Long submissionId, Long examId, Long studentId) {
        log.info("Starting async judge for submission {}", submissionId);
        
        SubmissionEntity submission = submissionRepository.findById(submissionId).orElse(null);
        if (submission == null) {
            log.warn("Submission {} not found, skipping judge", submissionId);
            return;
        }

        ProblemEntity problem = submission.getProblem();
        List<TestCaseEntity> testCases = testCaseRepository.findByProblem_IdOrderByIdAsc(problem.getId());

        if (testCases.isEmpty()) {
            log.warn("No test cases for problem {}, submission {}", problem.getId(), submissionId);
            return;
        }

        JavaDockerJudgeService.JudgeResult judgeResult = javaDockerJudgeService.judge(
                submission.getCode(),
                problem,
                testCases
        );

        submission.setVerdict(judgeResult.verdict());
        submission.setScore(judgeResult.score());
        submissionRepository.save(submission);

        leaderboardService.scheduleBroadcast(examId);

        SubmissionResponse response = new SubmissionResponse(
                submission.getId(),
                judgeResult.verdict(),
                judgeResult.score(),
                judgeResult.diagnostic(),
                judgeResult.testCases()
        );

        Map<String, Object> payload = new HashMap<>();
        payload.put("type", "JUDGE_RESULT");
        payload.put("response", response);

        messagingTemplate.convertAndSend("/topic/exam/" + examId + "/student/" + studentId, payload);
        log.info("Finished async judge for submission {} with verdict {}", submissionId, judgeResult.verdict());
    }
}
