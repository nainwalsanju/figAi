package com.figai.catalog.service;

import com.figai.catalog.exception.InvalidStateException;
import com.figai.catalog.exception.ResourceNotFoundException;
import com.figai.catalog.entity.Product;
import com.figai.catalog.repository.ProductRepository;
import com.figai.catalog.dto.AddItemRequest;
import com.figai.catalog.dto.CreateProjectRequest;
import com.figai.catalog.dto.ProjectResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import com.figai.catalog.entity.SampleProject;
import com.figai.catalog.entity.ProjectItem;
import com.figai.catalog.entity.ProjectStatus;
import com.figai.catalog.repository.SampleProjectRepository;
import com.figai.catalog.repository.ProjectItemRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ProjectService {

    private final SampleProjectRepository projectRepository;
    private final ProjectItemRepository itemRepository;
    private final ProductRepository productRepository;

    public ProjectResponse createProject(CreateProjectRequest request) {
        if (StringUtils.hasText(request.idempotencyKey())) {
            Optional<SampleProject> existing = projectRepository.findByIdempotencyKey(request.idempotencyKey());
            if (existing.isPresent()) {
                log.info("Project with idempotency key {} already exists. Returning existing project.",
                        request.idempotencyKey());
                return ProjectResponse.from(existing.get());
            }
        }

        SampleProject project = SampleProject.builder()
                .name(request.name())
                .idempotencyKey(request.idempotencyKey())
                .requesterName(request.requesterName())
                .requesterEmail(request.requesterEmail())
                .createdAt(Instant.now())
                .build();

        try {
            return ProjectResponse.from(projectRepository.saveAndFlush(project));
        } catch (DataIntegrityViolationException ex) {
            if (!StringUtils.hasText(request.idempotencyKey())) {
                throw ex;
            }

            return projectRepository.findByIdempotencyKey(request.idempotencyKey())
                    .map(existing -> {
                        log.info("Recovered existing project for duplicated idempotency key {}",
                                request.idempotencyKey());
                        return ProjectResponse.from(existing);
                    })
                    .orElseThrow(() -> ex);
        }
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<ProjectResponse> getAllProjects(
            org.springframework.data.domain.Pageable pageable) {
        log.info("Fetching all projects with pagination: {}", pageable);
        return projectRepository.findAll(pageable).map(ProjectResponse::from);
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(Long id) {
        log.info("Fetching project with id: {}", id);
        return ProjectResponse.from(findProject(id));
    }

    public ProjectResponse addItem(Long projectId, AddItemRequest request) {
        SampleProject project = findProject(projectId);

        if (project.getStatus() != ProjectStatus.DRAFT) {
            throw new InvalidStateException("Cannot add items to a " + project.getStatus() + " project.");
        }

        if (itemRepository.existsByProjectIdAndProductId(projectId, request.productId())) {
            log.warn("Attempt to add duplicate product {} to project {}", request.productId(), projectId);
            throw new InvalidStateException("Product is already in the project.");
        }

        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + request.productId()));

        try {
            ProjectItem item = ProjectItem.builder()
                    .project(project)
                    .product(product)
                    .quantityKg(request.quantityKg())
                    .note(request.note())
                    .addedAt(Instant.now())
                    .build();

            project.addItem(item);
            return ProjectResponse.from(projectRepository.saveAndFlush(project));
        } catch (DataIntegrityViolationException e) {
            log.warn("Attempt to add duplicate product {} to project {}", request.productId(), projectId);
            throw new InvalidStateException("Product is already in the project.");
        }
    }

    @Transactional
    public ProjectResponse removeItem(Long projectId, Long productId) {
        log.info("Removing product {} from project {}", productId, projectId);
        SampleProject project = findProject(projectId);

        if (project.getStatus() != ProjectStatus.DRAFT) {
            log.warn("Cannot remove item. Project {} is not in DRAFT state.", projectId);
            throw new InvalidStateException("Cannot remove items from a " + project.getStatus() + " project.");
        }

        ProjectItem item = itemRepository.findByProjectIdAndProductId(projectId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Item not found in project."));

        project.removeItem(item);
        return ProjectResponse.from(projectRepository.save(project));
    }

    public ProjectResponse updateItemQuantity(Long projectId, Long productId, Integer newQuantity) {
        log.info("Updating quantity for product {} in project {} to {}", productId, projectId, newQuantity);
        SampleProject project = findProject(projectId);

        if (project.getStatus() != ProjectStatus.DRAFT) {
            log.warn("Cannot update item quantity. Project {} is not in DRAFT state.", projectId);
            throw new InvalidStateException("Cannot update items in a " + project.getStatus() + " project.");
        }

        ProjectItem item = itemRepository.findByProjectIdAndProductId(projectId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Item not found in project."));

        item.setQuantityKg(newQuantity);
        itemRepository.saveAndFlush(item);
        return ProjectResponse.from(project);
    }

    @Transactional
    public void deleteProject(Long projectId) {
        log.info("Deleting project {}", projectId);
        SampleProject project = findProject(projectId);

        if (project.getStatus() != ProjectStatus.DRAFT) {
            log.warn("Cannot delete project {}. It is not in DRAFT state.", projectId);
            throw new InvalidStateException("Only DRAFT projects can be deleted.");
        }

        project.setDeleted(true);
        projectRepository.save(project);
    }

    public ProjectResponse submitProject(Long projectId) {
        log.info("Submitting project {}", projectId);
        SampleProject project = findProject(projectId);

        if (project.getStatus() != ProjectStatus.DRAFT) {
            log.warn("Cannot submit project {}. It is already {}", projectId, project.getStatus());
            throw new InvalidStateException("Project is already " + project.getStatus());
        }

        if (project.getItems().isEmpty()) {
            log.warn("Cannot submit empty project {}", projectId);
            throw new InvalidStateException("Cannot submit an empty project. Add at least one item.");
        }

        project.setStatus(ProjectStatus.SUBMITTED);
        project.setSubmittedAt(Instant.now());

        return ProjectResponse.from(projectRepository.save(project));
    }

    private SampleProject findProject(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Failed to find project with ID: {}", id);
                    return new ResourceNotFoundException("Project not found with id: " + id);
                });
    }
}
