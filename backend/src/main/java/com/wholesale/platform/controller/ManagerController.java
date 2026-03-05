package com.wholesale.platform.controller;

import com.wholesale.platform.dto.*;
import com.wholesale.platform.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/managers")
@RequiredArgsConstructor
@Tag(name = "Manager Management", description = "CRUD and search for managers (Super Manager only)")
public class ManagerController {

    private final UserService userService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SUPER_MANAGER')")
    @Operation(summary = "Create Manager", description = "Register a new manager (Super Manager only)")
    public ResponseEntity<UserResponse> createManager(
            @Valid @RequestPart("data") CreateManagerRequest request,
            @RequestPart(value = "profileImage", required = false) MultipartFile profileImage) {
        UserResponse response = userService.createManager(request, profileImage);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "List Managers", description = "Get paginated list of managers with optional search")
    public ResponseEntity<Page<UserResponse>> getManagers(
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Page<UserResponse> managers = userService.getManagers(search,
                PageRequest.of(page, size, Sort.by("createdAt").descending()));
        return ResponseEntity.ok(managers);
    }

    @PatchMapping("/{id}/block")
    @PreAuthorize("hasRole('SUPER_MANAGER')")
    @Operation(summary = "Block Manager", description = "Block a manager from logging in")
    public ResponseEntity<Map<String, String>> blockManager(@PathVariable("id") Long id) {
        userService.blockManager(id);
        return ResponseEntity.ok(Map.of("message", "Manager blocked successfully"));
    }

    @PatchMapping("/{id}/unblock")
    @PreAuthorize("hasRole('SUPER_MANAGER')")
    @Operation(summary = "Unblock Manager", description = "Unblock a previously blocked manager")
    public ResponseEntity<Map<String, String>> unblockManager(@PathVariable("id") Long id) {
        userService.unblockManager(id);
        return ResponseEntity.ok(Map.of("message", "Manager unblocked successfully"));
    }
}
