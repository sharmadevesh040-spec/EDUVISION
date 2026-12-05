package com.eduvision.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.eduvision.domain.ClassMember;
import com.eduvision.domain.EduClass;
import com.eduvision.domain.Role;
import com.eduvision.domain.User;
import com.eduvision.exception.ResourceNotFoundException;
import com.eduvision.repository.AssignmentRepository;
import com.eduvision.repository.ClassMemberRepository;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.repository.ProgressRepository;
import com.eduvision.repository.QuizResultRepository;
import com.eduvision.repository.UserRepository;
import com.eduvision.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Basic delegation + cache behaviour for the extracted ClassService. */
@ExtendWith(MockitoExtension.class)
class ClassServiceTest {

    @Mock
    private EduClassRepository classes;
    @Mock
    private ClassMemberRepository members;
    @Mock
    private UserRepository users;
    @Mock
    private AssignmentRepository assignments;
    @Mock
    private ProgressRepository progress;
    @Mock
    private QuizResultRepository quizResults;
    @Mock
    private CurrentUser currentUser;

    private ClassService service;

    @BeforeEach
    void setUp() {
        service = new ClassService(classes, members, users, assignments, progress, quizResults, currentUser);
    }

    @Test
    void listBuildsDtosAndCachesSummary() {
        User teacher = teacher(1L);
        EduClass eduClass = eduClass(7L, teacher);
        User first = student(10L);
        User second = student(11L);

        when(currentUser.get()).thenReturn(teacher);
        when(classes.findByTeacher(teacher)).thenReturn(List.of(eduClass));
        when(members.findByEduClass(eduClass)).thenReturn(
                List.of(new ClassMember(eduClass, first), new ClassMember(eduClass, second)));
        when(assignments.findByEduClass(eduClass)).thenReturn(List.of());

        List<ClassService.ClassDto> firstRead = service.list();
        List<ClassService.ClassDto> secondRead = service.list();

        assertEquals(1, firstRead.size());
        assertEquals(7L, firstRead.get(0).id());
        assertEquals("Grade 10 Science", firstRead.get(0).name());
        assertEquals(2, firstRead.get(0).studentCount());
        assertEquals(firstRead, secondRead);

        // The second list() call is served from the TTLCache: no repeat count queries.
        verify(members, times(1)).findByEduClass(eduClass);
        verify(assignments, times(1)).findByEduClass(eduClass);
    }

    @Test
    void missingClassRaisesResourceNotFound() {
        when(classes.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.detail(99L));
    }

    @Test
    void addMemberInvalidatesCachedClassSummary() {
        User teacher = teacher(1L);
        User student = student(10L);
        EduClass eduClass = eduClass(7L, teacher);

        when(currentUser.get()).thenReturn(teacher);
        when(classes.findByTeacher(teacher)).thenReturn(List.of(eduClass));
        when(members.findByEduClass(eduClass)).thenReturn(List.of());
        when(assignments.findByEduClass(eduClass)).thenReturn(List.of());
        service.list(); // prime the cache

        when(classes.findById(7L)).thenReturn(Optional.of(eduClass));
        when(users.findByEmailIgnoreCase("student@example.com")).thenReturn(Optional.of(student));
        when(members.findByEduClassAndStudent(eduClass, student)).thenReturn(Optional.empty());
        when(members.save(any(ClassMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ClassService.MemberDto added = service.addMember(7L, "student@example.com");
        assertEquals(10L, added.studentId());

        service.list(); // must recompute because addMember invalidated the entry
        verify(members, times(2)).findByEduClass(eduClass);
    }

    private User teacher(Long id) {
        User user = User.create("Ms. Teacher", "teacher@example.com", "hash", Role.TEACHER, "10");
        user.id = id;
        return user;
    }

    private User student(Long id) {
        User user = User.create("Student " + id, "student" + id + "@example.com", "hash", Role.STUDENT, "10");
        user.id = id;
        return user;
    }

    private EduClass eduClass(Long id, User teacher) {
        EduClass eduClass = new EduClass("Grade 10 Science", "10", "A", teacher);
        eduClass.id = id;
        return eduClass;
    }
}
