package com.example.courseregistration.controller;

import com.example.courseregistration.dto.EnrollmentRequest;
import com.example.courseregistration.dto.StudentStatusResponse;
import com.example.courseregistration.service.EnrollmentService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EnrollmentController {

    private final EnrollmentService service;

    public EnrollmentController(EnrollmentService service) {
        this.service = service;
    }

    @Operation(summary = "Enroll or waitlist a student",
            description = "Returns the enrollment decision, including any rejection reason.")
    @PostMapping("/enrollStudent")
    public StudentStatusResponse enroll(@Valid @RequestBody EnrollmentRequest request) {
        return service.enroll(request.studentId(), request.courseId());
    }

    @Operation(summary = "Drop an enrolled student and promote the earliest eligible student")
    @DeleteMapping("/enrollStudent")
    public StudentStatusResponse drop(@RequestParam("studentId") @NotBlank String studentId,
            @RequestParam("courseId") UUID courseId) {
        return service.drop(studentId, courseId);
    }

    @Operation(summary = "Get student eligibility and enrollment status for a course")
    @GetMapping("/studentStatus")
    public StudentStatusResponse status(@RequestParam("studentId") @NotBlank String studentId,
            @RequestParam("courseId") UUID courseId) {
        return service.status(studentId, courseId);
    }
}
