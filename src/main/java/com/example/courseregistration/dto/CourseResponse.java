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
        int availableSeats,
        int waitlistedCount,
        CourseStatus status) {

    public static CourseResponse from(Course course) {
        return new CourseResponse(course.courseId(), course.courseCode(), course.courseName(),
                course.totalStrength(), course.prerequisiteCourseCodes(),
                course.availableSeats(), course.waitlistedCount(), course.status());
    }
}
