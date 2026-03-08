package com.figai.catalog.service;

import com.figai.catalog.dto.ProductResponse;
import com.figai.catalog.entity.Product;
import com.figai.catalog.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import(ProductService.class)
@ActiveProfiles("test")
class ProductServiceSearchTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductService productService;

    @MockitoBean
    private AiSearchService aiSearchService;

    @Test
    void searchProducts_shouldApplyExactCategoryMatch() {
        productRepository.saveAll(List.of(
                product("VEG-001", "Tomato Flakes", "Vegetables", "Flakes", "Sun-Dried",
                        "FSSC 22000", "Turkey", "Sauces", "Savory"),
                product("VEG-002", "Spinach Powder", "Vegetables & Greens", "Powder", "Air-Dried",
                        "USDA Organic", "China", "Smoothies", "Green color"),
                product("VEG-003", "Beetroot Powder", "Vegetables & Roots", "Powder", "Air-Dried",
                        "USDA Organic", "India", "Smoothies", "Natural red color")));

        Page<ProductResponse> results = productService.searchProducts(
                "Vegetables", null, null, null, null, null, null, null, null, null, PageRequest.of(0, 10));

        assertThat(results.getContent())
                .extracting(ProductResponse::itemId)
                .containsExactly("VEG-001");
    }

    @Test
    void searchProducts_shouldTokenizeQueryAndSearchStructuredFields() {
        productRepository.saveAll(List.of(
                product("POW-IND", "Beetroot Powder", "Vegetables & Roots", "Powder (60 mesh)", "Air-Dried",
                        "USDA Organic", "Rajasthan, India", "Smoothies", "Natural colorant"),
                product("POW-CHN", "Spinach Powder", "Vegetables & Greens", "Powder (100 mesh)", "Air-Dried",
                        "USDA Organic", "Shandong, China", "Smoothies", "Rich green color"),
                product("IND-FLK", "Tomato Flakes", "Vegetables", "Flakes", "Sun-Dried",
                        "FSSC 22000", "India", "Soups", "Savory")));

        Page<ProductResponse> results = productService.searchProducts(
                null, null, null, null, null, null, null, "powder india", null, null, PageRequest.of(0, 10));

        assertThat(results.getContent())
                .extracting(ProductResponse::itemId)
                .containsExactly("POW-IND");
    }

    @Test
    void aiSearch_shouldRespectStructuredFiltersWithoutApplyingRawFallback() {
        productRepository.saveAll(List.of(
                product("IND-001", "Beetroot Powder", "Vegetables & Roots", "Powder", "Air-Dried",
                        "USDA Organic", "Rajasthan, India", "Smoothies", "Natural colorant"),
                product("USA-001", "Apple Dice", "Fruits", "Diced", "Air-Dried",
                        "OU Kosher", "Washington State, USA", "Oatmeal", "Sweet profile")));

        when(aiSearchService.extractFilters("from India"))
                .thenReturn(new AiSearchService.SearchFilters(null, null, null, null, null, "India", null, null));

        Page<ProductResponse> results = productService.aiSearch("from India", null, null, PageRequest.of(0, 10));

        assertThat(results.getContent())
                .extracting(ProductResponse::itemId)
                .containsExactly("IND-001");
    }

    @Test
    void aiSearch_shouldFallbackToKeywordSearchWhenExtractionIsEmpty() {
        productRepository.saveAll(List.of(
                product("SKU-001", "Strawberry Powder", "Fruits", "Powder", "Freeze-Dried",
                        "USDA Organic", "California, USA", "Smoothie mixes", "Vibrant red color"),
                product("SKU-002", "Dragon Fruit Pieces", "Tropical Fruits", "Pieces", "Freeze-Dried",
                        "Kosher", "Vietnam", "Smoothie bowls", "Crunchy texture"),
                product("SKU-003", "Tomato Flakes", "Vegetables", "Flakes", "Sun-Dried",
                        "FSSC 22000", "Turkey", "Sauces", "Deep red savory notes")));

        when(aiSearchService.extractFilters("red smoothie"))
                .thenReturn(AiSearchService.SearchFilters.empty());

        Page<ProductResponse> results = productService.aiSearch("red smoothie", null, null, PageRequest.of(0, 10));

        assertThat(results.getContent())
                .extracting(ProductResponse::itemId)
                .containsExactly("SKU-001");
    }

    @Test
    void searchProducts_shouldSortByPriceAscending() {
        productRepository.saveAll(List.of(
                product("CHEAP-001", "Apple Powder", "Fruits", "Powder", "Air-Dried",
                        "Organic", "USA", "Smoothies", "Budget option", new BigDecimal("8.50"), 25),
                product("MID-001", "Banana Powder", "Fruits", "Powder", "Air-Dried",
                        "Organic", "Ecuador", "Bakery", "Mid range", new BigDecimal("12.00"), 30),
                product("PREM-001", "Dragon Fruit Powder", "Tropical Fruits", "Powder", "Freeze-Dried",
                        "Organic", "Vietnam", "Smoothies", "Premium option", new BigDecimal("18.75"), 20)));

        Page<ProductResponse> results = productService.searchProducts(
                null, null, null, null, null, null, null, null, "price", "asc", PageRequest.of(0, 10));

        assertThat(results.getContent())
                .extracting(ProductResponse::itemId)
                .containsExactly("CHEAP-001", "MID-001", "PREM-001");
    }

    @Test
    void searchProducts_shouldDefaultToRelevanceWhenQueryProvidedAndNoSortRequested() {
        productRepository.saveAll(List.of(
                product("BEST-001", "Beetroot Powder", "Vegetables & Roots", "Powder", "Air-Dried",
                        "Organic", "India", "Smoothies", "Pure beetroot", BigDecimal.TEN, 25),
                product("WEAK-001", "Red Blend", "Vegetables", "Powder", "Air-Dried",
                        "Organic", "India", "Smoothies", "Contains beetroot and berry notes", BigDecimal.TEN, 25)));

        Page<ProductResponse> results = productService.searchProducts(
                null, null, null, null, null, null, null, "beetroot", null, null, PageRequest.of(0, 10));

        assertThat(results.getContent())
                .extracting(ProductResponse::itemId)
                .containsExactly("BEST-001", "WEAK-001");
    }

    @Test
    void aiSearch_shouldIgnorePlaceholderFiltersReturnedByLlm() {
        productRepository.saveAll(List.of(
                product("STR-001", "Strawberry Powder", "Fruits & Berries", "Powder", "Freeze-Dried",
                        "USDA Organic", "California, USA", "Smoothies", "Bright red color", BigDecimal.TEN, 25),
                product("BEET-001", "Beetroot Powder", "Vegetables & Roots", "Powder", "Air-Dried",
                        "USDA Organic", "India", "Smoothies", "Earthy red tone", BigDecimal.TEN, 25)));

        when(aiSearchService.extractFilters("healthy red smoothie ingredient"))
                .thenReturn(new AiSearchService.SearchFilters(
                        "strawberry",
                        null,
                        null,
                        null,
                        null,
                        "not specified",
                        null,
                        null));

        Page<ProductResponse> results = productService.aiSearch(
                "healthy red smoothie ingredient", "relevance", "desc", PageRequest.of(0, 10));

        assertThat(results.getContent())
                .extracting(ProductResponse::itemId)
                .containsExactly("STR-001");
    }

    @Test
    void searchProducts_shouldSupportSpringSortAliasForMoq() {
        productRepository.saveAll(List.of(
                product("MOQ-LOW", "Apple Dice", "Fruits", "Diced", "Air-Dried",
                        "Kosher", "USA", "Bakery", "Low MOQ", BigDecimal.TEN, 10),
                product("MOQ-HIGH", "Mango Slices", "Tropical Fruits", "Slices", "Freeze-Dried",
                        "Kosher", "Thailand", "Snacks", "Higher MOQ", BigDecimal.TEN, 50)));

        Page<ProductResponse> results = productService.searchProducts(
                null, null, null, null, null, null, null, null, null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Order.asc("moq"))));

        assertThat(results.getContent())
                .extracting(ProductResponse::itemId)
                .containsExactly("MOQ-LOW", "MOQ-HIGH");
    }

    private Product product(String itemId, String listing, String category, String form, String process,
            String certifications, String sourcing, String suggestedUse, String notes) {
        return product(itemId, listing, category, form, process, certifications, sourcing, suggestedUse, notes,
                BigDecimal.TEN, 25);
    }

    private Product product(String itemId, String listing, String category, String form, String process,
            String certifications, String sourcing, String suggestedUse, String notes, BigDecimal pricePerKg,
            Integer moqKg) {
        return Product.builder()
                .itemId(itemId)
                .listing(listing)
                .category(category)
                .form(form)
                .process(process)
                .certifications(certifications)
                .sourcing(sourcing)
                .suggestedUse(suggestedUse)
                .notes(notes)
                .pricePerKg(pricePerKg)
                .moqKg(moqKg)
                .build();
    }
}
