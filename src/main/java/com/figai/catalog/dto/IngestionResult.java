package com.figai.catalog.dto;

import lombok.Builder;

@Builder
public record IngestionResult(
        String seedSource,
        int totalSeedRecords,
        int insertedCount,
        int skippedCount,
        long catalogSize) {
}
