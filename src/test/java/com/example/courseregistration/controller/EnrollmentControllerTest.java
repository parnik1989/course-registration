package com.example.courseregistration.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.courseregistration.dto.CreateCourseRequest;
import com.example.courseregistration.service.CourseService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class EnrollmentControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CourseService courses;

    @Test
    void enrollsWaitlistsRejectsAndPromotesThroughHttp() throws Exception {
        String courseId = courses.getCourses().stream()
                .filter(course -> course.courseCode().equals("DEMO201"))
                .findFirst().orElseThrow().courseId().toString();
        enroll("S001", courseId).andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollmentStatus").value("ENROLLED"));
        enroll("S001", courseId).andExpect(status().isConflict());
        enroll("S002", courseId).andExpect(status().isOk());
        enroll("S005", courseId).andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollmentStatus").value("WAITLISTED"))
                .andExpect(jsonPath("$.waitlistPosition").value(1));
        enroll("S005", courseId).andExpect(status().isConflict());
        enroll("S006", courseId).andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollmentStatus").value("WAITLISTED"))
                .andExpect(jsonPath("$.waitlistPosition").value(2));
        enroll("S004", courseId).andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollmentStatus").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").isNotEmpty());
        mvc.perform(get("/getCourses").param("courseId", courseId))
                .andExpect(jsonPath("$.waitlistedCount").value(2))
                .andExpect(jsonPath("$.status").value("WAITLISTING"));

        mvc.perform(delete("/enrollStudent").param("studentId", "S005").param("courseId", courseId))
                .andExpect(status().isConflict());
        mvc.perform(delete("/enrollStudent").param("studentId", "S001").param("courseId", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollmentStatus").value("DROPPED"));
        mvc.perform(get("/studentStatus").param("studentId", "S005").param("courseId", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.studentId").value("S005"))
                .andExpect(jsonPath("$.enrollmentStatus").value("ENROLLED"))
                .andExpect(jsonPath("$.waitlistPosition").doesNotExist());
        mvc.perform(get("/studentStatus").param("studentId", "S006").param("courseId", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollmentStatus").value("WAITLISTED"))
                .andExpect(jsonPath("$.waitlistPosition").value(1));
        mvc.perform(get("/getCourses").param("courseId", courseId))
                .andExpect(jsonPath("$.availableSeats").value(0))
                .andExpect(jsonPath("$.waitlistedCount").value(1))
                .andExpect(jsonPath("$.status").value("WAITLISTING"));
    }

    @Test
    void validatesIdentifiersAndReportsMissingPrerequisites() throws Exception {
        String courseId = courses.getCourses().stream()
                .filter(course -> course.courseCode().equals("CS201"))
                .findFirst().orElseThrow().courseId().toString();

        enroll(" ", courseId).andExpect(status().isBadRequest());
        enroll("S001", "invalid").andExpect(status().isBadRequest());
        enroll("unknown", courseId).andExpect(status().isNotFound());
        enroll("S001", UUID.randomUUID().toString()).andExpect(status().isNotFound());
        mvc.perform(get("/studentStatus").param("studentId", " ").param("courseId", courseId))
                .andExpect(status().isBadRequest());
        enroll("S004", courseId).andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(false))
                .andExpect(jsonPath("$.enrollmentStatus").value("REJECTED"))
                .andExpect(jsonPath("$.missingPrerequisiteCourseCodes[0]").value("CS101"));
    }

    @Test
    void invalidAndRepeatedDropsPreserveCapacityAndWaitlist() throws Exception {
        String courseId = courses.createCourse(new CreateCourseRequest(
                "TEST-DROPS", "Drop validation", 4, List.of())).courseId().toString();

        for (String studentId : List.of("S001", "S002", "S003", "S004")) {
            enroll(studentId, courseId).andExpect(status().isOk())
                    .andExpect(jsonPath("$.enrollmentStatus").value("ENROLLED"));
        }

        mvc.perform(delete("/enrollStudent").param("studentId", "S001").param("courseId", "invalid"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/enrollStudent").param("studentId", "unknown").param("courseId", courseId))
                .andExpect(status().isNotFound());
        mvc.perform(get("/getCourses").param("courseId", courseId))
                .andExpect(jsonPath("$.availableSeats").value(0))
                .andExpect(jsonPath("$.waitlistedCount").value(0));

        mvc.perform(delete("/enrollStudent").param("studentId", "S001").param("courseId", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollmentStatus").value("DROPPED"));
        mvc.perform(delete("/enrollStudent").param("studentId", "S001").param("courseId", courseId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Only an enrolled student can drop this course."));
        mvc.perform(get("/getCourses").param("courseId", courseId))
                .andExpect(jsonPath("$.availableSeats").value(1))
                .andExpect(jsonPath("$.waitlistedCount").value(0))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    private ResultActions enroll(String studentId, String courseId) throws Exception {
        return mvc.perform(post("/enrollStudent").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"studentId":"%s","courseId":"%s"}
                        """.formatted(studentId, courseId)));
    }
}
