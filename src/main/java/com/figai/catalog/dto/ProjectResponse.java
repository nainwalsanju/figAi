package com.figai.catalog.dto;

import com.figai.catalog.entity.ProjectStatus;
import com.figai.catalog.entity.SampleProject;
import lombok.Builder;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Builder
public record ProjectResponse(
        Long id,
        String name,
        String requesterName,
        String requesterEmail,
        ProjectStatus status,
        BigDecimal totalCost,
        Instant createdAt,
        Instant submittedAt,
        List<ProjectItemResponse> items) {
    public static ProjectResponse from(SampleProject project) {
        List<ProjectItemResponse> mappedItems = project.getItems().stream()
                .map(ProjectItemResponse::from)
                .collect(Collectors.toList());

        BigDecimal total = mappedItems.stream()
                .map(ProjectItemResponse::lineCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return ProjectResponse.builder()
                .id(project.getId())
                .name(project.getName())
                .requesterName(project.getRequesterName())
                .requesterEmail(project.getRequesterEmail())
                .status(project.getStatus())
                .totalCost(total)
                .createdAt(project.getCreatedAt())
                .submittedAt(project.getSubmittedAt())
                .items(mappedItems)
                .build();
    }
}
