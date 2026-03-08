package com.figai.catalog.repository;

import com.figai.catalog.entity.Product;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    @Test
    void testFindByItemIdIn() {
        Product p1 = Product.builder()
                .itemId("TEST-1")
                .listing("Test Product A")
                .category("Category A")
                .pricePerKg(new BigDecimal("10.5"))
                .createdAt(Instant.now())
                .build();

        Product p2 = Product.builder()
                .itemId("TEST-2")
                .listing("Test Product B")
                .category("Category B")
                .pricePerKg(new BigDecimal("20.0"))
                .createdAt(Instant.now())
                .build();

        productRepository.saveAll(List.of(p1, p2));

        List<Product> results = productRepository.findByItemIdIn(List.of("TEST-1", "TEST-3"));

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getItemId()).isEqualTo("TEST-1");
    }

    @Test
    void testFindDistinctCategories() {
        Product p1 = Product.builder().itemId("1").listing("N/A").category("Oils").createdAt(Instant.now())
                .pricePerKg(BigDecimal.ONE).build();
        Product p2 = Product.builder().itemId("2").listing("N/A").category("Extracts").createdAt(Instant.now())
                .pricePerKg(BigDecimal.ONE).build();
        Product p3 = Product.builder().itemId("3").listing("N/A").category("Oils").createdAt(Instant.now())
                .pricePerKg(BigDecimal.ONE).build();

        productRepository.saveAll(List.of(p1, p2, p3));

        List<String> categories = productRepository.findDistinctCategories();

        assertThat(categories).containsExactlyInAnyOrder("Oils", "Extracts");
        assertThat(categories).hasSize(2);
    }
}
