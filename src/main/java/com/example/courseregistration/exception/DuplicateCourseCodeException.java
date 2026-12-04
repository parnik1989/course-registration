package com.example.courseregistration.exception;

public class DuplicateCourseCodeException extends RuntimeException {

    public DuplicateCourseCodeException(String courseCode) {
        super("Course code already exists: " + courseCode);
    }
}
