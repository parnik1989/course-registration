package com.example.courseregistration.validator;

import com.example.courseregistration.dto.CreateCourseRequest;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

@Component
public class CourseValidator {

    private final Validator validator;

    public CourseValidator(Validator validator) {
        this.validator = validator;
    }

    public void validate(CreateCourseRequest request) {
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }
}
