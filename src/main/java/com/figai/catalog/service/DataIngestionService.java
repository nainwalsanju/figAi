package com.figai.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.figai.catalog.dto.IngestionResult;
import com.figai.catalog.dto.RawProduct;
import com.figai.catalog.entity.Product;
import com.figai.catalog.repository.ProductRepository;
import com.figai.catalog.util.IngredientParser;
import com.figai.catalog.util.IngredientParser.PricingResult;
import com.figai.catalog.util.IngredientParser.TechnicalResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles seeding of the product catalog from the repository seed file
 * {@code data/products.json}, with a classpath fallback for packaged runs.
 * Uses an upsert-style approach: existing products (matched by itemId) are
 * skipped,
 * new ones are inserted. Re-running the app after adding products to the JSON
 * file
 * will therefore pick them up automatically.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataIngestionService {

    private final ProductRepository productRepository;
    private final ObjectMapper objectMapper;
    private final ResourceLoader resourceLoader;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void ingestSeedDataOnStartup() {
        ingestSeedData();
    }

    @Transactional
    public IngestionResult ingestSeedData() {
        log.info("Starting data ingestion from products.json (upsert mode)...");
        try {
            Resource resource = resolveSeedDataResource();
            try (InputStream is = resource.getInputStream()) {
                List<RawProduct> rawProducts = objectMapper.readValue(is, new TypeReference<>() {
                });

                List<Product> toInsert = new ArrayList<>();
                int skipped = 0;

                for (RawProduct raw : rawProducts) {
                    if (productRepository.existsByItemId(raw.itemId())) {
                        skipped++;
                        continue; // already ingested — skip to avoid duplicates
                    }
                    toInsert.add(mapToProduct(raw));
                }

                if (!toInsert.isEmpty()) {
                    productRepository.saveAll(toInsert);
                    log.info("Ingested {} new products ({} already existed, skipped).", toInsert.size(), skipped);
                } else {
                    log.info("No new products to ingest ({} already in catalog).", skipped);
                }

                long catalogSize = productRepository.count();
                return IngestionResult.builder()
                        .seedSource(resource.getDescription())
                        .totalSeedRecords(rawProducts.size())
                        .insertedCount(toInsert.size())
                        .skippedCount(skipped)
                        .catalogSize(catalogSize)
                        .build();
            }
        } catch (Exception e) {
            log.error("Failed to ingest seed data. The catalog may be incomplete.", e);
            throw new IllegalStateException("Failed to ingest seed data", e);
        }
    }

    private Resource resolveSeedDataResource() {
        Resource fileResource = resourceLoader.getResource("file:data/products.json");
        if (fileResource.exists()) {
            log.info("Using seed data from {}", fileResource);
            return fileResource;
        }

        Resource classpathResource = resourceLoader.getResource("classpath:data/products.json");
        log.info("Using classpath seed data fallback from {}", classpathResource);
        return classpathResource;
    }

    private Product mapToProduct(RawProduct raw) throws Exception {
        PricingResult pricing = IngredientParser.parsePricing(raw.pricing());
        TechnicalResult technical = IngredientParser.parseTechnical(raw.technical());
        String certifications = IngredientParser.parseCertifications(raw.certifications());

        Product.ProductBuilder builder = Product.builder()
                .itemId(raw.itemId())
                .listing(raw.listing())
                .category(raw.category())
                .certifications(certifications)
                .sourcing(raw.sourcing())
                .availability(raw.availability())
                .suggestedUse(raw.suggestedUse())
                .notes(raw.notes())
                // Raw strings preserved for reference
                .priceRaw(raw.pricing())
                .technicalRaw(raw.technical())
                // Structured pricing
                .pricePerKg(pricing.pricePerKg())
                .moqKg(pricing.moqKg())
                // Structured technical
                .waterActivity(technical.waterActivity())
                .moisturePct(technical.moisturePct())
                .shelfLifeMonths(technical.shelfLifeMonths());

        // Parse form/process/size from the details JSON blob
        if (raw.details() != null) {
            builder.details(objectMapper.writeValueAsString(raw.details()));
            if (raw.details().has("form"))
                builder.form(raw.details().get("form").asText());
            if (raw.details().has("process"))
                builder.process(raw.details().get("process").asText());
        }

        return builder.build();
    }
}
