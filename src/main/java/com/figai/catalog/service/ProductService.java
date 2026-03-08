package com.figai.catalog.service;

import com.figai.catalog.exception.ResourceNotFoundException;
import com.figai.catalog.dto.ProductResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import com.figai.catalog.repository.ProductRepository;
import com.figai.catalog.specification.ProductSpecifications;
import com.figai.catalog.entity.Product;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private static final Set<String> AI_EMPTY_MARKERS = Set.of(
            "n/a", "na", "none", "not applicable", "not provided", "not specified", "null", "unknown",
            "unspecified");

    private final ProductRepository productRepository;
    private final AiSearchService aiSearchService;

    public Page<ProductResponse> searchProducts(String category, String form, String certification,
            String process, String sourcing, java.math.BigDecimal maxPrice, Integer maxMoq, String q,
            String sortBy, String sortDir, Pageable pageable) {
        log.info("Building search specification for products catalog..");
        String normalizedSearchText = normalizeSearchText(q);
        Specification<Product> spec = Specification.where(ProductSpecifications.hasCategory(category))
                .and(ProductSpecifications.hasForm(form))
                .and(ProductSpecifications.hasCertification(certification))
                .and(ProductSpecifications.hasProcess(process))
                .and(ProductSpecifications.hasSourcing(sourcing))
                .and(ProductSpecifications.hasMaxPrice(maxPrice))
                .and(ProductSpecifications.hasMaxMoq(maxMoq))
                .and(ProductSpecifications.searchMatch(normalizedSearchText));

        return executeSearch(spec, normalizedSearchText, sortBy, sortDir, pageable);
    }

    public Page<ProductResponse> aiSearch(String q, String sortBy, String sortDir, Pageable pageable) {
        log.info("Starting stateless AI Search flow for query: {}", q);
        String normalizedQuery = normalizeSearchText(q);

        // 1. Extract filters using LLM
        AiSearchService.SearchFilters filters = normalizeFilters(aiSearchService.extractFilters(q));
        log.info("Extracted filters from LLM: {}", filters);

        if (filters == null || filters.isEmpty()) {
            log.info("LLM extraction was empty; falling back to raw keyword match for query: {}", q);
            Specification<Product> fallbackSpec = ProductSpecifications.searchMatch(normalizedQuery);
            return executeSearch(fallbackSpec, normalizedQuery, sortBy, sortDir, pageable);
        }

        // 2. Build specification with extracted filters. We only use the raw query as a
        // fallback when nothing was extracted; otherwise we trust the structured filters
        // so we do not accidentally filter out valid matches like sourcing-only queries.
        Specification<Product> spec = Specification.where(ProductSpecifications.hasCategory(filters.category()))
                .and(ProductSpecifications.hasForm(filters.form()))
                .and(ProductSpecifications.hasCertification(filters.certification()))
                .and(ProductSpecifications.hasProcess(filters.process()))
                .and(ProductSpecifications.hasSourcing(filters.sourcing()))
                .and(ProductSpecifications.hasMaxPrice(filters.maxPrice()))
                .and(ProductSpecifications.hasMaxMoq(filters.maxMoq()))
                .and(ProductSpecifications.searchMatch(normalizeSearchText(filters.searchQuery())));

        return executeSearch(spec, filters.searchQuery(), sortBy, sortDir, pageable);
    }

    private String normalizeSearchText(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        String trimmed = value.trim();
        return AI_EMPTY_MARKERS.contains(trimmed.toLowerCase(Locale.ROOT)) ? null : trimmed;
    }

    private AiSearchService.SearchFilters normalizeFilters(AiSearchService.SearchFilters filters) {
        if (filters == null) {
            return AiSearchService.SearchFilters.empty();
        }

        return new AiSearchService.SearchFilters(
                normalizeSearchText(filters.searchQuery()),
                normalizeSearchText(filters.category()),
                normalizeSearchText(filters.form()),
                normalizeSearchText(filters.certification()),
                normalizeSearchText(filters.process()),
                normalizeSearchText(filters.sourcing()),
                filters.maxPrice(),
                filters.maxMoq());
    }

    private Page<ProductResponse> executeSearch(Specification<Product> spec, String q, String sortBy, String sortDir,
            Pageable pageable) {
        ResolvedSort resolvedSort = resolveSort(q, sortBy, sortDir, pageable);
        Specification<Product> sortableSpec = spec;

        if (resolvedSort.relevance()) {
            sortableSpec = sortableSpec.and(ProductSpecifications.orderByRelevance(q, resolvedSort.direction()));
        }

        return productRepository.findAll(sortableSpec, resolvedSort.pageable()).map(this::mapToResponse);
    }

    private ResolvedSort resolveSort(String q, String sortBy, String sortDir, Pageable pageable) {
        if (StringUtils.hasText(sortBy)) {
            return resolveExplicitSort(q, sortBy, sortDir, pageable);
        }

        if (pageable.getSort().isSorted()) {
            return resolvePageableSort(q, pageable);
        }

        if (StringUtils.hasText(q)) {
            return new ResolvedSort(rebuildPageable(pageable, Sort.unsorted()), true, Sort.Direction.DESC);
        }

        return new ResolvedSort(rebuildPageable(pageable, defaultCatalogSort()), false, Sort.Direction.ASC);
    }

    private ResolvedSort resolveExplicitSort(String q, String sortBy, String sortDir, Pageable pageable) {
        String normalizedSort = normalizeSortKey(sortBy);

        if ("relevance".equals(normalizedSort)) {
            if (!StringUtils.hasText(q)) {
                log.info("Ignoring relevance sort because no search query was provided.");
                return new ResolvedSort(rebuildPageable(pageable, defaultCatalogSort()), false, Sort.Direction.ASC);
            }
            return new ResolvedSort(rebuildPageable(pageable, Sort.unsorted()), true,
                    parseDirection(sortDir, Sort.Direction.DESC));
        }

        Sort.Direction direction = switch (normalizedSort) {
            case "newest" -> Sort.Direction.DESC;
            case "oldest" -> Sort.Direction.ASC;
            default -> parseDirection(sortDir, defaultDirectionFor(normalizedSort));
        };

        Sort.Order order = toMappedSortOrder(normalizedSort, direction);
        if (order == null) {
            log.warn("Unsupported sortBy value '{}'. Falling back to default catalog sort.", sortBy);
            return new ResolvedSort(rebuildPageable(pageable, defaultCatalogSort()), false, Sort.Direction.ASC);
        }

        return new ResolvedSort(rebuildPageable(pageable, withStableTieBreakers(Sort.by(order))), false, direction);
    }

    private ResolvedSort resolvePageableSort(String q, Pageable pageable) {
        Sort requestedSort = pageable.getSort();
        Sort.Order firstOrder = requestedSort.iterator().next();

        if (requestedSort.stream()
                .anyMatch(order -> "relevance".equals(normalizeSortKey(order.getProperty())))) {
            if (!StringUtils.hasText(q)) {
                log.info("Ignoring relevance sort because no search query was provided.");
                return new ResolvedSort(rebuildPageable(pageable, defaultCatalogSort()), false, Sort.Direction.ASC);
            }

            Sort.Order relevanceOrder = requestedSort.stream()
                    .filter(order -> "relevance".equals(normalizeSortKey(order.getProperty())))
                    .findFirst()
                    .orElse(Sort.Order.desc("relevance"));
            return new ResolvedSort(rebuildPageable(pageable, Sort.unsorted()), true, relevanceOrder.getDirection());
        }

        List<Sort.Order> mappedOrders = requestedSort.stream()
                .map(order -> toMappedSortOrder(normalizeSortKey(order.getProperty()), order.getDirection()))
                .filter(Objects::nonNull)
                .toList();
        Sort mappedSort = mappedOrders.isEmpty() ? Sort.unsorted() : Sort.by(mappedOrders);

        if (mappedSort.isUnsorted()) {
            log.warn("Received unsupported pageable sort {}. Falling back to default catalog sort.", requestedSort);
            return new ResolvedSort(rebuildPageable(pageable, defaultCatalogSort()), false, Sort.Direction.ASC);
        }

        return new ResolvedSort(rebuildPageable(pageable, withStableTieBreakers(mappedSort)), false,
                firstOrder.getDirection());
    }

    private Sort.Order toMappedSortOrder(String sortKey, Sort.Direction direction) {
        return switch (sortKey) {
            case "name", "listing", "product", "productname" -> Sort.Order.by("listing").with(direction).ignoreCase();
            case "itemid", "sku" -> Sort.Order.by("itemId").with(direction).ignoreCase();
            case "category" -> Sort.Order.by("category").with(direction).ignoreCase();
            case "form" -> Sort.Order.by("form").with(direction).ignoreCase();
            case "process" -> Sort.Order.by("process").with(direction).ignoreCase();
            case "sourcing", "source" -> Sort.Order.by("sourcing").with(direction).ignoreCase();
            case "price", "priceperkg" -> Sort.Order.by("pricePerKg").with(direction);
            case "moq", "moqkg" -> Sort.Order.by("moqKg").with(direction);
            case "created", "createdat", "newest", "oldest" -> Sort.Order.by("createdAt").with(direction);
            default -> null;
        };
    }

    private Sort.Direction defaultDirectionFor(String sortKey) {
        return switch (sortKey) {
            case "price", "priceperkg", "moq", "moqkg", "name", "listing", "product", "productname", "category",
                    "form", "process", "sourcing", "source", "itemid", "sku", "oldest" -> Sort.Direction.ASC;
            default -> Sort.Direction.DESC;
        };
    }

    private Sort.Direction parseDirection(String sortDir, Sort.Direction defaultDirection) {
        if (!StringUtils.hasText(sortDir)) {
            return defaultDirection;
        }

        return "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
    }

    private Sort defaultCatalogSort() {
        return Sort.by(
                Sort.Order.asc("listing").ignoreCase(),
                Sort.Order.asc("itemId").ignoreCase());
    }

    private Sort withStableTieBreakers(Sort sort) {
        return sort.and(Sort.by(
                Sort.Order.asc("listing").ignoreCase(),
                Sort.Order.asc("itemId").ignoreCase()));
    }

    private Pageable rebuildPageable(Pageable pageable, Sort sort) {
        return sort.isSorted()
                ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort)
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    }

    private String normalizeSortKey(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }

        return value.trim().toLowerCase(Locale.ROOT).replace("-", "").replace("_", "").replace(" ", "");
    }

    private record ResolvedSort(Pageable pageable, boolean relevance, Sort.Direction direction) {
    }

    public ProductResponse mapToResponse(Product product) {
        return ProductResponse.from(product);
    }

    public ProductResponse getProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Product lookup failed for ID: {}", id);
                    return new ResourceNotFoundException("Product not found with id: " + id);
                });
        return ProductResponse.from(product);
    }

    public List<String> getDistinctCategories() {
        log.info("Fetching distinct categories from database");
        return productRepository.findDistinctCategories();
    }

    public List<ProductResponse> getProductsByItemIds(List<String> itemIds) {
        if (itemIds == null || itemIds.isEmpty())
            return List.of();
        return productRepository.findByItemIdIn(itemIds).stream()
                .map(ProductResponse::from)
                .toList();
    }
}
