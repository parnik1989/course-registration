package com.example.courseregistration.model;

import java.util.Set;

public record Student(String studentId, String studentName, Set<String> completedCourseCodes) {

    public Student {
        completedCourseCodes = completedCourseCodes == null ? Set.of() : Set.copyOf(completedCourseCodes);
    }
}
