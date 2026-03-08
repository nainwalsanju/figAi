package com.figai.catalog.dto;

import com.figai.catalog.entity.ProjectItem;
import lombok.Builder;
import java.math.BigDecimal;
import java.time.Instant;

@Builder
public record ProjectItemResponse(
        Long id,
        Long productId,
        String productListing,
        Integer quantityKg,
        BigDecimal pricePerKg,
        BigDecimal lineCost,
        String note,
        Instant addedAt) {
    public static ProjectItemResponse from(ProjectItem item) {
        BigDecimal price = item.getProduct().getPricePerKg() != null ? item.getProduct().getPricePerKg() : BigDecimal.ZERO;
        BigDecimal cost = price.multiply(BigDecimal.valueOf(item.getQuantityKg()));

        return ProjectItemResponse.builder()
                .id(item.getId())
                .productId(item.getProduct().getId())
                .productListing(item.getProduct().getListing())
                .quantityKg(item.getQuantityKg())
                .pricePerKg(price)
                .lineCost(cost)
                .note(item.getNote())
                .addedAt(item.getAddedAt())
                .build();
    }
}
