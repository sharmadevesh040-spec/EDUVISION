package com.eduvision.domain;

import java.util.List;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** A student: explores AR lessons, tracks progress and submits quizzes/assignments. */
@Entity
@DiscriminatorValue("STUDENT")
public class Student extends User {

    protected Student() {
    }

    Student(String name, String email, String passwordHash, Role role, String grade) {
        super(name, email, passwordHash, role, grade);
    }

    @Override
    public String getDashboardView() {
        return "student-dashboard";
    }

    @Override
    public List<String> getPermissions() {
        return List.of("assignment:submit", "content:view", "progress:track", "quiz:take");
    }
}
