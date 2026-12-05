package com.eduvision.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * A platform account: teacher, student or content developer.
 *
 * <p>This is an abstract single-table inheritance root: every concrete role is represented by a
 * subclass ({@link Teacher}, {@link Student}, {@link ContentDeveloper}) and stored in the same
 * {@code users} table with a {@code user_type} discriminator. Callers should create accounts via
 * the {@link #create(String, String, String, Role, String)} factory so the correct subtype is
 * instantiated. Passwords are never stored plain text - see com.eduvision.util.PasswordUtil.
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "user_type", discriminatorType = DiscriminatorType.STRING)
public abstract class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "name", nullable = false, length = 120)
    public String name;

    @Column(name = "email", nullable = false, unique = true, length = 180)
    public String email;

    /** PBKDF2 hash produced by PasswordUtil.hash(...). Never plain text. */
    @Column(name = "password_hash", nullable = false, length = 300)
    /**
     * PBKDF2 hash. NEVER serialize it: several endpoints return entities that embed a {@code User}
     * (feedback, live participants), so this field is explicitly excluded from all JSON output.
     */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    public Role role;

    @Column(name = "grade", length = 40)
    public String grade;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt;

    /** Required by JPA for entity/proxy instantiation. */
    public User() {
    }

    protected User(String name, String email, String passwordHash, Role role, String grade) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.grade = grade;
    }

    /**
     * Factory that hides concrete subtype selection from callers. This is the only supported way
     * to create a new platform user in application code.
     */
    public static User create(String name, String email, String passwordHash, Role role, String grade) {
        Objects.requireNonNull(role, "role must not be null");
        return switch (role) {
            case TEACHER -> new Teacher(name, email, passwordHash, role, grade);
            case STUDENT -> new Student(name, email, passwordHash, role, grade);
            case DEVELOPER -> new ContentDeveloper(name, email, passwordHash, role, grade);
        };
    }

    /** The role-specific landing page key used by the client router. */
    public abstract String getDashboardView();

    /** The distinct capabilities granted to this role. */
    public abstract List<String> getPermissions();

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getGrade() {
        return grade;
    }

    public void setGrade(String grade) {
        this.grade = grade;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
