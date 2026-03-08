package com.figai.catalog.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.figai.catalog.entity.SampleProject;
import java.util.List;
import java.util.Optional;

@Repository
public interface SampleProjectRepository extends JpaRepository<SampleProject, Long> {

    @EntityGraph(attributePaths = { "items", "items.product" })
    Optional<SampleProject> findByIdempotencyKey(String idempotencyKey);

    @Override
    @EntityGraph(attributePaths = { "items", "items.product" })
    List<SampleProject> findAll();

    @Override
    @EntityGraph(attributePaths = { "items", "items.product" })
    Optional<SampleProject> findById(Long id);
}
