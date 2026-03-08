package com.figai.catalog.controller;

import com.figai.catalog.dto.AddItemRequest;
import com.figai.catalog.dto.CreateProjectRequest;
import com.figai.catalog.dto.ProjectResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.figai.catalog.dto.UpdateQuantityRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.figai.catalog.service.ProjectService;

import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Slf4j
@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
@Tag(name = "Sample Projects", description = "Workflow for requesting product samples")
public class ProjectController {

    private final ProjectService projectService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new project")
    public ProjectResponse createProject(@Valid @RequestBody CreateProjectRequest request) {
        log.info("Received request to create project with name: {}", request.name());
        return projectService.createProject(request);
    }

    @GetMapping
    @Operation(summary = "List all projects")
    public Page<ProjectResponse> getAllProjects(Pageable pageable) {
        return projectService.getAllProjects(pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get project details")
    public ProjectResponse getProject(@PathVariable Long id) {
        return projectService.getProject(id);
    }

    @PostMapping("/{id}/items")
    @Operation(summary = "Add an item to a draft project")
    public ProjectResponse addItem(@PathVariable Long id, @Valid @RequestBody AddItemRequest request) {
        log.info("Received request to add item {} to project {}", request.productId(), id);
        return projectService.addItem(id, request);
    }

    @DeleteMapping("/{id}/items/{productId}")
    @Operation(summary = "Remove an item from a project")
    public ProjectResponse removeItem(@PathVariable Long id, @PathVariable Long productId) {
        return projectService.removeItem(id, productId);
    }

    @PatchMapping("/{id}/items/{productId}")
    @Operation(summary = "Update an item's quantity within a project")
    public ProjectResponse updateItemQuantity(
            @PathVariable Long id,
            @PathVariable Long productId,
            @Valid @RequestBody UpdateQuantityRequest request) {
        return projectService.updateItemQuantity(id, productId, request.quantityKg());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an entire draft project")
    public void deleteProject(@PathVariable Long id) {
        log.info("Received request to delete project {}", id);
        projectService.deleteProject(id);
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit the project", description = "Transitions from DRAFT to SUBMITTED")
    public ProjectResponse submitProject(@PathVariable Long id) {
        log.info("Received request to submit project {}", id);
        return projectService.submitProject(id);
    }
}
