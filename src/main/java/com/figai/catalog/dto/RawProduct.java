package com.figai.catalog.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

public record RawProduct(
        @JsonProperty("item_id") String itemId,
        String listing,
        String category,
        JsonNode details,
        String certifications,
        String sourcing,
        String pricing,
        String availability,
        String technical,
        @JsonProperty("suggested_use") String suggestedUse,
        String notes) {
}
