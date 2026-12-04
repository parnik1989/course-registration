package com.example.courseregistration.model;

import java.util.UUID;

public record Enrollment(String studentId, UUID courseId, EnrollmentStatus status, String rejectionReason) {
}
