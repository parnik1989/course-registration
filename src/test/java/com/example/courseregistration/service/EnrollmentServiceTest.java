package com.example.courseregistration.service;

import static com.example.courseregistration.model.EnrollmentStatus.DROPPED;
import static com.example.courseregistration.model.EnrollmentStatus.ENROLLED;
import static com.example.courseregistration.model.EnrollmentStatus.REJECTED;
import static com.example.courseregistration.model.EnrollmentStatus.WAITLISTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.courseregistration.exception.EnrollmentConflictException;
import com.example.courseregistration.model.Course;
import com.example.courseregistration.model.CourseStatus;
import com.example.courseregistration.model.EnrollmentStatus;
import com.example.courseregistration.model.Student;
import com.example.courseregistration.repository.InMemoryCourseRepository;
import com.example.courseregistration.repository.InMemoryStudentRepository;
import com.example.courseregistration.validator.EligibilityValidator;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EnrollmentServiceTest {

    private final UUID courseId = UUID.randomUUID();
    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryStudentRepository students = new InMemoryStudentRepository();
    private final EnrollmentService service = new EnrollmentService(courses, students, new EligibilityValidator());

    @BeforeEach
    void setUp() {
        courses.insert(new Course(courseId, "CS201", "Data Structures", 4, List.of("CS101"), 0, 0));
        for (int i = 0; i < 12; i++) {
            students.save(new Student("s" + i, "Student " + i, Set.of("CS101")));
        }
    }

    @Test
    void skipsIneligibleHeadAndPromotesNextEligibleStudent() {
        fillCourseAndWaitlist();
        students.save(new Student("s4", "Student 4", Set.of()));

        assertThat(service.drop("s0", courseId).enrollmentStatus()).isEqualTo(DROPPED);
        assertThat(service.status("s4", courseId).enrollmentStatus()).isEqualTo(REJECTED);
        assertThat(service.status("s4", courseId).rejectionReason()).contains("CS101");
        assertThat(service.status("s5", courseId).enrollmentStatus()).isEqualTo(ENROLLED);
        assertThat(courses.findById(courseId).orElseThrow().status()).isEqualTo(CourseStatus.WAITLISTING);

        students.save(new Student("s4", "Student 4", Set.of("CS101")));
        assertThat(service.enroll("s4", courseId).rejectionReason()).isNull();
        assertThat(service.enroll("s0", courseId).waitlistPosition()).isEqualTo(2);
        assertThat(service.status("s4", courseId).enrollmentStatus()).isEqualTo(WAITLISTED);
    }

    @Test
    void preservesFifoOrderWhenDuplicateIsRejected() {
        fillCourseAndWaitlist();

        assertThatThrownBy(() -> service.enroll("s4", courseId))
                .isInstanceOf(EnrollmentConflictException.class);
        assertThat(service.enroll("s6", courseId).waitlistPosition()).isEqualTo(3);
        service.drop("s1", courseId);
        assertThat(service.status("s4", courseId).enrollmentStatus()).isEqualTo(ENROLLED);
        assertThat(service.status("s5", courseId).waitlistPosition()).isEqualTo(1);
        assertThat(service.status("s6", courseId).waitlistPosition()).isEqualTo(2);
    }

    @Test
    void concurrentRequestsRespectSeatCapacityAndRejectDuplicateDrops() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<EnrollmentStatus>> futures = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                String studentId = "s" + i;
                futures.add(executor.submit(() -> {
                    start.await();
                    return service.enroll(studentId, courseId).enrollmentStatus();
                }));
            }
            start.countDown();
            List<EnrollmentStatus> outcomes = new ArrayList<>();
            for (Future<EnrollmentStatus> future : futures) {
                outcomes.add(future.get(5, TimeUnit.SECONDS));
            }
            assertThat(outcomes).containsExactlyInAnyOrder(
                    ENROLLED, ENROLLED, ENROLLED, ENROLLED, WAITLISTED, WAITLISTED,
                    WAITLISTED, WAITLISTED, WAITLISTED, WAITLISTED, WAITLISTED, WAITLISTED);
            Course course = courses.findById(courseId).orElseThrow();
            assertThat(course.enrolledCount()).isEqualTo(4);
            assertThat(course.waitlistedCount()).isEqualTo(8);
            assertThat(course.status()).isEqualTo(CourseStatus.WAITLISTING);

            List<String> enrolled = new ArrayList<>();
            for (int i = 0; i < outcomes.size(); i++) {
                if (outcomes.get(i) == ENROLLED) {
                    enrolled.add("s" + i);
                }
            }
            CountDownLatch dropStart = new CountDownLatch(1);
            Future<Boolean> firstDrop = executor.submit(() -> dropAfterSignal(enrolled.getFirst(), dropStart));
            Future<Boolean> duplicateDrop = executor.submit(() -> dropAfterSignal(enrolled.getFirst(), dropStart));
            Future<Boolean> secondDrop = executor.submit(() -> dropAfterSignal(enrolled.get(1), dropStart));
            dropStart.countDown();
            assertThat(List.of(firstDrop.get(5, TimeUnit.SECONDS), duplicateDrop.get(5, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
            assertThat(secondDrop.get(5, TimeUnit.SECONDS)).isTrue();
            Course afterDrops = courses.findById(courseId).orElseThrow();
            assertThat(afterDrops.enrolledCount()).isEqualTo(4);
            assertThat(afterDrops.waitlistedCount()).isEqualTo(6);
        }
    }

    @Test
    void concurrentDropAndNewEnrollmentPromoteEarliestEligibleWaitlistedStudent() throws Exception {
        fillCourseAndWaitlist();
        assertThat(service.enroll("s6", courseId).waitlistPosition()).isEqualTo(3);
        students.save(new Student("s4", "Student 4", Set.of()));

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var drop = executor.submit(() -> {
                ready.countDown();
                start.await();
                return service.drop("s0", courseId).enrollmentStatus();
            });
            var enroll = executor.submit(() -> {
                ready.countDown();
                start.await();
                return service.enroll("s7", courseId).enrollmentStatus();
            });
            try {
                assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            } finally {
                start.countDown();
            }
            assertThat(drop.get(5, TimeUnit.SECONDS)).isEqualTo(DROPPED);
            assertThat(enroll.get(5, TimeUnit.SECONDS)).isEqualTo(WAITLISTED);
        }

        assertThat(service.status("s4", courseId).enrollmentStatus()).isEqualTo(REJECTED);
        assertThat(service.status("s5", courseId).enrollmentStatus()).isEqualTo(ENROLLED);
        assertThat(service.status("s6", courseId).waitlistPosition()).isEqualTo(1);
        assertThat(service.status("s7", courseId).waitlistPosition()).isEqualTo(2);
        Course course = courses.findById(courseId).orElseThrow();
        assertThat(course.availableSeats()).isZero();
        assertThat(course.waitlistedCount()).isEqualTo(2);
    }

    @Test
    void simultaneousEnrollmentOfSameStudentCreatesOneEntry() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<Boolean> request = () -> {
                start.await();
                try {
                    service.enroll("s0", courseId);
                    return true;
                } catch (EnrollmentConflictException exception) {
                    return false;
                }
            };
            Future<Boolean> first = executor.submit(request);
            Future<Boolean> second = executor.submit(request);
            start.countDown();

            assertThat(List.of(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
            assertThat(courses.findById(courseId).orElseThrow().enrolledCount()).isEqualTo(1);
        }
    }

    private boolean dropAfterSignal(String studentId, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            service.drop(studentId, courseId);
            return true;
        } catch (EnrollmentConflictException exception) {
            return false;
        }
    }

    private void fillCourseAndWaitlist() {
        for (int i = 0; i < 4; i++) {
            assertThat(service.enroll("s" + i, courseId).enrollmentStatus()).isEqualTo(ENROLLED);
        }
        assertThat(service.enroll("s4", courseId).waitlistPosition()).isEqualTo(1);
        assertThat(service.enroll("s5", courseId).waitlistPosition()).isEqualTo(2);
    }
}
