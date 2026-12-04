package com.eduvision.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Proves the User factory returns the right concrete subclass and that polymorphic behaviour differs. */
class UserHierarchyTest {

    @Test
    void factoryReturnsMatchingSubclass() {
        User teacher = User.create("Teacher", "teacher@example.com", "hash", Role.TEACHER, "10");
        User student = User.create("Student", "student@example.com", "hash", Role.STUDENT, "10");
        User developer = User.create("Developer", "developer@example.com", "hash", Role.DEVELOPER, null);

        assertInstanceOf(Teacher.class, teacher);
        assertInstanceOf(Student.class, student);
        assertInstanceOf(ContentDeveloper.class, developer);

        assertEquals(Role.TEACHER, teacher.getRole());
        assertEquals(Role.STUDENT, student.getRole());
        assertEquals(Role.DEVELOPER, developer.getRole());
        assertEquals("10", student.getGrade());
    }

    @Test
    void dashboardViewsDifferPerRole() {
        assertEquals("teacher-dashboard", teacher().getDashboardView());
        assertEquals("student-dashboard", student().getDashboardView());
        assertEquals("developer-dashboard", developer().getDashboardView());
    }

    @Test
    void permissionsDifferAndAreDisjointPerRole() {
        List<String> teacherPermissions = teacher().getPermissions();
        List<String> studentPermissions = student().getPermissions();
        List<String> developerPermissions = developer().getPermissions();

        assertNotEquals(teacherPermissions, studentPermissions);
        assertNotEquals(teacherPermissions, developerPermissions);
        assertNotEquals(studentPermissions, developerPermissions);

        // Each permission string belongs to exactly one role in this rubric demonstration.
        assertTrue(Collections.disjoint(teacherPermissions, studentPermissions));
        assertTrue(Collections.disjoint(teacherPermissions, developerPermissions));
        assertTrue(Collections.disjoint(studentPermissions, developerPermissions));
    }

    private User teacher() {
        return User.create("Teacher", "teacher@example.com", "hash", Role.TEACHER, null);
    }

    private User student() {
        return User.create("Student", "student@example.com", "hash", Role.STUDENT, "10");
    }

    private User developer() {
        return User.create("Developer", "developer@example.com", "hash", Role.DEVELOPER, null);
    }
}
