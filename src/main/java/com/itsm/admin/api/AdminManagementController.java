package com.itsm.admin.api;

import com.itsm.admin.application.AdminManagementService;
import com.itsm.admin.dto.CategoryResponse;
import com.itsm.admin.dto.CreateCategoryRequest;
import com.itsm.admin.dto.CreateTeamRequest;
import com.itsm.admin.dto.CreateUserRequest;
import com.itsm.admin.dto.TeamResponse;
import com.itsm.admin.dto.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Administration", description = "Administrator-only user, team, and category provisioning")
public class AdminManagementController {

    private final AdminManagementService adminManagementService;

    public AdminManagementController(AdminManagementService adminManagementService) {
        this.adminManagementService = adminManagementService;
    }

    @GetMapping("/users")
    @Operation(summary = "List users")
    public List<UserResponse> listUsers() {
        return adminManagementService.listUsers();
    }

    @PostMapping("/users")
    @Operation(summary = "Create a user")
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        UserResponse response = adminManagementService.createUser(request);
        return ResponseEntity.created(URI.create("/api/v1/admin/users/" + response.id())).body(response);
    }

    @GetMapping("/teams")
    @Operation(summary = "List teams")
    public List<TeamResponse> listTeams() {
        return adminManagementService.listTeams();
    }

    @PostMapping("/teams")
    @Operation(summary = "Create a team")
    public ResponseEntity<TeamResponse> createTeam(@Valid @RequestBody CreateTeamRequest request) {
        TeamResponse response = adminManagementService.createTeam(request);
        return ResponseEntity.created(URI.create("/api/v1/admin/teams/" + response.id())).body(response);
    }

    @GetMapping("/categories")
    @Operation(summary = "List categories")
    public List<CategoryResponse> listCategories() {
        return adminManagementService.listCategories();
    }

    @PostMapping("/categories")
    @Operation(summary = "Create a category")
    public ResponseEntity<CategoryResponse> createCategory(@Valid @RequestBody CreateCategoryRequest request) {
        CategoryResponse response = adminManagementService.createCategory(request);
        return ResponseEntity.created(URI.create("/api/v1/admin/categories/" + response.id())).body(response);
    }
}
