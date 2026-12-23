package com.itsm.admin.api;

import com.itsm.admin.application.AdminManagementService;
import com.itsm.admin.dto.CategoryResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Categories", description = "Active incident categories available to authenticated users")
public class CategoryController {

    private final AdminManagementService adminManagementService;

    public CategoryController(AdminManagementService adminManagementService) {
        this.adminManagementService = adminManagementService;
    }

    @GetMapping
    @Operation(summary = "List active incident categories")
    public List<CategoryResponse> listActiveCategories() {
        return adminManagementService.listActiveCategories();
    }
}
