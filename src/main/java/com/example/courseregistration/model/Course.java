package com.example.courseregistration.model;

import java.util.List;
import java.util.UUID;

public record Course(
        UUID courseId,
        String courseCode,
        String courseName,
        int totalStrength,
        List<String> prerequisiteCourseCodes,
        int enrolledCount,
        int waitlistedCount) {

    public Course {
        prerequisiteCourseCodes = List.copyOf(prerequisiteCourseCodes);
    }

    public int availableSeats() {
        return totalStrength - enrolledCount;
    }

    public CourseStatus status() {
        return availableSeats() > 0 ? CourseStatus.OPEN : CourseStatus.WAITLISTING;
    }
}
