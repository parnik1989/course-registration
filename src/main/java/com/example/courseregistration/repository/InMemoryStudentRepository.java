package com.example.courseregistration.repository;

import com.example.courseregistration.model.Student;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryStudentRepository {

    private final ConcurrentMap<String, Student> students = new ConcurrentHashMap<>();

    public Optional<Student> findById(String studentId) {
        return Optional.ofNullable(students.get(studentId));
    }

    public void save(Student student) {
        students.put(student.studentId(), student);
    }
}
