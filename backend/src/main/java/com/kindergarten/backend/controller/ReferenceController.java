package com.kindergarten.backend.controller;

import com.kindergarten.backend.dto.GroupRequest;
import com.kindergarten.backend.dto.GroupResponse;
import com.kindergarten.backend.service.StudyGroupService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import com.kindergarten.backend.error.ResourceNotFoundException;

@RestController
@RequestMapping("/api")
public class ReferenceController {
    private final StudyGroupService studyGroupService;

    public ReferenceController(StudyGroupService studyGroupService) {
        this.studyGroupService = studyGroupService;
    }

    @GetMapping("/references")
    public List<GroupResponse> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
        return studyGroupService.findAll().stream()
                .filter(group -> includeInactive || group.active())
                .toList();
    }

    @PostMapping("/references")
    @PreAuthorize("hasAnyRole('EDITOR', 'ADMIN')")
    public ResponseEntity<GroupResponse> create(@Valid @RequestBody GroupRequest request) {
        return ResponseEntity.ok(studyGroupService.create(request));
    }

    @PutMapping("/references/{id}")
    @PreAuthorize("hasAnyRole('EDITOR', 'ADMIN')")
    public ResponseEntity<GroupResponse> update(@PathVariable UUID id, @RequestBody GroupRequest request) {
        return ResponseEntity.ok(studyGroupService.update(id, request.name()));
    }

    @PatchMapping("/references/{id}/toggle")
    @PreAuthorize("hasAnyRole('EDITOR', 'ADMIN')")
    public ResponseEntity<GroupResponse> toggle(@PathVariable UUID id) {
        return ResponseEntity.ok(studyGroupService.toggle(id));
    }
}
