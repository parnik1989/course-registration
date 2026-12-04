package com.example.courseregistration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record CreateCourseRequest(
        @NotBlank String courseCode,
        @NotBlank String courseName,
        @NotNull @Positive Integer totalStrength,
        List<@NotBlank String> prerequisiteCourseCodes) {
}
