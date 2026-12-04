package com.example.courseregistration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record EnrollmentRequest(@NotBlank String studentId, @NotNull UUID courseId) {
}
