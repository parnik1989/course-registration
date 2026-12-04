package com.example.courseregistration.dto;

import com.example.courseregistration.model.EnrollmentStatus;
import com.example.courseregistration.model.Student;
import java.util.List;
import java.util.UUID;

public record StudentStatusResponse(
        Student student,
        UUID courseId,
        boolean eligible,
        List<String> missingPrerequisiteCourseCodes,
        EnrollmentStatus enrollmentStatus,
        String rejectionReason,
        Integer waitlistPosition) {
}
