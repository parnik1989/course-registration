package com.example.courseregistration.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CourseTest {

    @ParameterizedTest
    @CsvSource({
        "5, 4, 0, 2, 1, 2, OPEN",
        "5, 5, 1, 2, 0, 1, WAITLISTING",
        "5, 5, 2, 2, 0, 0, FULL",
        "1, 1, 0, 0, 0, 0, FULL"
    })
    void derivesCapacityAvailabilityAndStatus(int strength, int enrolled, int waitlisted,
            int capacity, int seats, int spots, CourseStatus status) {
        Course course = new Course(UUID.randomUUID(), "CS101", "Computer Science",
                strength, List.of(), enrolled, waitlisted);

        assertThat(course.waitlistCapacity()).isEqualTo(capacity);
        assertThat(course.availableSeats()).isEqualTo(seats);
        assertThat(course.availableWaitlistSpots()).isEqualTo(spots);
        assertThat(course.status()).isEqualTo(status);
    }
}
