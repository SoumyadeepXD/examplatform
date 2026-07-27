package com.clgexam.server.web;

import com.clgexam.common.dto.QrLoginRequest;
import com.clgexam.common.dto.QrLoginResponse;
import com.clgexam.common.dto.StudentLoginRequest;
import com.clgexam.common.dto.TimeSyncResponse;
import com.clgexam.common.dto.admin.ProblemResponse;
import com.clgexam.server.service.StudentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @PostMapping("/api/student/login")
    public ResponseEntity<QrLoginResponse> login(@Valid @RequestBody StudentLoginRequest request) {
        return ResponseEntity.ok(studentService.login(request));
    }

    @PostMapping("/api/student/login/qr")
    public ResponseEntity<QrLoginResponse> loginQr(@Valid @RequestBody QrLoginRequest request) {
        return ResponseEntity.ok(studentService.loginQr(request));
    }

    @GetMapping("/api/student/exams/{examId}/problems")
    public ResponseEntity<List<ProblemResponse>> getProblems(@PathVariable Long examId) {
        return ResponseEntity.ok(studentService.getExamProblems(examId));
    }

    @GetMapping("/api/exam/{examId}/time-remaining")
    public ResponseEntity<TimeSyncResponse> getRemainingTime(@PathVariable Long examId) {
        return ResponseEntity.ok(studentService.getExamTimeRemaining(examId));
    }

    @PostMapping("/api/student/heartbeat")
    public ResponseEntity<Void> heartbeat(@org.springframework.web.bind.annotation.RequestParam Long sessionId) {
        studentService.updateHeartbeat(sessionId);
        return ResponseEntity.ok().build();
    }
}
