package com.example.courseregistration.repository;

import com.example.courseregistration.model.Course;
import com.example.courseregistration.model.Enrollment;
import com.example.courseregistration.model.EnrollmentStatus;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CourseEnrollments {

    private final Course course;
    private final Map<String, Enrollment> enrolled = new HashMap<>();
    private final LinkedHashMap<String, Enrollment> waitlist = new LinkedHashMap<>();
    private final Map<String, Enrollment> inactive = new HashMap<>();

    CourseEnrollments(Course course) {
        this.course = course;
    }

    String courseCode() {
        return course.courseCode();
    }

    public synchronized Course snapshot() {
        return new Course(course.courseId(), course.courseCode(), course.courseName(),
                course.totalStrength(), course.prerequisiteCourseCodes(), enrolled.size(), waitlist.size());
    }

    public synchronized Enrollment find(String studentId) {
        Enrollment enrollment = enrolled.get(studentId);
        if (enrollment == null) {
            enrollment = waitlist.get(studentId);
        }
        return enrollment == null ? inactive.get(studentId) : enrollment;
    }

    public synchronized Enrollment firstWaitlisted() {
        return waitlist.isEmpty() ? null : waitlist.firstEntry().getValue();
    }

    public synchronized Integer waitlistPosition(String studentId) {
        int position = 1;
        for (String queuedStudentId : waitlist.keySet()) {
            if (queuedStudentId.equals(studentId)) {
                return position;
            }
            position++;
        }
        return null;
    }

    public synchronized Enrollment save(String studentId,
            EnrollmentStatus status, String rejectionReason) {
        enrolled.remove(studentId);
        waitlist.remove(studentId);
        inactive.remove(studentId);

        Enrollment enrollment = new Enrollment(studentId, course.courseId(), status, rejectionReason);
        switch (status) {
            case ENROLLED -> enrolled.put(studentId, enrollment);
            case WAITLISTED -> waitlist.put(studentId, enrollment);
            case REJECTED, DROPPED -> inactive.put(studentId, enrollment);
        }
        return enrollment;
    }
}
