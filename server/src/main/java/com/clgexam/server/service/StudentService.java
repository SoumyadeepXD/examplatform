package com.clgexam.server.service;

import com.clgexam.common.dto.QrLoginRequest;
import com.clgexam.common.dto.QrLoginResponse;
import com.clgexam.common.dto.StudentLoginRequest;
import com.clgexam.common.dto.TimeSyncResponse;
import com.clgexam.common.dto.admin.ProblemResponse;
import com.clgexam.server.domain.ExamEntity;
import com.clgexam.server.domain.ExamSessionEntity;
import com.clgexam.server.domain.ProblemEntity;
import com.clgexam.server.domain.StudentEntity;
import com.clgexam.server.repository.ExamEnrollmentRepository;
import com.clgexam.server.repository.ExamRepository;
import com.clgexam.server.repository.ExamSessionRepository;
import com.clgexam.server.repository.ProblemRepository;
import com.clgexam.server.repository.StudentRepository;
import com.clgexam.server.web.error.BadRequestException;
import com.clgexam.server.web.error.ForbiddenException;
import com.clgexam.server.web.error.NotFoundException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentService {

    private final StudentRepository studentRepository;
    private final ExamRepository examRepository;
    private final ExamEnrollmentRepository examEnrollmentRepository;
    private final ExamSessionRepository examSessionRepository;
    private final ProblemRepository problemRepository;
    private final LoginAuditService loginAuditService;

    public StudentService(
            StudentRepository studentRepository,
            ExamRepository examRepository,
            ExamEnrollmentRepository examEnrollmentRepository,
            ExamSessionRepository examSessionRepository,
            ProblemRepository problemRepository,
            LoginAuditService loginAuditService
    ) {
        this.studentRepository = studentRepository;
        this.examRepository = examRepository;
        this.examEnrollmentRepository = examEnrollmentRepository;
        this.examSessionRepository = examSessionRepository;
        this.problemRepository = problemRepository;
        this.loginAuditService = loginAuditService;
    }

    @Transactional
    public QrLoginResponse login(StudentLoginRequest request) {
        StudentEntity student = studentRepository.findByEnrollmentNoAndRegistrationNo(
                request.enrollmentNo(),
                request.registrationNo()
        ).orElseThrow(() -> new BadRequestException("Invalid enrollment or registration number"));

        ExamEntity exam = examRepository.findById(request.examId())
                .orElseThrow(() -> new NotFoundException("Exam not found with id: " + request.examId()));

        boolean enrolled = examEnrollmentRepository.existsByExam_IdAndStudent_Id(exam.getId(), student.getId());
        if (!enrolled) {
            throw new BadRequestException("Student is not enrolled in this exam");
        }

        if (LocalDateTime.now().isAfter(exam.getEndTime())) {
            throw new ForbiddenException("Exam has already ended.");
        }

        ExamSessionEntity session = examSessionRepository.findByStudent_IdAndExam_Id(student.getId(), exam.getId())
                .orElseGet(() -> new ExamSessionEntity(student, exam, "ACTIVE"));

        session.setStatus("ACTIVE");
        session.setLastHeartbeat(LocalDateTime.now());
        session = examSessionRepository.save(session);

        String mockToken = UUID.randomUUID().toString();

        return buildLoginResponse(mockToken, student, exam, session);
    }

    @Transactional
    public QrLoginResponse loginQr(QrLoginRequest request) {
        String raw = request.rawPayload();
        Long examId = request.examId();

        String[] fields = raw.split(Pattern.quote("|"));
        if (fields.length != 4) {
            loginAuditService.log(
                    raw,
                    null,
                    null,
                    false,
                    "Unrecognized ID card format"
            );
            throw new BadRequestException("Unrecognized ID card format");
        }

        String enrollmentNo = fields[0];
        String registrationNo = fields[3];

        StudentEntity student = studentRepository.findByEnrollmentNoAndRegistrationNo(enrollmentNo, registrationNo)
                .orElse(null);
        if (student == null) {
            loginAuditService.log(
                    raw,
                    enrollmentNo,
                    registrationNo,
                    false,
                    "Student not found"
            );
            throw new BadRequestException("ID not recognized");
        }

        ExamEntity exam = examRepository.findById(examId).orElse(null);
        if (exam == null) {
            loginAuditService.log(
                    raw,
                    enrollmentNo,
                    registrationNo,
                    false,
                    "Exam not found"
            );
            throw new NotFoundException("Exam not found: " + examId);
        }

        boolean enrolled = examEnrollmentRepository.existsByExam_IdAndStudent_Id(exam.getId(), student.getId());
        if (!enrolled) {
            loginAuditService.log(
                    raw,
                    enrollmentNo,
                    registrationNo,
                    false,
                    "Student is not enrolled in this exam"
            );
            throw new BadRequestException("Not enrolled in this exam");
        }

        if (LocalDateTime.now().isAfter(exam.getEndTime())) {
            loginAuditService.log(raw, enrollmentNo, registrationNo, false, "Exam has already ended");
            throw new ForbiddenException("Exam has already ended.");
        }

        ExamSessionEntity session = examSessionRepository.findByStudent_IdAndExam_Id(student.getId(), exam.getId())
                .orElseGet(() -> new ExamSessionEntity(student, exam, "ACTIVE"));

        session.setStatus("ACTIVE");
        session.setLastHeartbeat(LocalDateTime.now());
        session = examSessionRepository.save(session);

        loginAuditService.log(
                raw,
                enrollmentNo,
                registrationNo,
                true,
                null
        );

        String mockToken = UUID.randomUUID().toString();

        return buildLoginResponse(mockToken, student, exam, session);
    }

    private QrLoginResponse buildLoginResponse(String token, StudentEntity student, ExamEntity exam, ExamSessionEntity session) {
        LocalDateTime now = LocalDateTime.now();
        long startsInSeconds = now.isBefore(exam.getStartTime())
                ? Math.max(0, java.time.Duration.between(now, exam.getStartTime()).toSeconds())
                : 0;
        long remainingSeconds = now.isBefore(exam.getEndTime())
                ? Math.max(0, java.time.Duration.between(now, exam.getEndTime()).toSeconds())
                : 0;
        return new QrLoginResponse(
                token,
                student.getId(),
                exam.getId(),
                session.getId(),
                exam.getTitle(),
                exam.getStartTime().toString(),
                exam.getEndTime().toString(),
                startsInSeconds,
                remainingSeconds
        );
    }

    @Transactional(readOnly = true)
    public List<ProblemResponse> getExamProblems(Long examId) {
        ExamEntity exam = examRepository.findById(examId)
                .orElseThrow(() -> new NotFoundException("Exam not found: " + examId));
        if (LocalDateTime.now().isBefore(exam.getStartTime())) {
            throw new ForbiddenException("Exam has not started yet. Questions are locked until start time.");
        }
        List<ProblemEntity> problems = problemRepository.findByExam_Id(examId);
        return problems.stream()
                .map(p -> new ProblemResponse(
                        p.getId(),
                        p.getExam().getId(),
                        p.getTitle(),
                        p.getStatement(),
                        p.getConstraints(),
                        p.getStarterCodeJava(),
                        p.getStarterCodeCpp(),
                        p.getStarterCodePython(),
                        p.getTimeLimitMs(),
                        p.getMemoryLimitMb(),
                        p.getQuestionType(),
                        p.getMaxMarks(),
                        p.getOptionsJson(),
                        p.getWordLimit(),
                        p.getRubric()
                ))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TimeSyncResponse getExamTimeRemaining(Long examId) {
        ExamEntity exam = examRepository.findById(examId)
                .orElseThrow(() -> new NotFoundException("Exam not found: " + examId));
        LocalDateTime now = LocalDateTime.now();
        boolean started = !now.isBefore(exam.getStartTime());
        long startsInSeconds = started ? 0 : Math.max(0, java.time.Duration.between(now, exam.getStartTime()).toSeconds());
        long remainingSeconds = 0;
        if (now.isBefore(exam.getEndTime())) {
            remainingSeconds = Math.max(0, java.time.Duration.between(now, exam.getEndTime()).toSeconds());
        }
        return new TimeSyncResponse(
                "TIME_SYNC",
                now.toString(),
                exam.getEndTime().toString(),
                remainingSeconds,
                startsInSeconds,
                started
        );
    }

    @Transactional
    public void updateHeartbeat(Long sessionId) {
        ExamSessionEntity session = examSessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("Session not found: " + sessionId));
        session.setLastHeartbeat(LocalDateTime.now());
        if ("DISCONNECTED".equals(session.getStatus())) {
            session.setStatus("ACTIVE");
        }
        examSessionRepository.save(session);
    }
}
