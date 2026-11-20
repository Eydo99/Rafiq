package com.example.rafiq.resources.service;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Temporary: replace with the logged-in student once login is merged. */
@Component
public class DevCurrentStudentProvider implements CurrentStudentProvider {

    private final UUID studentId;

    public DevCurrentStudentProvider(
            @Value("${rafiq.dev-student-id:00000000-0000-0000-0000-000000000001}") UUID studentId) {
        this.studentId = studentId;
    }

    @Override
    public UUID currentStudentId() {
        return studentId;
    }
}