package com.figai.catalog.dto;

import com.fasterxml.jackson.annotation.JsonRawValue;
import com.figai.catalog.entity.Product;
import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record ProductResponse(
        Long id,
        String itemId,
        String listing,
        String category,
        String form,
        String process,
        @JsonRawValue String details, // Treat as raw JSON so it isn't doubly-escaped
        String certifications,
        String sourcing,
        BigDecimal pricePerKg,
        Integer moqKg,
        String priceRaw,
        String availability,
        BigDecimal waterActivity,
        BigDecimal moisturePct,
        Integer shelfLifeMonths,
        String technicalRaw,
        String suggestedUse,
        String notes) {
    public static ProductResponse from(Product product) {
        return ProductResponse.builder()
                .id(product.getId())
                .itemId(product.getItemId())
                .listing(product.getListing())
                .category(product.getCategory())
                .form(product.getForm())
                .process(product.getProcess())
                .details(product.getDetails())
                .certifications(product.getCertifications())
                .sourcing(product.getSourcing())
                .pricePerKg(product.getPricePerKg())
                .moqKg(product.getMoqKg())
                .priceRaw(product.getPriceRaw())
                .availability(product.getAvailability())
                .waterActivity(product.getWaterActivity())
                .moisturePct(product.getMoisturePct())
                .shelfLifeMonths(product.getShelfLifeMonths())
                .technicalRaw(product.getTechnicalRaw())
                .suggestedUse(product.getSuggestedUse())
                .notes(product.getNotes())
                .build();
    }
}
