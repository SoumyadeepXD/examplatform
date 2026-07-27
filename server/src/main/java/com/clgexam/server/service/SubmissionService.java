package com.clgexam.server.service;

import com.clgexam.common.dto.SubmissionRequest;
import com.clgexam.common.dto.SubmissionResponse;
import com.clgexam.common.model.Verdict;
import com.clgexam.server.domain.ExamEntity;
import com.clgexam.server.domain.ProblemEntity;
import com.clgexam.server.domain.StudentEntity;
import com.clgexam.server.domain.SubmissionEntity;
import com.clgexam.server.domain.TestCaseEntity;
import com.clgexam.server.repository.ExamRepository;
import com.clgexam.server.repository.ProblemRepository;
import com.clgexam.server.repository.StudentRepository;
import com.clgexam.server.repository.SubmissionRepository;
import com.clgexam.server.repository.TestCaseRepository;
import com.clgexam.server.web.error.BadRequestException;
import com.clgexam.server.web.error.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SubmissionService {

    private final StudentRepository studentRepository;
    private final ExamRepository examRepository;
    private final ProblemRepository problemRepository;
    private final TestCaseRepository testCaseRepository;
    private final SubmissionRepository submissionRepository;
    private final JavaDockerJudgeService javaDockerJudgeService;
    private final LeaderboardService leaderboardService;

    public SubmissionService(
            StudentRepository studentRepository,
            ExamRepository examRepository,
            ProblemRepository problemRepository,
            TestCaseRepository testCaseRepository,
            SubmissionRepository submissionRepository,
            JavaDockerJudgeService javaDockerJudgeService,
            LeaderboardService leaderboardService
    ) {
        this.studentRepository = studentRepository;
        this.examRepository = examRepository;
        this.problemRepository = problemRepository;
        this.testCaseRepository = testCaseRepository;
        this.submissionRepository = submissionRepository;
        this.javaDockerJudgeService = javaDockerJudgeService;
        this.leaderboardService = leaderboardService;
    }

    public SubmissionResponse submit(SubmissionRequest request) {
        if (!"java".equalsIgnoreCase(request.language())) {
            throw new BadRequestException("Only language=java is supported in Phase 3");
        }

        StudentEntity student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new NotFoundException("student not found: " + request.studentId()));
        ExamEntity exam = examRepository.findById(request.examId())
                .orElseThrow(() -> new NotFoundException("exam not found: " + request.examId()));
        ProblemEntity problem = problemRepository.findById(request.problemId())
                .orElseThrow(() -> new NotFoundException("problem not found: " + request.problemId()));

        if (!problemRepository.existsByIdAndExam_Id(problem.getId(), exam.getId())) {
            throw new BadRequestException("problem " + problem.getId() + " does not belong to exam " + exam.getId());
        }

        List<TestCaseEntity> testCases = testCaseRepository.findByProblem_IdOrderByIdAsc(problem.getId());
        if (testCases.isEmpty()) {
            throw new BadRequestException("problem has no test cases configured: " + problem.getId());
        }

        JavaDockerJudgeService.JudgeResult judgeResult = javaDockerJudgeService.judge(
                request.code(),
                problem,
                testCases
        );

        SubmissionEntity submission = submissionRepository.save(new SubmissionEntity(
                student,
                problem,
                exam,
                "java",
                request.code(),
                judgeResult.verdict(),
                judgeResult.score(),
                request.autosubmit()
        ));

        // Broadcast real-time leaderboard update
        leaderboardService.broadcastLeaderboard(exam.getId());

        return new SubmissionResponse(
                submission.getId(),
                judgeResult.verdict(),
                judgeResult.score(),
                judgeResult.diagnostic(),
                judgeResult.testCases()
        );
    }

    @org.springframework.transaction.annotation.Transactional
    public void autosave(SubmissionRequest request) {
        StudentEntity student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new NotFoundException("student not found: " + request.studentId()));
        ExamEntity exam = examRepository.findById(request.examId())
                .orElseThrow(() -> new NotFoundException("exam not found: " + request.examId()));
        ProblemEntity problem = problemRepository.findById(request.problemId())
                .orElseThrow(() -> new NotFoundException("problem not found: " + request.problemId()));

        SubmissionEntity submission = submissionRepository
                .findByStudent_IdAndProblem_IdAndExam_IdAndVerdict(student.getId(), problem.getId(), exam.getId(), Verdict.DRAFT)
                .orElseGet(() -> new SubmissionEntity(
                        student,
                        problem,
                        exam,
                        "java",
                        "",
                        Verdict.DRAFT,
                        0,
                        false
                ));

        submission.setCode(request.code());
        submission.setSubmittedAt(java.time.LocalDateTime.now());
        submissionRepository.save(submission);
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public String getDraft(Long studentId, Long examId, Long problemId) {
        return submissionRepository.findByStudent_IdAndProblem_IdAndExam_IdAndVerdict(studentId, problemId, examId, Verdict.DRAFT)
                .map(SubmissionEntity::getCode)
                .orElse("");
    }
}
