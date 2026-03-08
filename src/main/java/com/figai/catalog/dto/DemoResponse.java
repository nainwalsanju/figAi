package com.figai.catalog.dto;

import com.figai.catalog.dto.ProductResponse;
import com.figai.catalog.dto.ProjectResponse;
import lombok.Builder;
import org.springframework.data.domain.Page;

@Builder
public record DemoResponse(
        String step1,
        IngestionResult ingestionResult,
        String step2,
        Page<ProductResponse> catalogResults,
        String step3,
        Page<ProductResponse> filteredResults,
        String step4,
        ProjectResponse createdDraft,
        String step5,
        ProjectResponse projectWithItems,
        String step6,
        ProjectResponse submittedProject) {
}
