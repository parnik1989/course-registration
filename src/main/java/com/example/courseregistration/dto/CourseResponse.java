package com.example.courseregistration.dto;

import com.example.courseregistration.model.Course;
import com.example.courseregistration.model.CourseStatus;
import java.util.List;
import java.util.UUID;

public record CourseResponse(
        UUID courseId,
        String courseCode,
        String courseName,
        int totalStrength,
        List<String> prerequisiteCourseCodes,
        int waitlistCapacity,
        int availableSeats,
        int availableWaitlistSpots,
        CourseStatus status) {

    public static CourseResponse from(Course course) {
        return new CourseResponse(course.courseId(), course.courseCode(), course.courseName(),
                course.totalStrength(), course.prerequisiteCourseCodes(), course.waitlistCapacity(),
                course.availableSeats(), course.availableWaitlistSpots(), course.status());
    }
}
