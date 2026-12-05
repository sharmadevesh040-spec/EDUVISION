package com.eduvision.service;

import com.eduvision.domain.Assignment;
import com.eduvision.domain.ClassMember;
import com.eduvision.domain.EduClass;
import com.eduvision.domain.Progress;
import com.eduvision.domain.QuizResult;
import com.eduvision.domain.Role;
import com.eduvision.domain.User;
import com.eduvision.exception.ForbiddenOperationException;
import com.eduvision.exception.ResourceNotFoundException;
import com.eduvision.exception.ValidationException;
import com.eduvision.repository.AssignmentRepository;
import com.eduvision.repository.ClassMemberRepository;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.repository.ProgressRepository;
import com.eduvision.repository.QuizResultRepository;
import com.eduvision.repository.UserRepository;
import com.eduvision.security.CurrentUser;
import com.eduvision.util.TTLCache;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Owns class list/detail and roster assembly. Read-mostly class summaries are memoised in a short
 * lived {@link TTLCache}; create/add-member/remove-member invalidate the affected entry so the
 * controller can keep its previous response semantics while avoiding repeated count queries.
 */
@Service
public class ClassService {

    /** Class DTO is cached briefly: roster size changes frequently during a live lesson. */
    private static final long CLASS_CACHE_TTL_MILLIS = 10_000L;
    private static final int CLASS_CACHE_MAX_ENTRIES = 1_000;

    private final EduClassRepository classes;
    private final ClassMemberRepository members;
    private final UserRepository users;
    private final AssignmentRepository assignments;
    private final ProgressRepository progress;
    private final QuizResultRepository quizResults;
    private final CurrentUser currentUser;
    private final TTLCache<Long, ClassDto> classCache =
            new TTLCache<>(CLASS_CACHE_TTL_MILLIS, CLASS_CACHE_MAX_ENTRIES);

    public ClassService(EduClassRepository classes, ClassMemberRepository members, UserRepository users,
                        AssignmentRepository assignments, ProgressRepository progress,
                        QuizResultRepository quizResults, CurrentUser currentUser) {
        this.classes = classes;
        this.members = members;
        this.users = users;
        this.assignments = assignments;
        this.progress = progress;
        this.quizResults = quizResults;
        this.currentUser = currentUser;
    }

    public record ClassDto(Long id, String name, String grade, String section,
                           String teacherName, int studentCount, int assignmentCount) {
    }

    public record MemberDto(Long studentId, String name, String email, String grade, String joinedAt) {
    }

    public List<ClassDto> list() {
        User me = currentUser.get();
        Set<EduClass> visible = new LinkedHashSet<>(
                me.role == Role.TEACHER
                        ? classes.findByTeacher(me)
                        : members.findByStudent(me).stream().map(m -> m.eduClass).toList());
        return visible.stream().map(this::cachedDto).toList();
    }

    public ClassDto create(String name, String grade, String section) {
        EduClass c = classes.save(new EduClass(name.trim(), grade, section, currentUser.get()));
        ClassDto dto = toDto(c);
        classCache.put(c.id, dto);
        return dto;
    }

    public Map<String, Object> detail(Long id) {
        EduClass c = requireClass(id);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("class", cachedDto(c));
        body.put("members", members.findByEduClass(c).stream()
                .map(m -> new MemberDto(m.student.id, m.student.name, m.student.email,
                        m.student.grade, m.joinedAt.toString()))
                .toList());
        body.put("assignments", assignments.findByEduClassOrderByIdAsc(c).stream()
                .map(a -> Map.<String, Object>of("id", a.id, "title", a.title,
                        "status", a.status.name(), "deadline", String.valueOf(a.deadline),
                        "contentTitle", a.content.title))
                .toList());
        return body;
    }

    public MemberDto addMember(Long id, String studentEmail) {
        EduClass c = requireClass(id);
        if (!c.teacher.getId().equals(currentUser.get().id)) {
            throw new ForbiddenOperationException("You do not teach this class");
        }
        User student = users.findByEmailIgnoreCase(studentEmail.trim())
                .orElseThrow(() -> new ResourceNotFoundException("No user with that email"));
        if (student.role != Role.STUDENT) {
            throw new ValidationException("Only students can be enrolled in a class");
        }
        members.findByEduClassAndStudent(c, student)
                .orElseGet(() -> members.save(new ClassMember(c, student)));
        classCache.remove(id);
        return new MemberDto(student.id, student.name, student.email, student.grade,
                Instant.now().toString());
    }

    public void removeMember(Long id, Long studentId) {
        EduClass c = requireClass(id);
        User student = users.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
        members.findByEduClassAndStudent(c, student).ifPresent(members::delete);
        classCache.remove(id);
    }

    /** Roster with a per-student activity summary so a teacher can spot who needs support. */
    public List<Map<String, Object>> roster(Long id) {
        EduClass c = requireClass(id);
        List<Assignment> classAssignments = assignments.findByEduClassOrderByIdAsc(c);
        return members.findByEduClass(c).stream().map(m -> {
            User s = m.student;
            List<Progress> rows = progress.findByStudentOrderByLastAccessedDesc(s);
            long timeSpent = rows.stream().mapToLong(p -> p.timeSpentSeconds).sum();
            List<QuizResult> results = quizResults.findByStudentOrderBySubmittedAtDesc(s);
            double avgScore = results.stream().mapToInt(r -> r.score).average().orElse(0);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("studentId", s.id);
            row.put("name", s.name);
            row.put("email", s.email);
            row.put("completedAssignments", classAssignments.stream()
                    .filter(a -> rows.stream().anyMatch(p -> p.assignment != null
                            && a.id.equals(p.assignment.id) && p.completion >= 100)).count());
            row.put("totalAssignments", classAssignments.size());
            row.put("avgQuizScore", Math.round(avgScore));
            row.put("timeSpentSeconds", timeSpent);
            row.put("lastAccessed", rows.stream().map(p -> p.lastAccessed.toString())
                    .findFirst().orElse("never"));
            return row;
        }).toList();
    }

    /** Recompute and memoise the summary for an already-loaded class. */
    private ClassDto cachedDto(EduClass c) {
        ClassDto cached = classCache.get(c.id);
        if (cached != null) {
            return cached;
        }
        ClassDto dto = toDto(c);
        classCache.put(c.id, dto);
        return dto;
    }

    private EduClass requireClass(Long id) {
        return classes.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found"));
    }

    private ClassDto toDto(EduClass c) {
        return new ClassDto(c.id, c.name, c.grade, c.section, c.teacher.name,
                members.findByEduClass(c).size(), assignments.findByEduClass(c).size());
    }
}
