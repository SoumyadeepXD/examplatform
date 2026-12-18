package com.clgexam.server.service;

import com.clgexam.common.dto.BatchSubmissionRequest;
import com.clgexam.common.dto.BatchSubmissionResponse;
import com.clgexam.common.dto.SubmissionRequest;
import com.clgexam.common.dto.SubmissionResponse;
import com.clgexam.common.model.GradingStatus;
import com.clgexam.common.model.QuestionType;
import com.clgexam.common.model.Verdict;
import com.clgexam.server.domain.ExamEntity;
import com.clgexam.server.domain.ProblemEntity;
import com.clgexam.server.domain.StudentEntity;
import com.clgexam.server.domain.SubmissionEntity;
import com.clgexam.server.domain.TestCaseEntity;
import com.clgexam.server.repository.ExamRepository;
import com.clgexam.server.repository.ExamSessionRepository;
import com.clgexam.server.repository.ProblemRepository;
import com.clgexam.server.repository.StudentRepository;
import com.clgexam.server.repository.SubmissionRepository;
import com.clgexam.server.repository.TestCaseRepository;
import com.clgexam.server.web.error.BadRequestException;
import com.clgexam.server.web.error.NotFoundException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SubmissionService {

    private final StudentRepository studentRepository;
    private final ExamRepository examRepository;
    private final ExamSessionRepository examSessionRepository;
    private final ProblemRepository problemRepository;
    private final TestCaseRepository testCaseRepository;
    private final SubmissionRepository submissionRepository;
    private final LeaderboardService leaderboardService;
    private final AsyncJudgeService asyncJudgeService;

    public SubmissionService(
            StudentRepository studentRepository,
            ExamRepository examRepository,
            ExamSessionRepository examSessionRepository,
            ProblemRepository problemRepository,
            TestCaseRepository testCaseRepository,
            SubmissionRepository submissionRepository,
            LeaderboardService leaderboardService,
            AsyncJudgeService asyncJudgeService
    ) {
        this.studentRepository = studentRepository;
        this.examRepository = examRepository;
        this.examSessionRepository = examSessionRepository;
        this.problemRepository = problemRepository;
        this.testCaseRepository = testCaseRepository;
        this.submissionRepository = submissionRepository;
        this.leaderboardService = leaderboardService;
        this.asyncJudgeService = asyncJudgeService;
    }

    public SubmissionResponse submit(SubmissionRequest request) {
        StudentEntity student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new NotFoundException("student not found: " + request.studentId()));
        ExamEntity exam = examRepository.findById(request.examId())
                .orElseThrow(() -> new NotFoundException("exam not found: " + request.examId()));
        ProblemEntity problem = problemRepository.findById(request.problemId())
                .orElseThrow(() -> new NotFoundException("problem not found: " + request.problemId()));

        if (!problemRepository.existsByIdAndExam_Id(problem.getId(), exam.getId())) {
            throw new BadRequestException("problem " + problem.getId() + " does not belong to exam " + exam.getId());
        }

        QuestionType type = problem.getQuestionType() != null ? problem.getQuestionType() : QuestionType.CODING;

        if (type == QuestionType.MCQ) {
            String selected = request.code() != null ? request.code().trim() : "";
            String correct = problem.getCorrectOption() != null ? problem.getCorrectOption().trim() : "";
            boolean isCorrect = !correct.isEmpty() && correct.equalsIgnoreCase(selected);
            Verdict verdict = isCorrect ? Verdict.AC : Verdict.WA;
            int score = isCorrect ? problem.getMaxMarks() : 0;

            SubmissionEntity entity = new SubmissionEntity(
                    student, problem, exam, "MCQ", selected, verdict, score, request.autosubmit()
            );
            entity.setGradingStatus(GradingStatus.AUTO_GRADED);
            SubmissionEntity saved = submissionRepository.save(entity);
            leaderboardService.scheduleBroadcast(exam.getId());

            return new SubmissionResponse(
                    saved.getId(),
                    verdict,
                    score,
                    isCorrect ? "Option saved and marked correct." : "Option saved.",
                    List.of(),
                    GradingStatus.AUTO_GRADED
            );
        }

        if (type == QuestionType.WRITTEN) {
            String answerText = request.code() != null ? request.code() : "";
            SubmissionEntity entity = new SubmissionEntity(
                    student, problem, exam, "TEXT", answerText, Verdict.SUBMITTED, 0, request.autosubmit()
            );
            entity.setGradingStatus(GradingStatus.PENDING_REVIEW);
            SubmissionEntity saved = submissionRepository.save(entity);
            leaderboardService.scheduleBroadcast(exam.getId());

            return new SubmissionResponse(
                    saved.getId(),
                    Verdict.SUBMITTED,
                    0,
                    "Written answer submitted for teacher review.",
                    List.of(),
                    GradingStatus.PENDING_REVIEW
            );
        }

        // Default: CODING
        if (!"java".equalsIgnoreCase(request.language())) {
            throw new BadRequestException("Only language=java is supported for coding problems");
        }

        List<TestCaseEntity> testCases = testCaseRepository.findByProblem_IdOrderByIdAsc(problem.getId());
        if (testCases.isEmpty()) {
            throw new BadRequestException("problem has no test cases configured: " + problem.getId());
        }

        SubmissionEntity submission = new SubmissionEntity(
                student,
                problem,
                exam,
                "java",
                request.code(),
                Verdict.PENDING,
                0,
                request.autosubmit()
        );
        submission.setGradingStatus(GradingStatus.AUTO_GRADED);
        submission = submissionRepository.save(submission);

        asyncJudgeService.runJudgeAsync(submission.getId(), exam.getId(), student.getId());

        return new SubmissionResponse(
                submission.getId(),
                Verdict.PENDING,
                0,
                "Submission received, judging in progress...",
                List.of(),
                GradingStatus.AUTO_GRADED
        );
    }

    public BatchSubmissionResponse submitBatch(BatchSubmissionRequest request) {
        StudentEntity student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new NotFoundException("student not found: " + request.studentId()));
        ExamEntity exam = examRepository.findById(request.examId())
                .orElseThrow(() -> new NotFoundException("exam not found: " + request.examId()));

        List<SubmissionResponse> results = new ArrayList<>();
        for (BatchSubmissionRequest.AnswerItem item : request.answers()) {
            ProblemEntity problem = problemRepository.findById(item.problemId())
                    .orElseThrow(() -> new NotFoundException("problem not found: " + item.problemId()));
            if (!problemRepository.existsByIdAndExam_Id(problem.getId(), exam.getId())) {
                throw new BadRequestException("problem " + problem.getId() + " does not belong to exam " + exam.getId());
            }

            QuestionType type = problem.getQuestionType() != null ? problem.getQuestionType() : QuestionType.CODING;
            if (type == QuestionType.MCQ) {
                String selected = item.code() != null ? item.code().trim() : "";
                String correct = problem.getCorrectOption() != null ? problem.getCorrectOption().trim() : "";
                boolean isCorrect = !correct.isEmpty() && correct.equalsIgnoreCase(selected);
                Verdict verdict = isCorrect ? Verdict.AC : Verdict.WA;
                int score = isCorrect ? problem.getMaxMarks() : 0;

                SubmissionEntity entity = new SubmissionEntity(
                        student, problem, exam, "MCQ", selected, verdict, score, request.autosubmit()
                );
                entity.setGradingStatus(GradingStatus.AUTO_GRADED);
                SubmissionEntity saved = submissionRepository.save(entity);
                results.add(new SubmissionResponse(saved.getId(), verdict, score, "MCQ auto-graded", List.of(), GradingStatus.AUTO_GRADED));
            } else if (type == QuestionType.WRITTEN) {
                String answerText = item.code() != null ? item.code() : "";
                SubmissionEntity entity = new SubmissionEntity(
                        student, problem, exam, "TEXT", answerText, Verdict.SUBMITTED, 0, request.autosubmit()
                );
                entity.setGradingStatus(GradingStatus.PENDING_REVIEW);
                SubmissionEntity saved = submissionRepository.save(entity);
                results.add(new SubmissionResponse(saved.getId(), Verdict.SUBMITTED, 0, "Queued for teacher review", List.of(), GradingStatus.PENDING_REVIEW));
            } else {
                List<TestCaseEntity> testCases = testCaseRepository.findByProblem_IdOrderByIdAsc(problem.getId());
                if (testCases.isEmpty()) {
                    SubmissionEntity saved = submissionRepository.save(new SubmissionEntity(
                            student, problem, exam, "java", item.code(), Verdict.RE, 0, request.autosubmit()
                    ));
                    results.add(new SubmissionResponse(saved.getId(), Verdict.RE, 0, "No test cases configured", List.of(), GradingStatus.AUTO_GRADED));
                } else {
                    SubmissionEntity submission = new SubmissionEntity(
                            student, problem, exam, "java", item.code(), Verdict.PENDING, 0, request.autosubmit()
                    );
                    submission.setGradingStatus(GradingStatus.AUTO_GRADED);
                    submission = submissionRepository.save(submission);
                    asyncJudgeService.runJudgeAsync(submission.getId(), exam.getId(), student.getId());
                    results.add(new SubmissionResponse(submission.getId(), Verdict.PENDING, 0, "Queued for judging", List.of(), GradingStatus.AUTO_GRADED));
                }
            }
        }

        examSessionRepository.findByStudent_IdAndExam_Id(student.getId(), exam.getId()).ifPresent(session -> {
            session.setStatus("SUBMITTED");
            examSessionRepository.save(session);
        });
        leaderboardService.scheduleBroadcast(exam.getId());

        return new BatchSubmissionResponse(
                exam.getId(),
                student.getId(),
                results.size(),
                "Exam paper submitted successfully.",
                results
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

        String lang = switch (problem.getQuestionType()) {
            case WRITTEN -> "TEXT";
            case MCQ -> "MCQ";
            default -> "java";
        };

        SubmissionEntity submission = submissionRepository
                .findByStudent_IdAndProblem_IdAndExam_IdAndVerdict(student.getId(), problem.getId(), exam.getId(), Verdict.DRAFT)
                .orElseGet(() -> new SubmissionEntity(
                        student,
                        problem,
                        exam,
                        lang,
                        "",
                        Verdict.DRAFT,
                        0,
                        false
                ));

        submission.setCode(request.code() != null ? request.code() : "");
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
