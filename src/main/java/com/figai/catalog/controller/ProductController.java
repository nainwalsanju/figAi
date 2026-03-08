package com.figai.catalog.controller;

import com.figai.catalog.dto.ProductResponse;
import com.figai.catalog.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Tag(name = "Products", description = "Ingredient Catalog operations")
public class ProductController {

    private final ProductService productService;

    @GetMapping
    @Operation(summary = "Search products", description = "Browse the catalog with optional filters")
    public Page<ProductResponse> search(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String form,
            @RequestParam(required = false) String certification,
            @RequestParam(required = false) String process,
            @RequestParam(required = false) String sourcing,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer maxMoq,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir,
            Pageable pageable) {
        log.info(
                "Searching products with params: category={}, form={}, certification={}, process={}, sourcing={}, maxPrice={}, maxMoq={}, q={}, sortBy={}, sortDir={}",
                category, form, certification, process, sourcing, maxPrice, maxMoq, q, sortBy, sortDir);
        return productService.searchProducts(category, form, certification, process, sourcing, maxPrice, maxMoq, q,
                sortBy, sortDir, pageable);
    }

    @GetMapping("/ai-search")
    @Operation(summary = "Semantic AI Search", description = "Uses LLM to find semantic ingredient matches")
    public Page<ProductResponse> aiSearch(
            @RequestParam String q,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir,
            Pageable pageable) {
        log.info("Performing AI Search for query: {} with sortBy={} and sortDir={}", q, sortBy, sortDir);
        return productService.aiSearch(q, sortBy, sortDir, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a specific product")
    public ProductResponse getProduct(@PathVariable Long id) {
        log.info("Fetching product details for ID: {}", id);
        return productService.getProduct(id);
    }

    @GetMapping("/categories")
    @Operation(summary = "Get all distinct categories")
    public List<String> getCategories() {
        return productService.getDistinctCategories();
    }
}
