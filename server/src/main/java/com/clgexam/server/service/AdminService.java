package com.clgexam.server.service;

import com.clgexam.common.dto.admin.BulkEnrollmentResponse;
import com.clgexam.common.dto.admin.CreateExamRequest;
import com.clgexam.common.dto.admin.CreateProblemRequest;
import com.clgexam.common.dto.admin.ExamResponse;
import com.clgexam.common.dto.admin.ProblemResponse;
import com.clgexam.common.dto.admin.StudentImportResponse;
import com.clgexam.common.dto.admin.TestCaseResponse;
import com.clgexam.common.model.GradingStatus;
import com.clgexam.common.model.QuestionType;
import com.clgexam.common.model.Verdict;
import com.clgexam.server.domain.ExamEntity;
import com.clgexam.server.domain.ExamEnrollmentEntity;
import com.clgexam.server.domain.ProblemEntity;
import com.clgexam.server.domain.StudentEntity;
import com.clgexam.server.domain.SubmissionEntity;
import com.clgexam.server.domain.TestCaseEntity;
import com.clgexam.server.repository.ExamEnrollmentRepository;
import com.clgexam.server.repository.ExamRepository;
import com.clgexam.server.repository.ProblemRepository;
import com.clgexam.server.repository.StudentRepository;
import com.clgexam.server.repository.SubmissionRepository;
import com.clgexam.server.repository.TestCaseRepository;
import java.time.LocalDateTime;
import com.clgexam.server.web.error.BadRequestException;
import com.clgexam.server.web.error.ConflictException;
import com.clgexam.server.web.error.NotFoundException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AdminService {

    private static final int DEFAULT_TIME_LIMIT_MS = 2000;
    private static final int DEFAULT_MEMORY_LIMIT_MB = 256;

    private final StudentRepository studentRepository;
    private final ExamRepository examRepository;
    private final ExamEnrollmentRepository examEnrollmentRepository;
    private final ProblemRepository problemRepository;
    private final TestCaseRepository testCaseRepository;
    private final SubmissionRepository submissionRepository;
    private final LeaderboardService leaderboardService;

    public AdminService(
            StudentRepository studentRepository,
            ExamRepository examRepository,
            ExamEnrollmentRepository examEnrollmentRepository,
            ProblemRepository problemRepository,
            TestCaseRepository testCaseRepository,
            SubmissionRepository submissionRepository,
            LeaderboardService leaderboardService
    ) {
        this.studentRepository = studentRepository;
        this.examRepository = examRepository;
        this.examEnrollmentRepository = examEnrollmentRepository;
        this.problemRepository = problemRepository;
        this.testCaseRepository = testCaseRepository;
        this.submissionRepository = submissionRepository;
        this.leaderboardService = leaderboardService;
    }

    @Transactional
    public StudentImportResponse importStudents(MultipartFile file) {
        List<CSVRecord> records = parseCsv(file, List.of(
                "enrollment_no",
                "registration_no",
                "department",
                "course",
                "name"
        ));

        int inserted = 0;
        int skippedDuplicates = 0;

        for (CSVRecord record : records) {
            String enrollmentNo = required(record, "enrollment_no");
            String registrationNo = required(record, "registration_no");
            String department = required(record, "department");
            String course = required(record, "course");
            String name = required(record, "name");

            if (studentRepository.existsByEnrollmentNoAndRegistrationNo(enrollmentNo, registrationNo)) {
                skippedDuplicates++;
                continue;
            }

            studentRepository.save(new StudentEntity(enrollmentNo, registrationNo, department, course, name));
            inserted++;
        }

        return new StudentImportResponse(inserted, skippedDuplicates, records.size());
    }

    @Transactional
    public ExamResponse createExam(CreateExamRequest request) {
        if (!request.startTime().isBefore(request.endTime())) {
            throw new BadRequestException("start_time must be before end_time");
        }

        ExamEntity exam = examRepository.save(new ExamEntity(
                request.title(),
                request.startTime(),
                request.endTime(),
                request.durationMinutes()
        ));
        return toExamResponse(exam);
    }

    @Transactional
    public BulkEnrollmentResponse enrollStudentsByIds(Long examId, List<Long> studentIds) {
        ExamEntity exam = getExam(examId);
        List<StudentEntity> students = loadStudentsForEnrollment(studentIds);
        createEnrollments(exam, students);
        return new BulkEnrollmentResponse(examId, students.size(), 0, 0, students.size());
    }

    @Transactional
    public BulkEnrollmentResponse enrollStudentsByCsv(Long examId, MultipartFile file) {
        ExamEntity exam = getExam(examId);
        List<CSVRecord> records = parseCsv(file, List.of("enrollment_no", "registration_no"));
        List<StudentEntity> students = new ArrayList<>();
        Set<String> seenPairs = new LinkedHashSet<>();

        for (CSVRecord record : records) {
            String enrollmentNo = required(record, "enrollment_no");
            String registrationNo = required(record, "registration_no");
            String pairKey = enrollmentNo + "\u0000" + registrationNo;
            if (!seenPairs.add(pairKey)) {
                throw new ConflictException("CSV contains duplicate enrollment_no/registration_no pair at row "
                        + record.getRecordNumber());
            }

            StudentEntity student = studentRepository
                    .findByEnrollmentNoAndRegistrationNo(enrollmentNo, registrationNo)
                    .orElseThrow(() -> new BadRequestException(
                            "student not found for enrollment_no/registration_no at row "
                                    + record.getRecordNumber()
                    ));
            students.add(student);
        }

        createEnrollments(exam, students);
        return new BulkEnrollmentResponse(examId, students.size(), 0, 0, records.size());
    }

    @Transactional
    public ProblemResponse createProblem(Long examId, CreateProblemRequest request) {
        ExamEntity exam = getExam(examId);
        QuestionType type = request.questionType() != null ? request.questionType() : QuestionType.CODING;
        int defaultMarks = switch (type) {
            case WRITTEN -> 10;
            case MCQ -> 1;
            default -> 100;
        };
        int maxMarks = request.maxMarks() != null ? request.maxMarks() : defaultMarks;

        ProblemEntity problem = problemRepository.save(new ProblemEntity(
                exam,
                request.title(),
                request.statement(),
                request.constraints(),
                request.starterCodeJava(),
                request.starterCodeCpp(),
                request.starterCodePython(),
                request.timeLimitMs() == null ? DEFAULT_TIME_LIMIT_MS : request.timeLimitMs(),
                request.memoryLimitMb() == null ? DEFAULT_MEMORY_LIMIT_MB : request.memoryLimitMb(),
                type,
                maxMarks,
                request.optionsJson(),
                request.correctOption(),
                request.wordLimit(),
                request.rubric()
        ));
        return toProblemResponse(problem);
    }

    @Transactional
    public void gradeSubmission(Long submissionId, int marks, String teacherFeedback) {
        SubmissionEntity submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new NotFoundException("submission not found: " + submissionId));
        int maxMarks = submission.getProblem().getMaxMarks();
        if (marks < 0 || marks > maxMarks) {
            throw new BadRequestException("marks must be between 0 and " + maxMarks);
        }
        submission.setScore(marks);
        submission.setTeacherFeedback(teacherFeedback);
        submission.setGradingStatus(GradingStatus.GRADED);
        submission.setVerdict(Verdict.GRADED);
        submission.setGradedAt(LocalDateTime.now());
        submissionRepository.save(submission);
        leaderboardService.scheduleBroadcast(submission.getExam().getId());
    }

    @Transactional
    public TestCaseResponse addTestCase(Long problemId, String input, String expectedOutput, Boolean sample) {
        ProblemEntity problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new NotFoundException("problem not found: " + problemId));
        TestCaseEntity testCase = testCaseRepository.save(new TestCaseEntity(
                problem,
                input,
                expectedOutput,
                sample != null && sample
        ));
        return toTestCaseResponse(testCase);
    }

    private List<StudentEntity> loadStudentsForEnrollment(List<Long> studentIds) {
        Set<Long> uniqueStudentIds = new LinkedHashSet<>();
        for (Long studentId : studentIds) {
            if (!uniqueStudentIds.add(studentId)) {
                throw new ConflictException("student_ids contains duplicate student id: " + studentId);
            }
        }

        Map<Long, StudentEntity> studentsById = new LinkedHashMap<>();
        for (StudentEntity student : studentRepository.findAllById(uniqueStudentIds)) {
            studentsById.put(student.getId(), student);
        }

        List<Long> missingIds = uniqueStudentIds.stream()
                .filter(id -> !studentsById.containsKey(id))
                .toList();
        if (!missingIds.isEmpty()) {
            throw new BadRequestException("student_ids not found: " + missingIds);
        }

        return uniqueStudentIds.stream()
                .map(studentsById::get)
                .toList();
    }

    private void createEnrollments(ExamEntity exam, List<StudentEntity> students) {
        List<Long> alreadyEnrolled = students.stream()
                .map(StudentEntity::getId)
                .filter(studentId -> examEnrollmentRepository.existsByExam_IdAndStudent_Id(exam.getId(), studentId))
                .toList();
        if (!alreadyEnrolled.isEmpty()) {
            throw new ConflictException("student(s) already enrolled in exam " + exam.getId() + ": " + alreadyEnrolled);
        }

        List<ExamEnrollmentEntity> enrollments = students.stream()
                .map(student -> new ExamEnrollmentEntity(exam, student))
                .toList();
        examEnrollmentRepository.saveAll(enrollments);
    }

    private ExamEntity getExam(Long examId) {
        return examRepository.findById(examId)
                .orElseThrow(() -> new NotFoundException("exam not found: " + examId));
    }

    private List<CSVRecord> parseCsv(MultipartFile file, List<String> requiredHeaders) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("CSV file is required");
        }

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .build();

        try (
                BufferedReader reader = new BufferedReader(new InputStreamReader(
                        file.getInputStream(),
                        StandardCharsets.UTF_8
                ));
                CSVParser parser = format.parse(reader)
        ) {
            Map<String, Integer> headerMap = parser.getHeaderMap();
            for (String header : requiredHeaders) {
                if (!headerMap.containsKey(header)) {
                    throw new BadRequestException("CSV is missing required header: " + header);
                }
            }
            return parser.getRecords();
        } catch (IOException ex) {
            throw new BadRequestException("could not read CSV file");
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("invalid CSV file: " + ex.getMessage());
        }
    }

    private String required(CSVRecord record, String header) {
        String value = record.get(header);
        if (value == null || value.isBlank()) {
            throw new BadRequestException("CSV row " + record.getRecordNumber()
                    + " has blank required field: " + header);
        }
        return value.trim();
    }

    private ExamResponse toExamResponse(ExamEntity exam) {
        return new ExamResponse(
                exam.getId(),
                exam.getTitle(),
                exam.getStartTime(),
                exam.getEndTime(),
                exam.getDurationMinutes(),
                exam.getStatus()
        );
    }

    private ProblemResponse toProblemResponse(ProblemEntity problem) {
        return new ProblemResponse(
                problem.getId(),
                problem.getExam().getId(),
                problem.getTitle(),
                problem.getStatement(),
                problem.getConstraints(),
                problem.getStarterCodeJava(),
                problem.getStarterCodeCpp(),
                problem.getStarterCodePython(),
                problem.getTimeLimitMs(),
                problem.getMemoryLimitMb(),
                problem.getQuestionType(),
                problem.getMaxMarks(),
                problem.getOptionsJson(),
                problem.getWordLimit(),
                problem.getRubric()
        );
    }

    private TestCaseResponse toTestCaseResponse(TestCaseEntity testCase) {
        return new TestCaseResponse(
                testCase.getId(),
                testCase.getProblem().getId(),
                testCase.getInput(),
                testCase.getExpectedOutput(),
                testCase.isSample()
        );
    }
}
