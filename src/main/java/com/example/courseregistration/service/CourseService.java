package com.example.courseregistration.service;

import com.example.courseregistration.dto.CreateCourseRequest;
import com.example.courseregistration.exception.CourseNotFoundException;
import com.example.courseregistration.model.Course;
import com.example.courseregistration.repository.InMemoryCourseRepository;
import com.example.courseregistration.validator.CourseValidator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class CourseService {

    private final CourseValidator validator;
    private final InMemoryCourseRepository repository;

    public CourseService(CourseValidator validator, InMemoryCourseRepository repository) {
        this.validator = validator;
        this.repository = repository;
    }

    public Course createCourse(CreateCourseRequest request) {
        validator.validate(request);
        List<String> prerequisites = request.prerequisiteCourseCodes() == null
                ? List.of()
                : request.prerequisiteCourseCodes().stream().map(CourseService::normalizeCode).toList();
        Course course = new Course(UUID.randomUUID(), normalizeCode(request.courseCode()),
                request.courseName().strip(), request.totalStrength(), prerequisites, 0, 0);
        repository.insert(course);
        return course;
    }

    public List<Course> getCourses() {
        return repository.findAll();
    }

    public Course getCourse(UUID courseId) {
        return repository.findById(courseId).orElseThrow(() -> new CourseNotFoundException(courseId));
    }

    private static String normalizeCode(String code) {
        return code.strip().toUpperCase(Locale.ROOT);
    }
}
