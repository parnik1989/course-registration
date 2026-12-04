package com.example.courseregistration.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CourseTest {

    @ParameterizedTest
    @CsvSource({
        "5, 4, 0, 1, OPEN",
        "5, 5, 1, 0, WAITLISTING",
        "5, 5, 10, 0, WAITLISTING",
        "1, 1, 0, 0, WAITLISTING"
    })
    void derivesCapacityAvailabilityAndStatus(int strength, int enrolled, int waitlisted,
            int seats, CourseStatus status) {
        Course course = new Course(UUID.randomUUID(), "CS101", "Computer Science",
                strength, List.of(), enrolled, waitlisted);

        assertThat(course.availableSeats()).isEqualTo(seats);
        assertThat(course.status()).isEqualTo(status);
    }
}
