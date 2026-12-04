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

    public int waitlistCapacity() {
        return totalStrength / 2;
    }

    public int availableSeats() {
        return totalStrength - enrolledCount;
    }

    public int availableWaitlistSpots() {
        return waitlistCapacity() - waitlistedCount;
    }

    public CourseStatus status() {
        if (availableSeats() > 0) {
            return CourseStatus.OPEN;
        }
        return availableWaitlistSpots() > 0 ? CourseStatus.WAITLISTING : CourseStatus.FULL;
    }
}
