package com.example.courseregistration.controller;

import com.example.courseregistration.dto.CourseResponse;
import com.example.courseregistration.dto.CreateCourseRequest;
import com.example.courseregistration.service.CourseService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
public class CourseController {

    private final CourseService service;

    public CourseController(CourseService service) {
        this.service = service;
    }

    @Operation(summary = "Create a course")
    @ApiResponse(responseCode = "201", description = "Course created",
            content = @Content(schema = @Schema(implementation = CourseResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content)
    @ApiResponse(responseCode = "409", description = "Duplicate course code", content = @Content)
    @PostMapping("/createCourse")
    public ResponseEntity<CourseResponse> createCourse(@RequestBody CreateCourseRequest request) {
        CourseResponse course = CourseResponse.from(service.createCourse(request));
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/getCourses").queryParam("courseId", course.courseId()).build().toUri();
        return ResponseEntity.created(location).body(course);
    }

    @Operation(summary = "List courses or get a course by ID",
            parameters = @Parameter(name = "courseId", in = ParameterIn.QUERY,
                    description = "Course UUID. Omit to list all courses.",
                    schema = @Schema(type = "string", format = "uuid")))
    @ApiResponse(responseCode = "200", description = "One course when courseId is supplied, otherwise an array",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(oneOf = {CourseResponse.class, CourseResponse[].class})))
    @ApiResponse(responseCode = "400", description = "Invalid course ID", content = @Content)
    @ApiResponse(responseCode = "404", description = "Course not found", content = @Content)
    @GetMapping(value = "/getCourses", params = "!courseId")
    public List<CourseResponse> getCourses() {
        return service.getCourses().stream().map(CourseResponse::from).toList();
    }

    @Hidden
    @GetMapping(value = "/getCourses", params = "courseId")
    public CourseResponse getCourse(@RequestParam("courseId") UUID courseId) {
        return CourseResponse.from(service.getCourse(courseId));
    }
}
