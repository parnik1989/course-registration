package com.example.courseregistration.validator;

import com.example.courseregistration.model.Course;
import com.example.courseregistration.model.Student;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class EligibilityValidator {

    public List<String> missingPrerequisites(Student student, Course course) {
        return course.prerequisiteCourseCodes().stream()
                .filter(code -> !student.completedCourseCodes().contains(code))
                .toList();
    }
}
