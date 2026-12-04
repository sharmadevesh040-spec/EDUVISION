package com.eduvision.domain;

import java.util.List;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** A teacher: owns classes, assigns AR activities and reviews student engagement. */
@Entity
@DiscriminatorValue("TEACHER")
public class Teacher extends User {

    protected Teacher() {
    }

    Teacher(String name, String email, String passwordHash, Role role, String grade) {
        super(name, email, passwordHash, role, grade);
    }

    @Override
    public String getDashboardView() {
        return "teacher-dashboard";
    }

    @Override
    public List<String> getPermissions() {
        return List.of("class:manage", "assignment:create", "analytics:view",
                "content:review", "quiz:review");
    }
}
