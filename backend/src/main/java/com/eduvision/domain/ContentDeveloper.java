package com.eduvision.domain;

import java.util.List;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** A content developer: authors, tests and publishes AR lessons. */
@Entity
@DiscriminatorValue("DEVELOPER")
public class ContentDeveloper extends User {

    protected ContentDeveloper() {
    }

    ContentDeveloper(String name, String email, String passwordHash, Role role, String grade) {
        super(name, email, passwordHash, role, grade);
    }

    @Override
    public String getDashboardView() {
        return "developer-dashboard";
    }

    @Override
    public List<String> getPermissions() {
        return List.of("content:author", "content:publish", "tracking:test");
    }
}
