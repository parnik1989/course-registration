package com.example.courseregistration.config;

import com.example.courseregistration.dto.CreateCourseRequest;
import com.example.courseregistration.service.CourseService;
import java.util.List;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CourseSeedConfiguration.SeedCourses.class)
public class CourseSeedConfiguration {

    @Bean
    ApplicationRunner loadCourses(SeedCourses seedCourses, CourseService service) {
        return args -> seedCourses.courses().forEach(service::createCourse);
    }

    @ConfigurationProperties("course-registration")
    public record SeedCourses(List<CreateCourseRequest> courses) {
    }
}
