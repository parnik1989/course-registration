package com.example.courseregistration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CourseControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void listsSeedCoursesWithCurrentStatus() throws Exception {
        mvc.perform(get("/getCourses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].courseCode", hasItems("CS101", "CS201", "MATH101")))
                .andExpect(jsonPath("$[?(@.courseCode == 'CS201' && @.status == 'OPEN')]",
                        hasSize(1)));
    }

    @Test
    void createsAndRetrievesByGeneratedIdWithoutOverwritingOnDuplicate() throws Exception {
        String location = mvc.perform(post("/createCourse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"courseCode":" cs301 ","courseName":"Algorithms","totalStrength":5,
                                 "prerequisiteCourseCodes":["cs201"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseCode").value("CS301"))
                .andExpect(jsonPath("$.prerequisiteCourseCodes[0]").value("CS201"))
                .andExpect(jsonPath("$.availableSeats").value(5))
                .andExpect(jsonPath("$.waitlistedCount").value(0))
                .andExpect(jsonPath("$.waitlistCapacity").doesNotExist())
                .andExpect(jsonPath("$.availableWaitlistSpots").doesNotExist())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn().getResponse().getHeader("Location");

        assertThat(location).startsWith("http://localhost/getCourses?courseId=");
        String courseId = URI.create(location).getQuery().substring("courseId=".length());
        assertThat(UUID.fromString(courseId).toString()).isEqualTo(courseId);

        mvc.perform(post("/createCourse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"courseCode":"Cs301","courseName":"Replacement","totalStrength":8}
                                """))
                .andExpect(status().isConflict());

        mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(courseId))
                .andExpect(jsonPath("$.courseName").value("Algorithms"))
                .andExpect(jsonPath("$.totalStrength").value(5));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"courseCode\":\" \",\"courseName\":\"Course\",\"totalStrength\":1}",
        "{\"courseCode\":\"NEW\",\"courseName\":\"Course\",\"totalStrength\":0}",
        "{\"courseCode\":\"NEW\",\"courseName\":\"Course\",\"totalStrength\":1,\"prerequisiteCourseCodes\":[null]}"
    })
    void rejectsInvalidCourseDetails(String body) throws Exception {
        mvc.perform(post("/createCourse").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void distinguishesMalformedAndUnknownIds() throws Exception {
        mvc.perform(get("/getCourses").param("courseId", "invalid"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/getCourses").param("courseId", ""))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/getCourses").param("courseId", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
    }
}
