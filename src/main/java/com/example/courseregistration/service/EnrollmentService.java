package com.example.courseregistration.service;

import static com.example.courseregistration.model.EnrollmentStatus.DROPPED;
import static com.example.courseregistration.model.EnrollmentStatus.ENROLLED;
import static com.example.courseregistration.model.EnrollmentStatus.REJECTED;
import static com.example.courseregistration.model.EnrollmentStatus.WAITLISTED;

import com.example.courseregistration.dto.StudentStatusResponse;
import com.example.courseregistration.exception.CourseNotFoundException;
import com.example.courseregistration.exception.EnrollmentConflictException;
import com.example.courseregistration.exception.StudentNotFoundException;
import com.example.courseregistration.model.Course;
import com.example.courseregistration.model.Enrollment;
import com.example.courseregistration.model.Student;
import com.example.courseregistration.repository.CourseEnrollments;
import com.example.courseregistration.repository.InMemoryCourseRepository;
import com.example.courseregistration.repository.InMemoryStudentRepository;
import com.example.courseregistration.validator.EligibilityValidator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class EnrollmentService {

    private final InMemoryCourseRepository courses;
    private final InMemoryStudentRepository students;
    private final EligibilityValidator eligibility;

    public EnrollmentService(InMemoryCourseRepository courses, InMemoryStudentRepository students,
            EligibilityValidator eligibility) {
        this.courses = courses;
        this.students = students;
        this.eligibility = eligibility;
    }

    public StudentStatusResponse enroll(String studentId, UUID courseId) {
        CourseEnrollments registrations = registrations(courseId);
        synchronized (registrations) {
            Student student = student(studentId);
            Enrollment existing = registrations.find(studentId);
            if (existing != null && (existing.status() == ENROLLED || existing.status() == WAITLISTED)) {
                throw new EnrollmentConflictException("Student is already enrolled or waitlisted for this course.");
            }

            Course course = registrations.snapshot();
            List<String> missing = eligibility.missingPrerequisites(student, course);
            Enrollment enrollment;
            if (!missing.isEmpty()) {
                enrollment = registrations.save(studentId, REJECTED, prerequisiteRejection(missing));
            } else if (course.availableSeats() > 0) {
                enrollment = registrations.save(studentId, ENROLLED, null);
            } else if (course.availableWaitlistSpots() > 0) {
                enrollment = registrations.save(studentId, WAITLISTED, null);
            } else {
                enrollment = registrations.save(studentId, REJECTED, "The course and its waitlist are full.");
            }
            return response(student, courseId, missing, enrollment, registrations);
        }
    }

    public StudentStatusResponse drop(String studentId, UUID courseId) {
        CourseEnrollments registrations = registrations(courseId);
        synchronized (registrations) {
            Student student = student(studentId);
            Enrollment existing = registrations.find(studentId);
            if (existing == null || existing.status() != ENROLLED) {
                throw new EnrollmentConflictException("Only an enrolled student can drop this course.");
            }

            Course course = registrations.snapshot();
            Enrollment dropped = registrations.save(studentId, DROPPED, null);
            promoteNextEligible(registrations, course);
            return response(student, courseId, eligibility.missingPrerequisites(student, course),
                    dropped, registrations);
        }
    }

    public StudentStatusResponse status(String studentId, UUID courseId) {
        CourseEnrollments registrations = registrations(courseId);
        synchronized (registrations) {
            Student student = student(studentId);
            Course course = registrations.snapshot();
            return response(student, courseId, eligibility.missingPrerequisites(student, course),
                    registrations.find(studentId), registrations);
        }
    }

    private void promoteNextEligible(CourseEnrollments registrations, Course course) {
        Enrollment candidate;
        while ((candidate = registrations.firstWaitlisted()) != null) {
            List<String> missing = eligibility.missingPrerequisites(student(candidate.studentId()), course);
            if (missing.isEmpty()) {
                registrations.save(candidate.studentId(), ENROLLED, null);
                return;
            }
            registrations.save(candidate.studentId(), REJECTED, prerequisiteRejection(missing));
        }
    }

    private CourseEnrollments registrations(UUID courseId) {
        return courses.findEnrollments(courseId).orElseThrow(() -> new CourseNotFoundException(courseId));
    }

    private Student student(String studentId) {
        return students.findById(studentId).orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    private static String prerequisiteRejection(List<String> missing) {
        return "Missing prerequisites: " + String.join(", ", missing);
    }

    private static StudentStatusResponse response(Student student, UUID courseId, List<String> missing,
            Enrollment enrollment, CourseEnrollments registrations) {
        return new StudentStatusResponse(student, courseId, missing.isEmpty(), missing,
                enrollment == null ? null : enrollment.status(),
                enrollment == null ? null : enrollment.rejectionReason(),
                enrollment != null && enrollment.status() == WAITLISTED
                        ? registrations.waitlistPosition(student.studentId()) : null);
    }
}
