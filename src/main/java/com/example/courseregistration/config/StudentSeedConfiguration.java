package com.example.courseregistration.config;

import com.example.courseregistration.model.Student;
import com.example.courseregistration.repository.InMemoryStudentRepository;
import java.util.List;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(StudentSeedConfiguration.SeedStudents.class)
public class StudentSeedConfiguration {

    @Bean
    ApplicationRunner loadStudents(SeedStudents seedStudents, InMemoryStudentRepository repository) {
        return args -> seedStudents.students().forEach(repository::save);
    }

    @ConfigurationProperties("course-registration")
    public record SeedStudents(List<Student> students) {
    }
}
