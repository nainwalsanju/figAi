package com.figai.catalog.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_product_category", columnList = "category"),
        @Index(name = "idx_product_form", columnList = "form"),
        @Index(name = "idx_product_certifications", columnList = "certifications"),
        @Index(name = "idx_product_process", columnList = "process"),
        @Index(name = "idx_product_sourcing", columnList = "sourcing"),
        @Index(name = "idx_product_price", columnList = "price_per_kg"),
        @Index(name = "idx_product_moq", columnList = "moq_kg")
})
@SQLDelete(sql = "UPDATE products SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EqualsAndHashCode(of = "id")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Builder.Default
    private boolean deleted = false;

    @Column(name = "item_id", unique = true, nullable = false)
    private String itemId;

    @Column(nullable = false)
    private String listing;

    @Column(nullable = false)
    private String category;

    private String form;
    private String process;

    @Column(columnDefinition = "TEXT")
    private String details;

    @Column(columnDefinition = "TEXT")
    private String certifications;

    private String sourcing;

    @Column(name = "price_per_kg")
    private BigDecimal pricePerKg;

    @Column(name = "moq_kg")
    private Integer moqKg;

    @Column(name = "price_raw")
    private String priceRaw;

    private String availability;

    @Column(name = "water_activity")
    private BigDecimal waterActivity;

    @Column(name = "moisture_pct")
    private BigDecimal moisturePct;

    @Column(name = "shelf_life_months")
    private Integer shelfLifeMonths;

    @Column(name = "technical_raw")
    private String technicalRaw;

    @Column(name = "suggested_use", columnDefinition = "TEXT")
    private String suggestedUse;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }
}
