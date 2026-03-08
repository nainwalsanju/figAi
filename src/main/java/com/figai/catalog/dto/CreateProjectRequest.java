package com.figai.catalog.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record CreateProjectRequest(
        String idempotencyKey,
        @NotBlank(message = "Project name is required") String name,
        @NotBlank(message = "Requester name is required") String requesterName,
        @NotBlank(message = "Requester email is required") @Email(message = "Valid email is required") String requesterEmail) {
}
