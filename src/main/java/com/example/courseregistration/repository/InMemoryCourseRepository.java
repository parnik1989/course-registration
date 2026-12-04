package com.example.courseregistration.repository;

import com.example.courseregistration.exception.DuplicateCourseCodeException;
import com.example.courseregistration.model.Course;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryCourseRepository {

    private final Map<UUID, CourseEnrollments> courses = new LinkedHashMap<>();

    public synchronized void insert(Course course) {
        boolean duplicate = courses.values().stream()
                .anyMatch(existing -> existing.courseCode().equals(course.courseCode()));
        if (duplicate) {
            throw new DuplicateCourseCodeException(course.courseCode());
        }
        if (courses.putIfAbsent(course.courseId(), new CourseEnrollments(course)) != null) {
            throw new IllegalStateException("Course ID already exists: " + course.courseId());
        }
    }

    public List<Course> findAll() {
        List<CourseEnrollments> registrations;
        synchronized (this) {
            registrations = List.copyOf(courses.values());
        }
        return registrations.stream().map(CourseEnrollments::snapshot).toList();
    }

    public Optional<Course> findById(UUID courseId) {
        return findEnrollments(courseId).map(CourseEnrollments::snapshot);
    }

    public synchronized Optional<CourseEnrollments> findEnrollments(UUID courseId) {
        return Optional.ofNullable(courses.get(courseId));
    }
}
