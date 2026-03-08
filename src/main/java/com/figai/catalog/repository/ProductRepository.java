package com.figai.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import com.figai.catalog.entity.Product;
import java.util.List;

import org.springframework.data.repository.query.Param;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    boolean existsByItemId(String itemId);

    java.util.Optional<Product> findByItemId(String itemId);

    @Query("SELECT p FROM Product p WHERE p.itemId IN :itemIds")
    List<Product> findByItemIdIn(@Param("itemIds") List<String> itemIds);

    @Query("SELECT DISTINCT p.category FROM Product p WHERE p.category IS NOT NULL ORDER BY p.category ASC")
    List<String> findDistinctCategories();
}
