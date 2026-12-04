package com.eduvision.web;

import com.eduvision.service.ClassService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Class and roster management. Behaviour lives in {@link ClassService}; this is the HTTP layer. */
@RestController
@RequestMapping("/api/classes")
public class ClassController {

    private final ClassService classService;

    public ClassController(ClassService classService) {
        this.classService = classService;
    }

    public record CreateClassRequest(@NotBlank String name, String grade, String section) {
    }

    public record AddMemberRequest(@NotBlank String studentEmail) {
    }

    @GetMapping
    public List<ClassService.ClassDto> list() {
        return classService.list();
    }

    @PostMapping
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<ClassService.ClassDto> create(@Valid @RequestBody CreateClassRequest req) {
        ClassService.ClassDto created = classService.create(req.name(), req.grade(), req.section());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable Long id) {
        return classService.detail(id);
    }

    @PostMapping("/{id}/members")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<ClassService.MemberDto> addMember(@PathVariable Long id,
                                                           @Valid @RequestBody AddMemberRequest req) {
        ClassService.MemberDto member = classService.addMember(id, req.studentEmail());
        return ResponseEntity.status(HttpStatus.CREATED).body(member);
    }

    @DeleteMapping("/{id}/members/{studentId}")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<Void> removeMember(@PathVariable Long id, @PathVariable Long studentId) {
        classService.removeMember(id, studentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/roster")
    @PreAuthorize("hasRole('TEACHER')")
    public List<Map<String, Object>> roster(@PathVariable Long id) {
        return classService.roster(id);
    }
}
