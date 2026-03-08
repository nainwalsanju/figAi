package com.figai.catalog.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.figai.catalog.dto.ProjectResponse;
import com.figai.catalog.dto.UpdateQuantityRequest;
import com.figai.catalog.entity.ProjectStatus;
import com.figai.catalog.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProjectController.class)
class ProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProjectService projectService;

    @Test
    void createProject_shouldReturnCreatedProject() throws Exception {
        ProjectResponse response = ProjectResponse.builder()
                .id(1L)
                .name("Summer Smoothie Launch")
                .requesterName("Jane Smith")
                .requesterEmail("jane@cpgbrand.com")
                .status(ProjectStatus.DRAFT)
                .totalCost(BigDecimal.ZERO)
                .createdAt(Instant.now())
                .items(List.of())
                .build();

        when(projectService.createProject(any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/projects")
                .contentType(APPLICATION_JSON)
                .content("""
                        {
                          "name": "Summer Smoothie Launch",
                          "requesterName": "Jane Smith",
                          "requesterEmail": "jane@cpgbrand.com"
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Summer Smoothie Launch"))
                .andExpect(jsonPath("$.requesterEmail").value("jane@cpgbrand.com"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void addItem_shouldRejectMissingQuantity() throws Exception {
        mockMvc.perform(post("/api/v1/projects/1/items")
                .contentType(APPLICATION_JSON)
                .content("""
                        {
                          "productId": 10
                        }
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateItemQuantity_shouldCallService() throws Exception {
        ProjectResponse response = ProjectResponse.builder()
                .id(1L)
                .name("Draft Project")
                .requesterName("Jane Smith")
                .requesterEmail("jane@cpgbrand.com")
                .status(ProjectStatus.DRAFT)
                .totalCost(new BigDecimal("100.00"))
                .createdAt(Instant.now())
                .items(List.of())
                .build();

        when(projectService.updateItemQuantity(eq(1L), eq(10L), eq(25))).thenReturn(response);

        mockMvc.perform(patch("/api/v1/projects/1/items/10")
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new UpdateQuantityRequest(25))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCost").value(100.0));
    }

    @Test
    void getAllProjects_shouldReturnPagedProjects() throws Exception {
        ProjectResponse response = ProjectResponse.builder()
                .id(1L)
                .name("Draft Project")
                .requesterName("Jane Smith")
                .requesterEmail("jane@cpgbrand.com")
                .status(ProjectStatus.DRAFT)
                .totalCost(BigDecimal.ZERO)
                .createdAt(Instant.now())
                .items(List.of())
                .build();

        when(projectService.getAllProjects(any()))
                .thenReturn(new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/projects?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Draft Project"))
                .andExpect(jsonPath("$.content[0].requesterEmail").value("jane@cpgbrand.com"));
    }
}
