package com.figai.catalog.service;

import com.figai.catalog.dto.AddItemRequest;
import com.figai.catalog.dto.CreateProjectRequest;
import com.figai.catalog.dto.ProjectResponse;
import com.figai.catalog.entity.Product;
import com.figai.catalog.entity.ProjectStatus;
import com.figai.catalog.entity.ProjectItem;
import com.figai.catalog.entity.SampleProject;
import com.figai.catalog.repository.ProductRepository;
import com.figai.catalog.repository.ProjectItemRepository;
import com.figai.catalog.repository.SampleProjectRepository;
import com.figai.catalog.exception.InvalidStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.dao.DataIntegrityViolationException;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private SampleProjectRepository projectRepository;
    @Mock
    private ProjectItemRepository itemRepository;
    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProjectService projectService;

    @Test
    @DisplayName("Should return existing project when idempotency key matches")
    void shouldReturnExistingProjectWithIdempotencyKey() {
        // Arrange
        String key = "test-key";
        CreateProjectRequest request = CreateProjectRequest.builder()
                .idempotencyKey(key)
                .name("New Project")
                .requesterName("Jane Doe")
                .requesterEmail("jane@example.com")
                .build();

        SampleProject existingProject = SampleProject.builder()
                .id(1L)
                .idempotencyKey(key)
                .name("Old Project")
                .requesterName("Jane Doe")
                .requesterEmail("jane@example.com")
                .status(ProjectStatus.DRAFT)
                .build();

        when(projectRepository.findByIdempotencyKey(key)).thenReturn(Optional.of(existingProject));

        // Act
        ProjectResponse response = projectService.createProject(request);

        // Assert
        assertEquals(1L, response.id());
        assertEquals("Old Project", response.name());
        verify(projectRepository, times(1)).findByIdempotencyKey(key);
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Should create new project when idempotency key is new")
    void shouldCreateNewProject() {
        // Arrange
        CreateProjectRequest request = CreateProjectRequest.builder()
                .name("New Project")
                .requesterName("Jane Doe")
                .requesterEmail("jane@example.com")
                .build();

        when(projectRepository.saveAndFlush(any())).thenAnswer(inv -> {
            SampleProject p = inv.getArgument(0);
            p.setId(100L);
            return p;
        });

        // Act
        ProjectResponse response = projectService.createProject(request);

        // Assert
        assertEquals(100L, response.id());
        assertEquals("New Project", response.name());
        verify(projectRepository, times(1)).saveAndFlush(any());
    }

    @Test
    @DisplayName("Should recover existing project when idempotent create races on unique key")
    void shouldRecoverExistingProjectWhenCreateHitsUniqueConstraint() {
        String key = "idempotent-key";
        CreateProjectRequest request = CreateProjectRequest.builder()
                .idempotencyKey(key)
                .name("New Project")
                .requesterName("Jane Doe")
                .requesterEmail("jane@example.com")
                .build();

        SampleProject existingProject = SampleProject.builder()
                .id(7L)
                .idempotencyKey(key)
                .name("Recovered Project")
                .requesterName("Jane Doe")
                .requesterEmail("jane@example.com")
                .status(ProjectStatus.DRAFT)
                .build();

        when(projectRepository.findByIdempotencyKey(key))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existingProject));
        when(projectRepository.saveAndFlush(any(SampleProject.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        ProjectResponse response = projectService.createProject(request);

        assertEquals(7L, response.id());
        assertEquals("Recovered Project", response.name());
        verify(projectRepository).saveAndFlush(any(SampleProject.class));
    }

    @Test
    @DisplayName("Should throw exception when submitting empty project")
    void shouldThrowWhenSubmittingEmptyProject() {
        SampleProject emptyProject = SampleProject.builder()
                .id(1L)
                .status(ProjectStatus.DRAFT)
                .build();

        when(projectRepository.findById(1L)).thenReturn(Optional.of(emptyProject));

        InvalidStateException ex = assertThrows(InvalidStateException.class, () -> projectService.submitProject(1L));
        assertTrue(ex.getMessage().contains("Cannot submit an empty project"));
    }

    @Test
    @DisplayName("Should throw exception when modifying submitted project")
    void shouldThrowWhenModifyingSubmittedProject() {
        SampleProject submittedProject = SampleProject.builder()
                .id(1L)
                .status(ProjectStatus.SUBMITTED)
                .build();

        when(projectRepository.findById(1L)).thenReturn(Optional.of(submittedProject));

        InvalidStateException ex = assertThrows(InvalidStateException.class, () -> projectService.addItem(1L, null));
        assertTrue(ex.getMessage().contains("Cannot add items"));
    }

    @Test
    @DisplayName("Should reject duplicate items before saving the project")
    void shouldRejectDuplicateItemInProject() {
        SampleProject draftProject = SampleProject.builder()
                .id(1L)
                .status(ProjectStatus.DRAFT)
                .createdAt(Instant.now())
                .build();

        AddItemRequest request = AddItemRequest.builder()
                .productId(11L)
                .quantityKg(5)
                .note("duplicate")
                .build();

        when(projectRepository.findById(1L)).thenReturn(Optional.of(draftProject));
        when(itemRepository.existsByProjectIdAndProductId(1L, 11L)).thenReturn(true);

        InvalidStateException ex = assertThrows(InvalidStateException.class,
                () -> projectService.addItem(1L, request));

        assertEquals("Product is already in the project.", ex.getMessage());
        verify(productRepository, never()).findById(any());
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Should update quantity for a draft project item")
    void shouldUpdateQuantityForDraftProjectItem() {
        Product product = Product.builder()
                .id(11L)
                .itemId("SKU-11")
                .listing("Berry Powder")
                .category("Fruits")
                .pricePerKg(new BigDecimal("12.50"))
                .build();

        SampleProject draftProject = SampleProject.builder()
                .id(1L)
                .name("Draft")
                .requesterName("Jane Doe")
                .requesterEmail("jane@example.com")
                .status(ProjectStatus.DRAFT)
                .createdAt(Instant.now())
                .build();

        ProjectItem item = ProjectItem.builder()
                .id(101L)
                .project(draftProject)
                .product(product)
                .quantityKg(5)
                .addedAt(Instant.now())
                .build();
        draftProject.addItem(item);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(draftProject));
        when(itemRepository.findByProjectIdAndProductId(1L, 11L)).thenReturn(Optional.of(item));
        when(itemRepository.saveAndFlush(item)).thenReturn(item);

        ProjectResponse response = projectService.updateItemQuantity(1L, 11L, 20);

        assertEquals(20, response.items().getFirst().quantityKg());
        verify(itemRepository).saveAndFlush(item);
    }
}
